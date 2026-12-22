#pragma once

#include <algorithm>
#include <array>
#include <cmath>
#include <cstdint>
#include <limits>

namespace fx {

// Bounded-memory K-weighted loudness and oversampled peak estimator.
// Histogram gating approximates the BS.1770 / EBU loudness measures.
class LoudnessMeter {
public:
    static constexpr int MaxChannels = 16;
    static constexpr float None = -200.0f;
    struct Reading {
        float momentary = None, shortTerm = None, integrated = None;
        float range = None, truePeakDb = None;
    };

    void configure(int rate, int channels) {
        enabled_ = rate >= 8000 && rate <= 384000 && channels >= 1 && channels <= MaxChannels;
        channels_ = enabled_ ? channels : 0;
        blockFrames_ = enabled_ ? rate / 10 : 0;
        if (enabled_) {
            design(rate);
            for (int c = 0; c < channels_; ++c)
                weights_[c] = channels_ >= 5 && c == 3 ? 0.0 :
                              channels_ >= 5 && c >= 4 ? 1.41 : 1.0;
        }
        reset();
    }

    void reset() {
        states_ = {};
        recent_ = {};
        peakHistory_ = {};
        peakCursor_ = {};
        integrated_ = {};
        shortHistory_ = {};
        frames_ = filled_ = cursor_ = 0;
        energy_ = momentarySum_ = shortSum_ = 0.0;
        peak_ = 0.0;
        reading_ = {};
    }

    void process(float* const* channels, int frames) {
        if (!enabled_ || !channels || frames <= 0) return;
        for (int c = 0; c < channels_; ++c) if (!channels[c]) return;
        for (int i = 0; i < frames; ++i) {
            double energy = 0.0;
            for (int c = 0; c < channels_; ++c) {
                const float raw = channels[c][i];
                const double x = std::isfinite(raw) ? raw : 0.0;
                measurePeak(c, x);
                if (weights_[c] == 0.0) continue;
                auto& state = states_[c];
                const double y = shelf_.run(x, state.shelf);
                const double z = highpass_.run(y, state.highpass);
                energy += weights_[c] * z * z;
            }
            energy_ += energy;
            if (++frames_ == blockFrames_) finishBlock();
        }
        reading_.truePeakDb = peak_ > 1e-9 ? static_cast<float>(20.0 * std::log10(peak_)) : None;
    }

    const Reading& reading() const { return reading_; }

private:
    static constexpr double Pi = 3.14159265358979323846;
    static constexpr int LongWindow = 30, ShortWindow = 4, Bins = 800;
    static constexpr int Phases = 4, Taps = 12;
    static constexpr double Floor = -70.0, Step = 0.1;

    struct Filter {
        double b0 = 1, b1 = 0, b2 = 0, a1 = 0, a2 = 0;
        double run(double x, std::array<double, 2>& s) const {
            const double y = b0*x + s[0];
            s[0] = b1*x - a1*y + s[1];
            s[1] = b2*x - a2*y;
            return y;
        }
    };
    struct ChannelState {
        std::array<double,2> shelf{}, highpass{};
    };
    struct Histogram {
        std::array<uint64_t, Bins> count{};
        std::array<double, Bins> energy{};

        void add(int bin, double value) {
            if (bin < 0) return;
            if (count[bin] != std::numeric_limits<uint64_t>::max()) {
                ++count[bin];
                energy[bin] += value;
            }
        }
        double mean(int start = 0) const {
            double sum = 0.0, n = 0.0;
            for (int b = start; b < Bins; ++b) {
                sum += energy[b];
                n += static_cast<double>(count[b]);
            }
            return n > 0 ? sum/n : 0.0;
        }
        double population(int start) const {
            double n = 0.0;
            for (int b = start; b < Bins; ++b) n += static_cast<double>(count[b]);
            return n;
        }
        double percentile(int start, double rank) const {
            double seen = 0.0;
            for (int b = start; b < Bins; ++b) {
                seen += static_cast<double>(count[b]);
                if (seen > rank) return Floor + b*Step;
            }
            return None;
        }
    };

    static float lufs(double energy) {
        return std::isfinite(energy) && energy > 1e-20
            ? static_cast<float>(-0.691 + 10.0*std::log10(energy)) : None;
    }
    static int index(float value) {
        if (!std::isfinite(value) || value < Floor) return -1;
        return static_cast<int>(std::min<double>(Bins-1, (value-Floor)/Step));
    }
    static int gate(float value) { return std::max(0,index(value)); }

