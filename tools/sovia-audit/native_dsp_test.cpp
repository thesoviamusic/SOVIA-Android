#include "fx/dsp.h"
#include "fx/loudness.h"
#include "stage/hrtf.h"
#include "stage/tail.h"
#include <vector>
#include <cstring>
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

static void testRoomAndLoudness() {
    fx::LoudnessMeter meter;
    meter.configure(48000,1);
    std::vector<float> signal(48000*4);
    for(size_t i=0;i<signal.size();++i) signal[i]=0.1f*std::sin(2.0*3.14159265358979323846*1000*i/48000);
    float* plane=signal.data();
    meter.process(&plane,int(signal.size()));
    near(meter.reading().integrated,-23.0,0.3);
    near(meter.reading().truePeakDb,-20.0,0.3);
    near(meter.reading().range,0.0,0.2);
    meter.reset();
    std::fill(signal.begin(),signal.end(),0.f);
    signal[100]=std::numeric_limits<float>::quiet_NaN();
    meter.process(&plane,int(signal.size()));
    assert(meter.reading().integrated==fx::LoudnessMeter::None);
    meter.configure(0,1);
    meter.process(&plane,100);
    assert(meter.reading().truePeakDb==fx::LoudnessMeter::None);

    stage::Tail tail(48000);
    tail.setRoom(5,6,3,0.3f,0.5f);
    double energy=0;
    for(int i=0;i<96000;++i) {
        float l=0,r=0;
        if(i%128==0) tail.step(128);
        tail.run(i==0?1.f:0.f,l,r);
        assert(std::isfinite(l)&&std::isfinite(r));
        energy+=double(l)*l+double(r)*r;
    }
    assert(energy>0&&energy<100);
    tail.clear();
    tail.setRoom(0,std::numeric_limits<float>::quiet_NaN(),0,-1,2);
    for(int i=0;i<48000;++i) {
        float l,r;
        tail.step(1);
        tail.run(i==0?std::numeric_limits<float>::infinity():0.f,l,r);
        assert(std::isfinite(l)&&std::isfinite(r));
    }

    assert(!stage::loadHrtf(nullptr,0));
    std::vector<uint8_t> asset(24+4+4*4,0);
    std::memcpy(asset.data(),"MHRT",4);
    auto put32=[&](int offset,uint32_t value) {
        for(int i=0;i<4;++i) asset[offset+i]=uint8_t(value>>(8*i));
    };
    put32(4,1);put32(8,48000);put32(12,4);put32(16,1);
    float scale=1.f/32768.f;
    uint32_t bits;
    std::memcpy(&bits,&scale,4);put32(20,bits);
    asset[28]=0;asset[29]=64;
    assert(!stage::loadHrtf(asset.data(),asset.size()-1));
    assert(stage::loadHrtf(asset.data(),asset.size()));
    auto response=stage::hrtfFor(48000);
    assert(response&&response->taps==4&&response->count==1);
    near(response->leftOf(0)[3],0.5,1e-6);
    assert(!stage::hrtfFor(0));
    for(int rate:{24000,44100,48000,96000,192000}) {
        auto set=stage::hrtfFor(rate);
        assert(set&&set->taps>0);
        for(float v:set->left) assert(std::isfinite(v));
    }
    near(response->leftOf(0)[3],0.5,1e-6);
    std::cout << "PASS: loudness, room decay, HRTF validation and rate cache checks\\n";
}

int main() {
    testRoomAndLoudness();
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
