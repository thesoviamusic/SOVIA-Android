#include "fx/dsp.h"
#include <cassert>
#include <cmath>
#include <complex>
#include <iostream>
#include <limits>

using namespace fx;

static void near(double a, double b, double tolerance) {
    if (!std::isfinite(a) || std::abs(a-b) > tolerance) {
        std::cerr << "Expected " << b << ", got " << a << ", tolerance " << tolerance << '\n';
        std::abort();
    }
}

int main() {
    int checks = 0;
    for (double rate : {44100.0,48000.0,96000.0,192000.0}) {
        for (float hz : {100.0f,1000.0f,8000.0f}) {
            for (float q : {0.5f,0.70710678f,2.0f}) {
                for (float gain : {-12.0f,0.0f,12.0f}) {
                    for (int shape = 0; shape < 8; ++shape) {
                        Biquad filter;
                        filter.set(static_cast<FilterShape>(shape),rate,hz,q,gain);
                        // Check the response against direct evaluation of the stored transfer function.
                        for (double probe : {50.0,500.0,1000.0,5000.0,18000.0}) {
                            const std::complex<double> z = std::polar(1.0,-2.0*3.14159265358979323846*probe/rate);
                            const auto numerator = static_cast<double>(filter.b0)+static_cast<double>(filter.b1)*z+static_cast<double>(filter.b2)*z*z;
                            const auto denominator = 1.0+static_cast<double>(filter.a1)*z+static_cast<double>(filter.a2)*z*z;
                            const double expected = std::abs(numerator/denominator);
                            near(filter.magnitude(rate,static_cast<float>(probe)),expected,2e-5*std::max(1.0,expected));
                            ++checks;
                        }
                        for (int i=0;i<2048;++i) assert(std::isfinite(filter.process(i==0?1.0f:0.0f)));
                    }
                }
            }
        }
    }

    Biquad filter;
    filter.set(FilterShape::Peak,48000,1000,0.70710678f,6);
    near(filter.magnitude(48000,1000),std::pow(10.0,6.0/20),0.001);
    filter.set(FilterShape::LowPass,48000,1000,0.70710678f);
    near(filter.magnitude(48000,1000),std::sqrt(0.5),0.001);
    filter.set(FilterShape::AllPass,48000,1000,0.70710678f);
    near(filter.magnitude(48000,4000),1.0,0.0001);
    filter.set(FilterShape::Peak,0,1000,1,6);
    near(filter.process(0.25f),0.25,1e-6);

    DelayLine line;
    near(line.read(1),0,0);
    line.prepare(64);
    for (int i=0;i<50;++i) line.write(static_cast<float>(i));
    near(line.read(1),49,0);
    near(line.read(5),45,0);
    near(line.readCubic(5.5f),44.5,1e-6);
    line.reset();
    near(line.read(1),0,0);

    Smoothed smooth;
    smooth.prepare(48000,20);
    smooth.snap(0);
    smooth.set(1);
    for (int i=0;i<960;++i) smooth.next();
    near(smooth.value,1.0-std::exp(-1.0),2e-5);

    OnePole pole;
    pole.setCutoff(48000,1000);
    for(int i=0;i<4800;++i) pole.lowpass(1);
    near(pole.z,1.0,1e-5);

    Noise first, second;
    for(int i=0;i<1000;++i) near(first.next(),second.next(),0);
    std::cout << "PASS: " << checks << " transfer-function comparisons and native DSP checks\n";
}
