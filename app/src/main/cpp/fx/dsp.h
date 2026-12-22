// Shared native mixer signal-processing primitives.
#pragma once

#include <algorithm>
#include <cmath>
#include <cstdint>
#include <cstring>
#include <vector>
#include <stdexcept>

namespace fx {

constexpr float Pi = 3.14159265358979f;
constexpr float TwoPi = 6.28318530717959f;
inline float dbToGain(float db) { return std::pow(10.0f, db / 20.0f); }
inline float gainToDb(float value) {
    return value > 1e-9f ? 20.0f * std::log10(value) : -180.0f;
}
inline float clampf(float value, float lo, float hi) {
    return value < lo ? lo : (value > hi ? hi : value);
}
inline bool finite(float value) { return std::isfinite(value); }
inline float undenormal(float value) {
    return std::fabs(value) < 1e-20f ? 0.0f : value;
}

struct Smoothed {
    float value = 0.0f, target = 0.0f, coeff = 0.0f;
    bool primed = false;

    void prepare(double rate, float ms) {
        const double tau = rate * ms * 0.001;
        coeff = std::isfinite(tau) && tau > 0.0
            ? static_cast<float>(-std::expm1(-1.0 / tau)) : 1.0f;
    }
    void snap(float v) {
        if (!finite(v)) return;
        value = target = v;
        primed = true;
    }
    void set(float v) {
        if (!finite(v)) return;
        if (!primed) snap(v);
        else target = v;
    }
    float next() {
        value += coeff * (target - value);
        return value;
    }
    bool settled() const { return std::fabs(value - target) < 1e-6f; }
};

struct OnePole {
    float a = 0.0f, z = 0.0f;
    void setCutoff(double rate, float hz) {
        if (!std::isfinite(rate) || rate <= 0.0 || !finite(hz)) {
            a = 0.0f;
            return;
        }
        a = static_cast<float>(-std::expm1(-2.0 * 3.14159265358979323846 *
            std::max(0.0f, hz) / rate));
    }
    float lowpass(float input) {
        if (!finite(input)) input = 0.0f;
        z = undenormal(z + a * (input - z));
        return z;
    }
    float highpass(float input) {
        if (!finite(input)) input = 0.0f;
        return input - lowpass(input);
    }
    void reset() { z = 0.0f; }
};

enum class FilterShape { LowPass, HighPass, BandPass, Notch, Peak, LowShelf, HighShelf, AllPass };

struct Biquad {
    float b0 = 1.0f, b1 = 0.0f, b2 = 0.0f, a1 = 0.0f, a2 = 0.0f;
    float z1 = 0.0f, z2 = 0.0f;

    void set(FilterShape shape, double rate, float hz, float q, float gainDb = 0.0f) {
        if (!std::isfinite(rate) || rate <= 0.0 || !finite(hz) ||
            !finite(q) || !finite(gainDb)) {
            b0 = 1.0f; b1 = b2 = a1 = a2 = 0.0f;
            reset();
            return;
        }
        // Bilinear transform of normalized analog transfer functions.
        const double upper = rate * 0.49;
        const double frequency = std::clamp(static_cast<double>(hz), std::min(10.0, upper), upper);
        const double k = std::tan(3.14159265358979323846 * frequency / rate);
        const double kk = k * k;
        const double d = k / std::max(0.025, static_cast<double>(q));
        const double A = std::pow(10.0, std::clamp(static_cast<double>(gainDb), -120.0, 120.0) / 40.0);
        const double u = 1.0 + kk;
        const double m = 2.0 * (kk - 1.0);
        const double s = std::sqrt(A) * d;
        double n0 = u, n1 = m, n2 = u;
        double d0 = u + d, d1 = m, d2 = u - d;

        switch (shape) {
            case FilterShape::LowPass: n0 = kk; n1 = 2.0 * kk; n2 = kk; break;
            case FilterShape::HighPass: n0 = 1.0; n1 = -2.0; n2 = 1.0; break;
            case FilterShape::BandPass: n0 = d; n1 = 0.0; n2 = -d; break;
            case FilterShape::Notch: break;
            case FilterShape::Peak:
                n0 = u + A*d; n2 = u - A*d;
                d0 = u + d/A; d2 = u - d/A;
                break;
            case FilterShape::LowShelf:
                n0 = A*(1.0+A*kk+s); n1 = 2.0*A*(A*kk-1.0); n2 = A*(1.0+A*kk-s);
                d0 = A+kk+s; d1 = 2.0*(kk-A); d2 = A+kk-s;
                break;
            case FilterShape::HighShelf:
                n0 = A*(A+kk+s); n1 = 2.0*A*(kk-A); n2 = A*(A+kk-s);
                d0 = 1.0+A*kk+s; d1 = 2.0*(A*kk-1.0); d2 = 1.0+A*kk-s;
                break;
            case FilterShape::AllPass:
            default: n0 = u-d; n2 = u+d; break;
        }
        b0 = static_cast<float>(n0/d0);
        b1 = static_cast<float>(n1/d0);
        b2 = static_cast<float>(n2/d0);
        a1 = static_cast<float>(d1/d0);
        a2 = static_cast<float>(d2/d0);
    }

