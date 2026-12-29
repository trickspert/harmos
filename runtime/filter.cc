// The net under the patched C library: any other place that makes one of our calls is caught by seccomp and answered in a signal handler.
#include "rt.h"
#include "calls.h"
struct Bpf{ u16 code; u8 jt,jf; u32 k; }; struct Prog{ u16 len; Bpf*f; };
static const u16 nrs[]={
#define X(n) n,
CALLS(X)
#undef X
};
enum{ NC=sizeof nrs/2 };
// The number is looked at first: the kernel then remembers for each harmless call that it is always allowed, and does not even run the filter.
int install_filter(){ static Bpf f[600]; int n=0; auto op=[&](u16 c,u32 k,u8 t=0,u8 e=0){ f[n++]={c,t,e,k}; }; op(0x20,0);
  // What Android's own filter refuses to apps and HarmonyOS asks for: keys (217-219), fanotify and file handles (262-265), io_uring (425-427), the new mount calls (428-433). Started by root there is no such filter.
  // They have to be missing there as well: io_uring would open paths past the runtime, in Android's tree instead of HarmonyOS'.
  static const u16 none[][2]={{217,219},{262,265},{425,433}}; for(auto&r:none){ op(0x35,r[0],0,2); op(0x35,r[1]+1u,1,0); op(0x06,0x00050000|ENOSYS); }
  // ranges of allowed / caught numbers, searched by halves
  u32 b[2*NC+2]; int nb=0; for(int i=0;i<NC;i++){ if(!i||nrs[i]!=nrs[i-1]+1){ b[nb++]=nrs[i]; } if(i==NC-1||nrs[i+1]!=nrs[i]+1)b[nb++]=nrs[i]+1; }
  struct R{ static void go(Bpf*f,int&n,u32*b,int lo,int hi){ if(lo==hi){ f[n++]={0x06,0,0,(lo&1)?1u:0x7fff0000u}; return; } int m=(lo+hi)/2; int at=n++; int l0=n; go(f,n,b,lo,m); int len=n-l0; f[at]={0x35,0,0,b[m]}; if(len>255)die("filter too long"); f[at].jt=(u8)len; go(f,n,b,m+1,hi); } };
  R::go(f,n,b,0,nb);  // returns 1 (= a mark) where the call is ours; replaced now by the look at where it came from
  int end=n; for(int i=1;i<end;i++)if(f[i].code==0x06&&f[i].k==1)f[i]={0x05,0,0,(u32)(end-i-1)};
  op(0x20,12); op(0x15,(u32)(RT_BASE>>32),0,2); op(0x20,8); op(0x35,(u32)(RT_END-RT_BASE),0,1); op(0x06,0x00030000); op(0x06,0x7fff0000);
  Prog p={(u16)n,f}; i64 r=sc(N_prctl,38,1,0,0,0); if(r)return r; return sc(N_prctl,22,2,(u64)&p); }
struct Info{ int sig,err,code,pad; u64 addr; int nr; u32 arch; };
struct Uc{ u64 flags,link,ss_sp; int ss_flags,p0; u64 ss_size; u64 mask; u8 p1[120]; u64 p2; u64 fault; u64 x[31]; u64 sp,pc,pstate; };
u64*sig_mask_of_caller; // unused by patched calls
extern "C" void rt_sigreturn();
static u64 nsig;
static void on_sys(int,Info*i,Uc*u){ if(i->code!=1){ return; } if(u->pc-RT_BASE<RT_END-RT_BASE){ static u64 told[8]; u32 n=(u32)u->x[8]; if(n<512&&!(told[n>>6]>>(n&63)&1)){ told[n>>6]|=1ul<<(n&63); say("[refused by Android] call %d\n",(u64)n); } u->x[0]=-ENOSYS; return; }  // Android's own filter for apps
  if(trace&&__atomic_fetch_add(&nsig,1,0)<200)say("[sigsys] call %d from %x\n",(u64)u->x[8],u->pc);
  if(u->x[8]==135){ u64 o=u->mask,*s=(u64*)u->x[1]; if(s){ u64 m=*s; u->mask=u->x[0]==0?o|m:u->x[0]==1?o&~m:m; u->mask&=~(1ul<<30); } if(u->x[2])*(u64*)u->x[2]=o; u->x[0]=0; return; }
  u->x[0]=rt_sys(u->x); }
struct Ksa{ void*h; u64 flags; void*rest; u64 mask; };
void install_sigsys(){ Ksa a={(void*)on_sys,0x4|0x40000000|0x08000000|0x04000000|0x10000000,(void*)rt_sigreturn,0}; sc(N_sigaction,31,(u64)&a,0,8); u64 m=1ul<<30; sc(N_sigprocmask,1,(u64)&m,0,8); }
