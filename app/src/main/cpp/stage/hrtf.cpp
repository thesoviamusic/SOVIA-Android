#include "hrtf.h"
#include <algorithm>
#include <atomic>
#include <cmath>
#include <cstring>
#include <map>
#include <mutex>
#include <new>

namespace stage {
namespace {
constexpr double Pi = 3.14159265358979323846;
constexpr int MaxTaps=1024, MaxMeasuredTaps=4096, MaxDirections=4096;
constexpr size_t MaxAssetBytes=32*1024*1024;
constexpr size_t RateCacheLimit=4;
struct Measured {
    int rate=0,taps=0;
    std::vector<float> directions,ears[2];
};
std::mutex mutex;
std::shared_ptr<const Measured> source;
std::map<int,std::shared_ptr<const HrtfSet>> cache;
std::vector<int> recent;
std::atomic<bool> ready{false};

bool validRate(int rate) { return rate>=8000 && rate<=384000; }
uint32_t u32(const uint8_t* p) {
    return uint32_t(p[0])|(uint32_t(p[1])<<8)|(uint32_t(p[2])<<16)|(uint32_t(p[3])<<24);
}
int s16(const uint8_t* p) {
    const int v=int(p[0])|(int(p[1])<<8);
    return v>=32768?v-65536:v;
}
float f32(const uint8_t* p) {
    const uint32_t bits=u32(p);
    float value;
    std::memcpy(&value,&bits,sizeof(value));
    return value;
}
void direction(Measured& m,int elevation,int azimuth,const float* left,const float* right) {
    const double el=elevation*Pi/180,az=azimuth*Pi/180;
    m.directions.insert(m.directions.end(),{
        float(std::cos(el)*std::sin(az)),float(std::sin(el)),float(std::cos(el)*std::cos(az))
    });
    m.ears[0].insert(m.ears[0].end(),left,left+m.taps);
    m.ears[1].insert(m.ears[1].end(),right,right+m.taps);
}
double sinc(double x) { return std::abs(x)<1e-12 ? 1.0 : std::sin(Pi*x)/(Pi*x); }

void convert(const float* input,int length,double ratio,float* reversed,int outLength) {
    // Lower the cutoff on downsampling, not upsampling; preserve IR area scaling.
    const double cutoff=std::min(1.0,ratio);
    const int radius=std::min(length,std::max(16,int(std::ceil(16.0/cutoff))));
    for (int i=0;i<outLength;++i) {
        const double position=i/ratio;
        const int center=int(std::floor(position));
        double sum=0;
        for (int j=std::max(0,center-radius);j<=std::min(length-1,center+radius);++j) {
            const double distance=position-j;
            const double window=0.5+0.5*std::cos(Pi*distance/(radius+1));
            sum+=input[j]*cutoff*sinc(cutoff*distance)*window;
        }
        reversed[outLength-1-i]=float(sum/ratio);
    }
}

std::shared_ptr<const HrtfSet> build(const Measured& m,int rate) {
    auto result=std::make_shared<HrtfSet>();
    const double ratio=double(rate)/m.rate;
    result->count=int(m.directions.size()/3);
    result->taps=std::max(1,std::min(MaxTaps,int(std::ceil(m.taps*ratio))));
    result->dirs=m.directions;
    const size_t count=size_t(result->count)*result->taps;
    result->left.resize(count);
    result->right.resize(count);
    for (int ear=0;ear<2;++ear) {
        auto& destination=ear==0?result->left:result->right;
        for (int d=0;d<result->count;++d) {
            const float* input=m.ears[ear].data()+size_t(d)*m.taps;
            float* output=destination.data()+size_t(d)*result->taps;
            if(rate==m.rate) std::reverse_copy(input,input+result->taps,output);
            else convert(input,m.taps,ratio,output,result->taps);
        }
    }
    return result;
}
}

int HrtfSet::nearest(float x,float y,float z) const {
    if (!std::isfinite(x)||!std::isfinite(y)||!std::isfinite(z)) return 0;
    int selected=0;
    double best=-1e300;
    for (int d=0;d<count;++d) {
        const float* v=dirs.data()+3*d;
        const double dot=double(v[0])*x+double(v[1])*y+double(v[2])*z;
        if(dot>best){best=dot;selected=d;}
    }
    return selected;
}

bool loadHrtf(const uint8_t* data,size_t size) {
    if(ready.load()) return true;
    if(!data||size<24||size>MaxAssetBytes||std::memcmp(data,"MHRT",4)!=0) return false;
    const uint32_t rate=u32(data+8),taps=u32(data+12),count=u32(data+16);
    const float scale=f32(data+20);
    if(u32(data+4)!=1||rate>384000||!validRate(int(rate))||
       taps==0||taps>MaxMeasuredTaps||count==0||count>MaxDirections||
       !std::isfinite(scale)||scale<=0||scale>1.f) return false;
    const size_t stride=4+size_t(taps)*4;
    if(count>(size-24)/stride) return false;
    try {
        auto m=std::make_shared<Measured>();
        m->rate=int(rate);
        m->taps=int(taps);
        m->directions.reserve(size_t(count)*6);
        for(auto& ear:m->ears) ear.reserve(size_t(count)*taps*2);
        std::vector<float> left(taps),right(taps);
        for(uint32_t d=0;d<count;++d) {
            const uint8_t* p=data+24+size_t(d)*stride;
            const int el=s16(p),az=s16(p+2);
            if(el < -90 || el > 90 || az < -180 || az > 180) return false;
            for(uint32_t t=0;t<taps;++t) {
                left[t]=s16(p+4+2*t)*scale;
                right[t]=s16(p+4+2*(taps+t))*scale;
            }
            direction(*m,el,az,left.data(),right.data());
            if(az>0&&az<180) direction(*m,el,-az,right.data(),left.data());
        }
        std::lock_guard<std::mutex> guard(mutex);
        if(!ready.load()){
            source=m;
            ready.store(true);
        }
        return true;
    } catch(const std::bad_alloc&) { return false; }
}

std::shared_ptr<const HrtfSet> hrtfFor(int rate) {
    if(!ready.load()||!validRate(rate)) return nullptr;
    std::lock_guard<std::mutex> guard(mutex);
    auto found=cache.find(rate);
    if(found!=cache.end()) {
        recent.erase(std::remove(recent.begin(),recent.end(),rate),recent.end());
        recent.push_back(rate);
        return found->second;
    }
    try {
        auto result=build(*source,rate);
        if(recent.size()>=RateCacheLimit) {
            cache.erase(recent.front());
            recent.erase(recent.begin());
        }
        cache.emplace(rate,result);
        recent.push_back(rate);
        return result;
    } catch(const std::bad_alloc&) { return nullptr; }
}
}
