// libguard.so, a program: what has to go on without Android's framework while HarmonyOS has the phone (takeover.sh, Host.java). It runs as root, beside HarmonyOS and not under it, and needs nothing of either.
//   guard DIR            hands the touch panel and the keys to HarmonyOS, feeds the watchdog that Android's system_server left behind, keeps the framework down, and calls takeover.sh to go back: when the keys say so, when HarmonyOS' side has ended, when it does not get to a picture, when the phone gets too hot or empty.
//                        If going back takes too long it restarts the phone
//   as UID GROUPS LOG PROGRAM ...    runs a program with an app's rights and none of root's; what it says goes to LOG, opened with those rights too ("-": to where this one's goes)
//   cell ROOT RUN        tells HarmonyOS about the battery, which Android did before (Main.java, battery()); run with the app's rights
//   fresh ROOT RUN       what a run of HarmonyOS leaves of its sockets, parameters and helper goes, before the next one; with the app's rights
//   net                  Android's framework closes the network to every app that is not in front, and what it has said last goes on without it: that ends here. It says so anew when it starts again
//   enter PROGRAM ...            runs a program with the mounts of Android's first process, not those of the app that asked
//   devices              what it would listen to
#include "guard.h"
#include <dirent.h>
#include <errno.h>
#include <fcntl.h>
#include <grp.h>
#include <linux/bpf.h>
#include <linux/input.h>
#include <poll.h>
#include <sched.h>
#include <signal.h>
#include <stdarg.h>
#include <stdio.h>
#include <stdlib.h>
#include <sys/ioctl.h>
#include <sys/resource.h>
#include <sys/stat.h>
#include <sys/syscall.h>
#include <sys/wait.h>
#include <time.h>
#include <unistd.h>
#ifdef __ANDROID__
#include <sys/system_properties.h>
#endif
// for tests every path is below a folder, properties are files in it, and a device's abilities stand in a file beside it. The program on the phone has none of this
#ifdef GUARD_TEST
static const char*TOP=getenv("GUARD_TOP")?getenv("GUARD_TOP"):"";
#else
static const char*TOP="";
#endif
struct Path { char p[512]; Path(const char*a,const char*b=""){ snprintf(p,sizeof p,"%s%s%s",a==TOP||!*a?"":TOP,a,b); } operator const char*()const{ return p; } };
static ms_t now(){ timespec t; clock_gettime(CLOCK_MONOTONIC,&t); return t.tv_sec*1000ll+t.tv_nsec/1000000; }
static Ev at(){ timespec t; clock_gettime(CLOCK_MONOTONIC,&t); return {t.tv_sec,t.tv_nsec/1000,0,0,0}; }
static void say(const char*f,...){ time_t t=time(nullptr); tm b; localtime_r(&t,&b); char s[600]; int n=snprintf(s,sizeof s,"%02d:%02d:%02d guard: ",b.tm_hour,b.tm_min,b.tm_sec); va_list a; va_start(a,f); n+=vsnprintf(s+n,sizeof s-(size_t)n-1,f,a); va_end(a); if(n>(int)sizeof s-2)n=(int)sizeof s-2; s[n++]='\n'; if(write(1,s,(size_t)n)){} }
static int text(const char*p,char*b,size_t n){ int f=open(p,O_RDONLY|O_CLOEXEC); if(f<0){ b[0]=0; return -1; } ssize_t r=read(f,b,n-1); close(f); if(r<0)r=0; while(r&&(b[r-1]=='\n'||b[r-1]=='\r'||b[r-1]==' '))r--; b[r]=0; return (int)r; }
static long number(const char*p,long none){ char b[64]; return text(p,b,sizeof b)>0?strtol(b,nullptr,10):none; }
static bool there(const char*p){ return access(p,F_OK)==0; }
static bool over(const char*q,const char*s){ const Path p(strncmp(q,"/sys/",5)&&strncmp(q,"/proc/",6)?"":TOP,q); int f=open(p,O_WRONLY|O_CREAT|O_TRUNC|O_CLOEXEC,0600); if(f<0)return false; const ssize_t n=(ssize_t)strlen(s); const bool ok=write(f,s,(size_t)n)==n; close(f); return ok; }
static void property(const char*n,char(&v)[92]){
#ifdef __ANDROID__
  v[0]=0; __system_property_get(n,v);
#else
  text(Path("/prop/",n),v,sizeof v);
#endif
}
static void order(const char*n,const char*v){
#ifdef __ANDROID__
  __system_property_set(n,v);
#else
  FILE*f=fopen(Path("/orders"),"a"); if(f){ fprintf(f,"%s=%s\n",n,v); fclose(f); }
#endif
}

