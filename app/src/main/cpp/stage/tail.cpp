#include "tail.h"

namespace stage {
namespace {
constexpr float Spread[8]={1.f,1.137f,1.271f,1.414f,1.553f,1.693f,1.836f,1.972f};
constexpr float MaxSeconds=0.6f;
float bounded(float x,float lo,float hi,float fallback) {
    return std::isfinite(x)?std::max(lo,std::min(x,hi)):fallback;
}
void mix8(const float* y,float* out) {
    const float a=y[0]+y[1],b=y[0]-y[1],c=y[2]+y[3],d=y[2]-y[3];
    const float e=y[4]+y[5],f=y[4]-y[5],g=y[6]+y[7],h=y[6]-y[7];
    out[0]=(a+c)+(e+g);out[1]=(b+d)+(f+h);
    out[2]=(a-c)+(e-g);out[3]=(b-d)+(f-h);
    out[4]=(a+c)-(e+g);out[5]=(b+d)-(f+h);
    out[6]=(a-c)-(e-g);out[7]=(b-d)-(f-h);
}
}

Tail::Tail(float sampleRate):fs_(bounded(sampleRate,8000.f,384000.f,48000.f)) {
    const int capacity=static_cast<int>(MaxSeconds*fs_)+8;
    for(auto& line:lines_) line.init(capacity);
    pre_.init(static_cast<int>(0.15f*fs_)+8);
}

void Tail::setRoom(float width,float depth,float height,float absorption,float damping) {
    const double w=bounded(width,0.01f,1000.f,5.f);
    const double d=bounded(depth,0.01f,1000.f,5.f);
    const double h=bounded(height,0.01f,1000.f,3.f);
    const double volume=w*d*h,surface=2*(w*d+w*h+d*h);
    const double path=4*volume/surface;
    const double loss=bounded(absorption,0.02f,1.f,0.3f);
    const double rt60=std::max(0.15,std::min(3.5,0.161*volume/(surface*loss)));
    const double base=0.025+3*path/SpeedOfSound;
    double power=0;
    for(int i=0;i<Lines;++i) {
        const double duration=std::min(0.59,base*Spread[i]);
        lengthTarget_[i]=float(duration*fs_);
        feedbackTarget_[i]=float(std::pow(10.,-3*duration/rt60));
        power+=double(feedbackTarget_[i])*feedbackTarget_[i];
    }
    normTarget_=float(std::sqrt(std::max(0.,1-power/Lines)));
    dampTarget_=onePole(fs_,12000.f-9500.f*bounded(damping,0.f,1.f,0.5f));
    preTarget_=float(std::min(0.14,path/SpeedOfSound)*fs_);
    if(!primed_) {
        for(int i=0;i<Lines;++i) {
            length_[i]=lengthTarget_[i];
            feedback_[i]=feedbackTarget_[i];
        }
        norm_=normTarget_;
        dampCoef_=dampTarget_;
        preDelay_=preTarget_;
        primed_=true;
    }
}

void Tail::step(int frames) {
    if(frames<=0) return;
    const float blend=-std::expm1(-frames/(0.08f*fs_));
    for(int i=0;i<Lines;++i) {
        length_[i]+=(lengthTarget_[i]-length_[i])*blend;
        feedback_[i]+=(feedbackTarget_[i]-feedback_[i])*blend;
    }
    norm_+=(normTarget_-norm_)*blend;
    dampCoef_+=(dampTarget_-dampCoef_)*blend;
    preDelay_+=(preTarget_-preDelay_)*blend;
}

void Tail::run(float in,float& left,float& right) {
    pre_.push(std::isfinite(in)?in:0.f);
    const float excitation=pre_.read(preDelay_);
    float returns[Lines],mixed[Lines];
    for(int i=0;i<Lines;++i) {
        const float sample=lines_[i].read(length_[i]);
        damp_[i]+=(sample-damp_[i])*dampCoef_;
        if(!std::isfinite(damp_[i])) damp_[i]=0;
        returns[i]=damp_[i]*feedback_[i];
    }
    mix8(returns,mixed);
    constexpr float inverseRoot8=0.3535533905932738f;
    for(int i=0;i<Lines;++i) {
        const float x=excitation+mixed[i]*inverseRoot8;
        lines_[i].push(std::isfinite(x)?x+1e-20f:0.f);
    }
    left=norm_*(returns[0]-returns[2]+returns[4]-returns[6]+0.5f*returns[1]);
    right=norm_*(returns[1]+returns[3]-returns[5]-returns[7]+0.5f*returns[2]);
}

void Tail::clear() {
    for(auto& line:lines_) line.clear();
    pre_.clear();
    for(auto& value:damp_) value=0;
}
}
