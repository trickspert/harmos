// The guard's judgement, apart from any device, so that it can be tried on a computer (tests/guard.cc): when the keys mean "back to Android", what the touch panel's words mean to HarmonyOS, and when a run is given up.
#pragma once
#include <stdint.h>
#include <string.h>
typedef int64_t ms_t;
struct Ev { int64_t s,us; uint16_t type,code; int32_t value; }; static_assert(sizeof(Ev)==24);   // the kernel's input_event on 64 bits
enum { E_SYN=0,E_KEY=1,E_ABS=3, K_DOWN=114,K_UP=115,K_POWER=116,K_TOUCH=0x14a, A_X=0,A_Y=1,A_SLOT=0x2f,A_MX=0x35,A_MY=0x36,A_ID=0x39, S_DROPPED=3 };

// ---- the way back: both volume keys and the power key together ----
// Samsung's own restart waits for power and volume down for some seconds, so ours has to be sooner. A key's contact may open for an instant while it is held: that is no release.
struct Chord {
  enum { ALL=1500, BOTH=5000, SLIP=300 };          // all three so long; without the power key, should it not be heard: the two volume keys so long
  struct Key { bool on=false; ms_t off=-1000000; bool held(ms_t t)const{ return on||t-off<SLIP; } } up,down,power; ms_t all=-1,both=-1; bool taken=false;
  Key*key(int code){ return code==K_UP?&up:code==K_DOWN?&down:code==K_POWER?&power:nullptr; }
  void press(int code,bool on,ms_t t){ Key*k=key(code); if(!k||k->on==on)return; k->on=on; if(!on)k->off=t; look(t); }
  void look(ms_t t){ const bool two=up.held(t)&&down.held(t),three=two&&power.held(t); if(!two)both=-1; else if(both<0&&up.on&&down.on)both=t; if(!three)all=-1; else if(all<0&&up.on&&down.on&&power.on){ all=t; taken=true; } if(!up.held(t)&&!down.held(t)&&!power.held(t))taken=false; }
  // `taken`: the keys belong to the chord now, HarmonyOS hears nothing of them until all are let go
  bool due(ms_t t){ look(t); if((all>=0&&t-all>=ALL)||(both>=0&&t-both>=BOTH)){ all=both=-1; return true; } return false; }
};

// ---- fingers ----
struct Panel { int w=0,h=0,turn=0; int x0=0,x1=0,y0=0,y1=0; };   // w h: HarmonyOS' picture; turn: Android's rotation of the screen, 0 to 3; x0..y1: what the touch panel says at its edges
static inline int within(int v,int n){ return v<0?0:v>=n?n-1:v; }
static inline void place(const Panel&p,int rx,int ry,int&x,int&y){ const double u=(double)(rx-p.x0)/(p.x1-p.x0+1),v=(double)(ry-p.y0)/(p.y1-p.y0+1); const double a=p.turn==0?u:p.turn==1?v:p.turn==2?1-u:1-v,b=p.turn==0?v:p.turn==1?1-u:p.turn==2?1-v:u; x=within((int)(a*p.w),p.w); y=within((int)(b*p.h),p.h); }
// The panel's events (multitouch protocol B) in, HarmonyOS' out, a whole picture of the hand at a time. The same words that Main.java writes for Android's fingers.
struct Fingers { enum { N=10, MOST=N*4+4 }; struct F{ int x=0,y=0; bool on=false,told=false,moved=false; } f[N]; int slot=0,down=0,track=0; bool lost=false; Panel p;
  template<class O> void one(const Ev&e,O out){
    if(e.type==E_SYN&&e.code==S_DROPPED){ lost=true; return; }                                    // the kernel had no room: what is missing cannot be known, so all fingers leave
    if(e.type==E_SYN&&e.code==0){ if(lost){ lost=false; for(auto&q:f)q.on=false; } tell(e,out); return; }
    if(e.type!=E_ABS||lost)return; if(e.code==A_SLOT){ slot=e.value; return; } if(slot<0||slot>=N)return; F&q=f[slot];
    if(e.code==A_ID){ if(e.value<0)q.on=false; else { if(q.told&&q.on)again|=1<<slot; q.on=true; q.moved=true; } } else if(e.code==A_MX){ q.x=e.value; q.moved=true; } else if(e.code==A_MY){ q.y=e.value; q.moved=true; } }
  // all of them up: HarmonyOS' screen goes off, or Android comes back
  template<class O> void leave(const Ev&at,O out){ for(auto&q:f)q.on=false; again=0; tell(at,out); }
private: int again=0;
  template<class O> void tell(const Ev&at,O out){ Ev o[MOST*2]; int n=0; auto put=[&](int t,int c,int v){ o[n++]={at.s,at.us,(uint16_t)t,(uint16_t)c,v}; }; const int before=down; bool first=true;
    for(int i=0;i<N;i++){ F&q=f[i]; if((again>>i&1)&&q.told){ put(E_ABS,A_SLOT,i); put(E_ABS,A_ID,-1); q.told=false; down--; } if(!q.on){ if(q.told){ put(E_ABS,A_SLOT,i); put(E_ABS,A_ID,-1); q.told=false; down--; } q.moved=false; continue; } if(!q.moved&&q.told){ first=false; continue; }
      int x,y; place(p,q.x,q.y,x,y); put(E_ABS,A_SLOT,i); if(!q.told){ put(E_ABS,A_ID,++track&0xffff); q.told=true; down++; } put(E_ABS,A_MX,x); put(E_ABS,A_MY,y); if(first){ put(E_ABS,A_X,x); put(E_ABS,A_Y,y); first=false; } q.moved=false; }
    again=0; if((before==0)!=(down==0))put(E_KEY,K_TOUCH,down?1:0); if(n){ put(E_SYN,0,0); out(o,n); } }
};

// ---- when it is given up ----
struct Seen { bool host=true,picture=false,ready=false,compositor=true; int heat=0,level=100; bool charging=false; };   // heat: the battery's, in tenths of a degree
struct Judge { enum { BEGIN=60, PICTURE=240, READY=900, HOT=480, HOT_FOR=10, EMPTY=3 }; ms_t hot=-1;
  // ready: also when someone touches it, because HarmonyOS' own setup guide may take as long as it likes. `t`: milliseconds since HarmonyOS was started in Android's place; null: go on
  const char*why(const Seen&s,ms_t t){ if(!s.host)return "HarmonyOS' side has ended"; if(!s.compositor)return "Android's compositor has started anew"; if(s.heat<HOT)hot=-1; else if(hot<0)hot=t; if(hot>=0&&t-hot>=HOT_FOR*1000)return "the battery is too hot"; if(s.level<=EMPTY&&!s.charging)return "the battery is empty";
    if(!s.picture&&t>PICTURE*1000)return "HarmonyOS has shown no picture"; if(!s.ready&&t>READY*1000)return "HarmonyOS did not come to its home screen"; return nullptr; }
  // between Android's end and HarmonyOS' beginning, which takes some seconds; `at`: takeover.sh is still at it, `t`: since Android's end
  const char*early(const Seen&s,ms_t t,bool at){ if(const char*y=why(s,0))return y; return !at?"HarmonyOS was never started: its start broke off":t>BEGIN*1000?"HarmonyOS was never started: its start takes too long":nullptr; } };