    float process(float input) {
        if (!finite(input)) input = 0.0f;
        const float output = b0 * input + z1;
        const float next1 = b1 * input + z2 - a1 * output;
        const float next2 = b2 * input - a2 * output;
        if (!finite(output) || !finite(next1) || !finite(next2)) {
            reset();
            return 0.0f;
        }
        z1 = undenormal(next1);
        z2 = undenormal(next2);
        return output;
    }
    void reset() { z1 = z2 = 0.0f; }

    float magnitude(double rate, float hz) const {
        if (!std::isfinite(rate) || rate <= 0.0 || !finite(hz)) return 1.0f;
        const double angle = 2.0 * 3.14159265358979323846 * hz / rate;
        const double c = std::cos(angle), s = std::sin(angle);
        const double nr = b1 + (static_cast<double>(b0) + b2)*c;
        const double ni = (static_cast<double>(b0) - b2)*s;
        const double dr = a1 + (1.0 + a2)*c;
        const double di = (1.0-a2)*s;
        const double den = std::hypot(dr, di);
        return den > 0.0 ? static_cast<float>(std::hypot(nr, ni)/den) : 0.0f;
    }
};

struct DelayLine {
    std::vector<float> buffer;
    uint32_t mask = 0, pos = 0;

    void prepare(int maxSamples) {
        // The mixer only requests bounded audio delays. Guard malformed sizes.
        const uint64_t needed = static_cast<uint64_t>(std::max(0, maxSamples)) + 4;
        if (needed > (uint64_t{1} << 30)) throw std::length_error("DSP delay too large");
        uint32_t count = 4;
        while (count < needed) count *= 2;
        buffer.assign(count, 0.0f);
        mask = count - 1;
        pos = 0;
    }
    void reset() {
        std::fill(buffer.begin(), buffer.end(), 0.0f);
        pos = 0;
    }
    void write(float value) {
        if (buffer.empty()) return;
        buffer[pos] = finite(value) ? value : 0.0f;
        pos = (pos + 1) & mask;
    }
    float read(int delay) const {
        if (buffer.empty()) return 0.0f;
        const uint32_t back = static_cast<uint32_t>(std::clamp(delay, 0, static_cast<int>(mask)));
        return buffer[(pos - back) & mask];
    }
    float readCubic(float delay) const {
        if (buffer.empty() || !finite(delay)) return 0.0f;
        const float bounded = std::clamp(delay, 0.0f, static_cast<float>(std::max(0,capacity())));
        const int i = static_cast<int>(bounded);
        const float t = bounded - i;
        const float a = read(std::max(1,i-1)), b = read(std::max(1,i));
        const float c = read(i+1), d = read(i+2);
        // Catmull-Rom interpolation written in its Hermite basis.
        const float t2 = t*t, t3 = t2*t;
        return (2*t3-3*t2+1)*b + (t3-2*t2+t)*0.5f*(c-a)
            + (-2*t3+3*t2)*c + (t3-t2)*0.5f*(d-b);
    }
    int capacity() const { return buffer.empty() ? 0 : std::max(0,static_cast<int>(mask)-3); }
};

struct Lfo {
    float phase = 0.0f, step = 0.0f;
    void set(double rate, float hz) {
        step = std::isfinite(rate) && rate > 0.0 && finite(hz)
            ? static_cast<float>(hz/rate) : 0.0f;
    }
    float next() {
        if (!finite(phase)) phase = 0.0f;
        const float result = std::sin(TwoPi * phase);
        phase += step;
        if (phase >= 1.0f || phase < 0.0f) phase -= std::floor(phase);
        return result;
    }
};

struct Noise {
    uint32_t state = 0x9e3779b9u;
    float next() {
        // Preserve the deterministic xorshift32 sequence used by saved effects.
        uint32_t x = state;
        x ^= x << 13;
        x ^= x >> 17;
        x ^= x << 5;
        state = x;
        const double signedValue = x < 0x80000000u ? x : static_cast<double>(x)-4294967296.0;
        return static_cast<float>(signedValue/2147483648.0);
    }
};

} // namespace fx