// ---- what there is to listen to ----
struct Dev { int fd=-1; char path[64]={},name[80]={}; bool touch=false,direct=false,volume=false,power=false; Panel p; };
static bool bit(const unsigned long*b,int n){ return b[n/(8*sizeof(long))]>>(n%(8*sizeof(long)))&1; }
static bool look(Dev&d){
#ifdef GUARD_TEST
  char c[600],q[600]; snprintf(q,sizeof q,"%s.caps",d.path); snprintf(c,sizeof c,"%s",(const char*)Path(q)); char b[256]; if(text(c,b,sizeof b)<=0)return false; char k[32]; if(sscanf(b,"%31s %79s %d %d %d %d",k,d.name,&d.p.x0,&d.p.x1,&d.p.y0,&d.p.y1)<2)return false; d.touch=strchr(k,'t'); d.volume=strchr(k,'v'); d.power=strchr(k,'p'); return true;
#else
  unsigned long k[KEY_CNT/64+1]={},a[ABS_CNT/64+1]={},pr[1]={}; if(ioctl(d.fd,EVIOCGNAME(sizeof d.name-1),d.name)<0)return false; ioctl(d.fd,EVIOCGBIT(EV_KEY,sizeof k),k); ioctl(d.fd,EVIOCGBIT(EV_ABS,sizeof a),a); ioctl(d.fd,EVIOCGPROP(sizeof pr),pr); int c=CLOCK_MONOTONIC; ioctl(d.fd,EVIOCSCLOCKID,&c);
  d.volume=bit(k,KEY_VOLUMEUP)||bit(k,KEY_VOLUMEDOWN); d.power=bit(k,KEY_POWER); if(bit(a,ABS_MT_POSITION_X)&&bit(a,ABS_MT_SLOT)&&!bit(pr,INPUT_PROP_POINTER)){ d.direct=bit(pr,INPUT_PROP_DIRECT); input_absinfo x={},y={}; if(!ioctl(d.fd,EVIOCGABS(ABS_MT_POSITION_X),&x)&&!ioctl(d.fd,EVIOCGABS(ABS_MT_POSITION_Y),&y)&&x.maximum>x.minimum&&y.maximum>y.minimum){ d.touch=true; d.p.x0=x.minimum; d.p.x1=x.maximum; d.p.y0=y.minimum; d.p.y1=y.maximum; } } return true;
#endif
}
// The keys of a headset or a keyboard have volume keys too: all are listened to. Of several touch panels the one that says it lies on a screen, then the one that calls itself a touch screen, not a pen's and not a second display's
static int devices(Dev*o,int most){ int n=0,best=-1,mark=-1; for(int i=0;i<64&&n<most;i++){ Dev d; snprintf(d.path,sizeof d.path,"/dev/input/event%d",i); d.fd=open(Path(d.path),O_RDONLY|O_NONBLOCK|O_CLOEXEC); if(d.fd<0)continue; if(!look(d)||!(d.touch||d.volume||d.power)){ close(d.fd); continue; } if(d.touch){ const int m=(d.direct?4:0)+(strstr(d.name,"touchscreen")||strstr(d.name,"_ts")||strstr(d.name,"touch_dev")?2:1)-(strstr(d.name,"pen")||strstr(d.name,"pad")||strstr(d.name,"sub")||strstr(d.name,"proximity")?2:0); if(best<0||m>mark){ mark=m; best=n; } } o[n++]=d; }
  for(int i=0;i<n;i++)if(i!=best)o[i].touch=false; return n; }

