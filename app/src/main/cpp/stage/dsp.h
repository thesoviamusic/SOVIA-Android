#pragma once

#include <algorithm>
#include <cmath>
#include <cstdint>
#include <vector>

namespace stage {

constexpr float Pi = 3.14159265358979f;
constexpr float SpeedOfSound = 343.f;

// Decimation-in-frequency transform. Both directions are intentionally unscaled.
class Fft {
public:
    explicit Fft(int n) : n_(n), valid_(n > 0 && (n & (n - 1)) == 0) {
        if (!valid_) return;
        real_.resize(n / 2);
        imag_.resize(n / 2);
        for (int k = 0; k < n / 2; ++k) {
            double angle = 6.2831853071795864769 * k / n;
            real_[k] = static_cast<float>(std::cos(angle));
            imag_[k] = static_cast<float>(std::sin(angle));
        }
    }

    void run(float* re, float* im, bool inverse) const {
        if (!valid_ || n_ < 2 || !re || !im) return;
        for (int span = n_; span > 1; span /= 2) {
            const int half = span / 2;
            const int stride = n_ / span;
            for (int offset = 0; offset < half; ++offset) {
                const float wr = real_[offset * stride];
                const float wi = inverse ? imag_[offset * stride] : -imag_[offset * stride];
                for (int left = offset; left < n_; left += span) {
                    const int right = left + half;
                    const float dr = re[left] - re[right];
                    const float di = im[left] - im[right];
                    re[left] += re[right];
                    im[left] += im[right];
                    re[right] = dr * wr - di * wi;
                    im[right] = dr * wi + di * wr;
                }
            }
        }
        for (int i = 1, j = 0; i < n_; ++i) {
            int bit = n_ / 2;
            while (j & bit) { j ^= bit; bit /= 2; }
            j ^= bit;
            if (i < j) { std::swap(re[i], re[j]); std::swap(im[i], im[j]); }
        }
    }

private:
    int n_;
    bool valid_;
    std::vector<float> real_, imag_;
};

struct Biquad {
    float b0 = 1, b1 = 0, b2 = 0, a1 = 0, a2 = 0, z1 = 0, z2 = 0;

    void lowpass(float fs, float fc) { design(fs, fc, true); }
    void highpass(float fs, float fc) { design(fs, fc, false); }

    float run(float x) {
        const float y = b0 * x + z1;
        z1 = b1 * x + z2 - a1 * y;
        z2 = b2 * x - a2 * y;
        return y;
    }

    void clear() { z1 = 0; z2 = 0; }

private:
    // Bilinear transform of the second-order analog Butterworth prototype.
    void design(float fs, float fc, bool low) {
        if (!(fs > 0) || !std::isfinite(fs) || !std::isfinite(fc)) return;
        const double ratio = std::max(0.000001, std::min(0.499999, static_cast<double>(fc) / fs));
        const double k = std::tan(3.14159265358979323846 * ratio);
        const double square = k * k;
        const double damping = 1.4142135623730950488 * k;
        const double scale = 1.0 / (1.0 + damping + square);
        b0 = b2 = static_cast<float>((low ? square : 1.0) * scale);
        b1 = (low ? 2.f : -2.f) * b0;
        a1 = static_cast<float>(2.0 * (square - 1.0) * scale);
        a2 = static_cast<float>((1.0 - damping + square) * scale);
    }
};

inline float onePole(float fs, float fc) {
    if (!(fs > 0) || !std::isfinite(fs) || !std::isfinite(fc)) return 0.f;
    const float cutoff = std::max(0.f, std::min(fc, fs * 0.45f));
    return -std::expm1(-2.f * Pi * cutoff / fs);
}

struct Ring {
    std::vector<float> data;
    int mask = 0;
    int write = 0;

    void init(int minSize) {
        int capacity = 1;
        while (capacity < minSize && capacity < (1 << 29)) capacity *= 2;
        data.assign(capacity, 0.f);
        mask = capacity - 1;
        write = 0;
    }

    int size() const { return mask + 1; }

    void push(float x) {
        if (data.empty()) return;
        data[write] = x;
        write = (write + 1) & mask;
    }

    float read(float delay) const {
        if (data.empty() || !std::isfinite(delay)) return 0.f;
        const float offset = std::max(0.f, std::min(delay, static_cast<float>(mask)));
        const int whole = static_cast<int>(offset);
        const float fraction = offset - whole;
        const int recent = (write - 1 - whole) & mask;
        const int older = (recent - 1) & mask;
        return data[recent] * (1.f - fraction) + data[older] * fraction;
    }

    void clear() { std::fill(data.begin(), data.end(), 0.f); }
};

}