    void design(int rate) {
        const double k = std::tan(Pi*1681.974450955533/rate);
        const double v = std::pow(10.0,3.999843853973347/20.0);
        const double vb = std::pow(v,0.4996667741545416);
        const double t = k/0.7071752369554196, s = k*k, a = 1+t+s;
        shelf_ = {(v+vb*t+s)/a,2*(s-v)/a,(v-vb*t+s)/a,2*(s-1)/a,(1-t+s)/a};
        const double h = std::tan(Pi*38.13547087602444/rate);
        const double q = h/0.5003270373238773, hh = h*h, d = 1+q+hh;
        highpass_ = {1,-2,1,2*(hh-1)/d,(1-q+hh)/d};
        for (int p = 0; p < Phases; ++p) {
            for (int t0 = 0; t0 < Taps; ++t0) {
                const int i = t0*Phases+p;
                const double x = (i-(Taps*Phases-1)/2.0)/Phases;
                const double sinc = std::abs(x)<1e-12 ? 1.0 : std::sin(Pi*x)/(Pi*x);
                coefficients_[p][t0] = sinc*(0.5-0.5*std::cos(2*Pi*(i+0.5)/(Taps*Phases)));
            }
        }
    }

    void measurePeak(int c, double x) {
        auto& ring = peakHistory_[c];
        auto& head = peakCursor_[c];
        ring[head] = x;
        peak_ = std::max(peak_,std::abs(x));
        for (const auto& phase : coefficients_) {
            double sum = 0.0;
            int at = head;
            for (double coefficient : phase) {
                sum += coefficient*ring[at];
                if (--at < 0) at = Taps-1;
            }
            peak_ = std::max(peak_,std::abs(sum));
        }
        if (++head == Taps) head = 0;
    }

    void finishBlock() {
        const double next = std::isfinite(energy_) ? energy_/frames_ : 0.0;
        const int leavingMomentary = (cursor_+LongWindow-ShortWindow)%LongWindow;
        momentarySum_ = std::max(0.0,momentarySum_-recent_[leavingMomentary]+next);
        shortSum_ = std::max(0.0,shortSum_-recent_[cursor_]+next);
        recent_[cursor_] = next;
        cursor_ = (cursor_+1)%LongWindow;
        filled_ = std::min(LongWindow,filled_+1);
        energy_ = 0.0;
        frames_ = 0;
        for (auto& channel : states_) {
            for (double& value : channel.shelf)
                if (!std::isfinite(value) || std::abs(value)<1e-30) value=0;
            for (double& value : channel.highpass)
                if (!std::isfinite(value) || std::abs(value)<1e-30) value=0;
        }
        if (filled_ >= ShortWindow) {
            const double mean = momentarySum_/ShortWindow;
            reading_.momentary = lufs(mean);
            integrated_.add(index(reading_.momentary),mean);
            reading_.integrated = lufs(integrated_.mean(gate(lufs(integrated_.mean())-10)));
        }
        if (filled_ >= LongWindow) {
            const double mean = shortSum_/LongWindow;
            reading_.shortTerm = lufs(mean);
            shortHistory_.add(index(reading_.shortTerm),mean);
            const int start = gate(lufs(shortHistory_.mean())-20);
            const double n = shortHistory_.population(start);
            reading_.range = n > 0
                ? static_cast<float>(shortHistory_.percentile(start,std::floor(n*0.95))-
                                     shortHistory_.percentile(start,std::floor(n*0.10))) : None;
        }
    }

    bool enabled_ = false;
    int channels_=0, blockFrames_=0, frames_=0, filled_=0, cursor_=0;
    Filter shelf_, highpass_;
    std::array<double,MaxChannels> weights_{};
    std::array<ChannelState,MaxChannels> states_{};
    std::array<double,LongWindow> recent_{};
    double energy_=0, momentarySum_=0, shortSum_=0, peak_=0;
    Histogram integrated_, shortHistory_;
    std::array<std::array<double,Taps>,Phases> coefficients_{};
    std::array<std::array<double,Taps>,MaxChannels> peakHistory_{};
    std::array<int,MaxChannels> peakCursor_{};
    Reading reading_;
};

} // namespace fx