// ---- the guard ----
// out of Android's reach and out of the way: what keeps the way back open is ended last
static void aside(){ char me[16]; snprintf(me,sizeof me,"%d",(int)getpid()); over("/sys/fs/cgroup/cgroup.procs",me); over("/proc/self/oom_score_adj","-1000"); setpriority(PRIO_PROCESS,0,-10); }
struct Guard { char D[256]; Dev d[24]; int n=0,touch=-1,keys=-1,host=-1; long pid=0; Chord c; Fingers f; Judge j; pid_t way=-1,on=-1; ms_t begun=0,back=0; bool stopped=false,going=false,asleep=false,told=false,touched=false; char sf[92]={}; unsigned heard=0; int risen[3]={};
  Path in(const char*x)const{ char b[400]; snprintf(b,sizeof b,"%s/%s",D,x); Path p(""); snprintf(p.p,sizeof p.p,"%s",b); return p; }
  bool plan(const char*k,char*v,size_t n)const{ FILE*f=fopen(in("plan"),"r"); if(!f)return false; char l[600]; const size_t m=strlen(k); bool ok=false; while(!ok&&fgets(l,sizeof l,f))if(!strncmp(l,k,m)&&l[m]=='='){ l[strcspn(l,"\r\n")]=0; snprintf(v,n,"%s",l+m+1); ok=true; } fclose(f); return ok; }
  int planned(const char*k){ char v[64]; return plan(k,v,sizeof v)?atoi(v):0; }
  // these lie in the app's own folder, where HarmonyOS' programs can put anything: nothing but a pipe is written to
  static int pipe(const char*p){ int f=open(p,O_RDWR|O_NONBLOCK|O_CLOEXEC|O_NOFOLLOW); struct stat s; if(f>=0&&(fstat(f,&s)||!S_ISFIFO(s.st_mode))){ close(f); f=-1; errno=EINVAL; } return f; }
  static void send(int fd,const Ev*e,int n){ if(fd>=0&&write(fd,e,sizeof(Ev)*(size_t)n)){} }
  void key(int code,int v){ Ev e[2]={at(),at()}; e[0].type=E_KEY; e[0].code=(uint16_t)code; e[0].value=v; send(keys,e,2); if(v)heard|=1u<<(code-K_DOWN); else heard&=~(1u<<(code-K_DOWN)); }
  void hush(){ for(int k=K_DOWN;k<=K_POWER;k++)if(heard>>(k-K_DOWN)&1)key(k,0); }
  // feeding: an open file starts the watchdog's clock, "V" before the end tells it that nobody needs to be watched any more. Said again and again, as something may open it anew
  void feed(){ FILE*l=fopen(in("dogs"),"r"); if(!l)return; char p[128]; while(fgets(p,sizeof p,l)){ p[strcspn(p,"\r\n")]=0; if(strncmp(p,"/dev/",5)||strstr(p,".."))continue; int w=open(Path(p),O_WRONLY|O_CLOEXEC|O_NONBLOCK); if(w<0)continue; if(write(w,"V",1)!=1&&!told){ told=true; say("%s does not take what it is fed: %s",p,strerror(errno)); } close(w); } fclose(l); }
  // Android's init starts these again by itself. zygote would bring the framework back; the boot animation would lie behind HarmonyOS for as long as nobody ends it, and be seen where HarmonyOS leaves a hole (asoft-ios-android saw init start it on a Galaxy S25 Ultra)
  void down(){ static const char*const what[]={"zygote","zygote_secondary","bootanim"}; for(int i=0;i<3;i++){ char k[48],v[92]; snprintf(k,sizeof k,"init.svc.%s",what[i]); property(k,v); if(strcmp(v,"running")||there(in("android")))continue; order("ctl.stop",what[i]); if(++risen[i]<=5||risen[i]%100==0)say("%s has been started again (%d): stopped",what[i],risen[i]); } }
  void restart(const char*why){ say("the phone is restarted: %s",why); over(in("last"),"restart"); sync(); order("sys.powerctl","reboot,onemony"); if(*TOP)exit(9); sleep(15); over("/proc/sysrq-trigger","b"); sleep(5); }
  void home(const char*why){ if(way>=0||back)return; back=now(); say("back to Android: %s",why); hush(); f.leave(at(),[&](const Ev*e,int n){ send(touch,e,n); }); if(on>0){ kill(-on,SIGKILL); kill(on,SIGKILL); waitpid(on,nullptr,0); on=0; } way=script("back",why); if(way<0)restart("the way back could not be started"); }
  // in a session of its own, for Android's init ends a service with its whole process group, and every app is in zygote's: a root shell that an app has opened dies in the instant in which the framework is ended
  pid_t script(const char*what,const char*why)const{ const pid_t p=fork(); if(!p){ setsid(); char s[300]; snprintf(s,sizeof s,"%s/takeover.sh",D); execl(*TOP?"/bin/sh":"/system/bin/sh","sh",s,what,why,(char*)nullptr); _exit(127); } return p; }
  Seen see(){ Seen s; if(host>=0){ pollfd q={host,POLLIN,0}; s.host=poll(&q,1,0)<=0; } else if(pid>0)s.host=kill((pid_t)pid,0)==0||errno==EPERM; s.picture=there(in("picture")); s.ready=there(in("ready"))||touched; char v[92]; property("init.svc_debug_pid.surfaceflinger",v); s.compositor=!*sf||!strcmp(sf,v); s.heat=(int)number(Path("/sys/class/power_supply/battery/temp"),0); s.level=(int)number(Path("/sys/class/power_supply/battery/capacity"),100); char c[32]; text(Path("/sys/class/power_supply/battery/status"),c,sizeof c); s.charging=!strcmp(c,"Charging")||!strcmp(c,"Full"); return s; }
  int run(const char*dir){ snprintf(D,sizeof D,"%s",dir); signal(SIGPIPE,SIG_IGN); signal(SIGHUP,SIG_IGN); aside(); n=devices(d,24); bool v=false,p=false,t=false; for(int i=0;i<n;i++){ say("%s \"%s\"%s%s%s",d[i].path,d[i].name,d[i].touch?" touch":"",d[i].volume?" volume":"",d[i].power?" power":""); v|=d[i].volume; p|=d[i].power; if(d[i].touch){ t=true; f.p=d[i].p; } }
    f.p.w=planned("width"); f.p.h=planned("height"); f.p.turn=planned("turn")&3; if(!v||!t||f.p.w<=0||f.p.h<=0){ say("not armed: %s",!v?"no volume keys found, so there would be no way back":!t?"no touch panel found":"the plan has no size"); return 3; } if(!p)say("no power key found: the two volume keys, held for five seconds, go back");
    char q[400]; if(plan("touch",q,sizeof q))touch=pipe(q); if(plan("keys",q,sizeof q))keys=pipe(q); if(touch<0||keys<0){ say("not armed: HarmonyOS' input is not there: %s",strerror(errno)); return 3; }
    if(!over(in("guard.armed"),"1"))return 3; say("armed: panel %d..%d x %d..%d, picture %dx%d, turned %d",f.p.x0,f.p.x1,f.p.y0,f.p.y1,f.p.w,f.p.h,f.p.turn*90);
    ms_t fed=-10000,looked=-10000,held=-100000,asked=now(); for(;;){ pollfd q[24]; for(int i=0;i<n;i++)q[i]={d[i].fd,POLLIN,0}; poll(q,(nfds_t)n,c.all>=0||c.both>=0||c.taken?50:250); const ms_t T=now();
      if(!stopped&&there(in("stopped"))){ stopped=true; begun=T; property("init.svc_debug_pid.surfaceflinger",sf); pid=number(in("host.pid"),0); 
#ifdef SYS_pidfd_open
        if(pid>0)host=(int)syscall(SYS_pidfd_open,(pid_t)pid,0);
#endif
        for(int i=0;i<n;i++)ioctl(d[i].fd,EVIOCGRAB,1); say("Android's framework is ended; HarmonyOS' side is process %ld",pid); on=script("on",nullptr); if(on<0)home("HarmonyOS' start could not go on"); }
      for(int i=0;i<n;i++){ if(q[i].revents&(POLLHUP|POLLERR|POLLNVAL)&&!(q[i].revents&POLLIN)){ if(d[i].fd>=0){ say("%s is gone",d[i].path); close(d[i].fd); d[i].fd=-1; } continue; } if(!(q[i].revents&POLLIN))continue; Ev e[64]; ssize_t r=read(d[i].fd,e,sizeof e); if(r==0||(r<0&&errno!=EAGAIN&&errno!=EINTR)){ close(d[i].fd); d[i].fd=-1; continue; } for(int k=0;k<(int)(r/(ssize_t)sizeof(Ev));k++){ const Ev&x=e[k];
          if(x.type==E_KEY&&x.code>=K_DOWN&&x.code<=K_POWER&&x.value!=2){ const bool was=c.taken; c.press(x.code,x.value,T); if(c.taken&&!was)hush(); if(stopped&&!back&&!c.taken&&!was)key(x.code,x.value); }
          else if(d[i].touch&&stopped&&!back&&!asleep)f.one(x,[&](const Ev*o,int m){ if(!touched&&there(in("picture")))touched=true; send(touch,o,m); }); } }
      if(c.due(T)){ if(stopped)home("the keys were held"); else { over(in("stop"),"the keys were held"); say("the keys were held before Android was stopped: called off"); } }
      if(T-looked>=500){ looked=T; const bool a=there(in("asleep")); if(a&&!asleep)f.leave(at(),[&](const Ev*e,int n){ send(touch,e,n); }); asleep=a; char w[200];
        if(there(in("done"))){ say("done"); return 0; } if(!stopped){ if(T-asked>180000){ over(in("end"),"1"); say("nobody came: ends"); return 4; } continue; }
        if(!going&&there(in("go"))){ going=true; begun=T; say("HarmonyOS begins"); } if(on>0){ int st=0; if(waitpid(on,&st,WNOHANG)==on){ on=0; if(!going&&!there(in("go")))say("the start has ended before HarmonyOS began: %d",st); } }
        const bool android=there(in("android")); if(T-held>=10000){ held=T; over("/sys/power/wake_lock","onemony"); } if(!android){ if(T-fed>=2000){ fed=T; feed(); } down(); }
        if(!back){ if(text(in("ask"),w,sizeof w)>=0)home(*w?w:"it was asked for"); else if(const char*y=going||there(in("go"))?j.why(see(),T-begun):j.early(see(),T-begun,on>0))home(y); }
        else { int st; if(way>0&&waitpid(way,&st,WNOHANG)==way){ way=0; if(!there(in("done")))restart("the way back has failed"); } if(T-back>(planned("limit.back")>0?planned("limit.back"):240)*1000ll)restart("the way back takes too long"); } } } }
};

static const char*const CG="/sys/fs/cgroup/onemony/cgroup.procs";   // all of HarmonyOS in one place, so that all of it can be ended at once
static int as(int n,char**a){ const uid_t u=(uid_t)atoi(a[2]); if(n<6||u<10000){ fprintf(stderr,"guard as UID GROUPS LOG PROGRAM ...\n"); return 2; } gid_t g[64]; int k=0; for(char*s=strtok(a[3],",");s&&k<64;s=strtok(nullptr,","))g[k++]=(gid_t)atoi(s);
  char me[16]; snprintf(me,sizeof me,"%d",(int)getpid()); if(there(Path(CG)))over(CG,me); over("/proc/self/oom_score_adj","500"); setpriority(PRIO_PROCESS,0,0); rlimit l={32768,32768}; setrlimit(RLIMIT_NOFILE,&l); l={40,40}; setrlimit(RLIMIT_NICE,&l); umask(077); for(int f=3;f<1024;f++)close(f);
  if(setgroups((size_t)k,g)||setresgid(u,u,u)||setresuid(u,u,u)||getuid()!=u||geteuid()!=u||setuid(0)==0){ fprintf(stderr,"guard: the rights of user %u could not be taken: %s\n",u,strerror(errno)); return 126; }
  if(strcmp(a[4],"-")){ unlink(a[4]); int f=open(a[4],O_WRONLY|O_CREAT|O_EXCL|O_APPEND|O_NOFOLLOW,0600); if(f<0){ fprintf(stderr,"guard: %s: %s\n",a[4],strerror(errno)); return 125; } dup2(f,1); dup2(f,2); close(f); } execv(a[5],a+5); fprintf(stderr,"guard: %s: %s\n",a[5],strerror(errno)); return 127; }
static const char*const LEFT[]={"dev/unix/socket","dev/__parameters__"};
// ---- the battery ----
static void whole(const char*d,const char*n,const char*t){ char p[600],q[620]; snprintf(p,sizeof p,"%s/%s",d,n); snprintf(q,sizeof q,"%s.new",p); int f=open(q,O_WRONLY|O_CREAT|O_TRUNC|O_CLOEXEC|O_NOFOLLOW,0600); if(f<0)return; const bool ok=write(f,t,strlen(t))==(ssize_t)strlen(t); close(f); if(ok)rename(q,p); }
static void in_place(const char*d,const char*n,const char*t){ char p[600]; snprintf(p,sizeof p,"%s/%s",d,n); int f=open(p,O_WRONLY|O_CREAT|O_CLOEXEC|O_NOFOLLOW,0600); if(f<0)return; if(write(f,t,strlen(t))>0&&ftruncate(f,(off_t)strlen(t))){} close(f); }   // the battery driver keeps these open
static int cell(int n,char**a){ if(n!=4)return 2; char d[512],u[512],was[2048]=""; snprintf(d,sizeof d,"%s/sys/class/power_supply/battery",a[2]); snprintf(u,sizeof u,"%s/sys/class/power_supply/usb",a[2]); static const char*const k[]={"present","status","health","technology","temp","voltage_now","current_now","charge_counter","capacity"}; const char*const src="/sys/class/power_supply/";
  for(;;){ char e[2048],l[256]; int m=snprintf(e,sizeof e,"change@/devices/platform/msh_battery/power_supply/battery\nACTION=change\nDEVPATH=/devices/platform/msh_battery/power_supply/battery\nSUBSYSTEM=power_supply\nPOWER_SUPPLY_NAME=battery\nPOWER_SUPPLY_TYPE=Battery\n"); char v[9][64]; for(int i=0;i<9;i++){ char p[128]; snprintf(p,sizeof p,"%sbattery/%s",src,k[i]); text(Path(p),v[i],sizeof v[i]); char up[32]; int c=0; for(;k[i][c];c++)up[c]=k[i][c]>='a'&&k[i][c]<='z'?(char)(k[i][c]-32):k[i][c]; up[c]=0; if(*v[i])m+=snprintf(e+m,sizeof e-(size_t)m,"POWER_SUPPLY_%s=%s\n",up,v[i]); }
    if(*v[8]&&strcmp(e,was)){ memcpy(was,e,sizeof e); for(int i=0;i<9;i++)if(*v[i]){ snprintf(l,sizeof l,"%s\n",v[i]); in_place(d,k[i],l); } char on[16]; bool plug=!strcmp(v[1],"Charging")||!strcmp(v[1],"Full"); static const char*const from[]={"usb/online","ac/online","wireless/online"}; for(const char*x:from){ char p[128]; snprintf(p,sizeof p,"%s%s",src,x); if(text(Path(p),on,sizeof on)>0&&*on=='1')plug=true; } in_place(u,"online",plug?"1\n":"0\n"); whole(a[3],"uevent",e); }
#ifdef GUARD_TEST
    return 0;
#endif
    sleep(5); } }
static void empty(const char*d,int deep){ DIR*o=opendir(d); if(!o)return; while(dirent*e=readdir(o)){ if(!strcmp(e->d_name,".")||!strcmp(e->d_name,".."))continue; if(unlinkat(dirfd(o),e->d_name,0)&&deep<8){ char p[700]; if(snprintf(p,sizeof p,"%s/%s",d,e->d_name)<(int)sizeof p){ empty(p,deep+1); unlinkat(dirfd(o),e->d_name,AT_REMOVEDIR); } } } closedir(o); }
static int fresh(int n,char**a){ if(n!=4||getuid()<10000||*a[2]!='/'||*a[3]!='/')return 2; char p[600]; for(const char*x:LEFT){ snprintf(p,sizeof p,"%s/%s",a[2],x); empty(p,0); } snprintf(p,sizeof p,"%s/arena",a[3]); unlink(p); return 0; }
static int enter(int n,char**a){ if(n<3)return 2; int f=open("/proc/1/ns/mnt",O_RDONLY|O_CLOEXEC); if(f<0||setns(f,CLONE_NEWNS))fprintf(stderr,"guard: the mounts of the first process: %s\n",strerror(errno)); if(chdir("/")){} execvp(a[2],a+2); fprintf(stderr,"guard: %s: %s\n",a[2],strerror(errno)); return 127; }
// which of the framework's lists of apps count: one word for all of them (netd's maps, Android 13 and later; bpf_progs/netd.h, UID_RULES_CONFIGURATION_KEY). 0 is what it has before the framework has begun
static int net(){ const char*path="/sys/fs/bpf/netd_shared/map_netd_configuration_map"; union bpf_attr b; memset(&b,0,sizeof b); b.pathname=(__u64)(uintptr_t)path; int f=(int)syscall(__NR_bpf,BPF_OBJ_GET,&b,sizeof b); if(f<0){ printf("the lists of apps cannot be opened: %s\n",strerror(errno)); return errno==ENOENT?0:1; }
  __u32 key=0,was=0,none=0; memset(&b,0,sizeof b); b.map_fd=(__u32)f; b.key=(__u64)(uintptr_t)&key; b.value=(__u64)(uintptr_t)&was; if(syscall(__NR_bpf,BPF_MAP_LOOKUP_ELEM,&b,sizeof b)){ printf("the lists of apps cannot be read: %s\n",strerror(errno)); return 1; }
  memset(&b,0,sizeof b); b.map_fd=(__u32)f; b.key=(__u64)(uintptr_t)&key; b.value=(__u64)(uintptr_t)&none; b.flags=BPF_ANY; if(was&&syscall(__NR_bpf,BPF_MAP_UPDATE_ELEM,&b,sizeof b)){ printf("the lists of apps cannot be changed: %s\n",strerror(errno)); return 1; } printf("Android's lists of apps no longer count (%#x)\n",was); return 0; }
int main(int n,char**a){ if(n==2&&!strcmp(a[1],"net"))return net(); if(n>=3&&!strcmp(a[1],"guard")){ static Guard g; return g.run(a[2]); } if(n>=6&&!strcmp(a[1],"as"))return as(n,a); if(n>=2&&!strcmp(a[1],"cell"))return cell(n,a); if(n>=2&&!strcmp(a[1],"fresh"))return fresh(n,a); if(n>=3&&!strcmp(a[1],"enter"))return enter(n,a);
  if(n==2&&!strcmp(a[1],"devices")){ static Dev d[24]; int k=devices(d,24); for(int i=0;i<k;i++)printf("%s%s%s%s %s\n",d[i].path,d[i].touch?" touch":"",d[i].volume?" volume":"",d[i].power?" power":"",d[i].name); return k?0:1; } fprintf(stderr,"guard guard DIR | as UID GROUPS LOG PROGRAM ... | cell ROOT RUN | net | enter PROGRAM ... | devices\n"); return 2; }
