// msh_ime KEYBOARD LAYOUT: HarmonyOS shows this keyboard with this one of its layouts ("subtypes", input_method_config.json in its HAP). HarmonyOS' own `ime -s` does the same without a layout (its trigger 3, the shell).
// Celia, its own keyboard, has English with a dictionary inside. Its page "Add keyboard" answers "System busy. Try again later." all the same while it is in Basic mode (KayboardAddLanguage.downloadDic: !isFullMode), because further dictionaries come from Huawei.
// Full mode is an agreement about personal data, which nobody but the user can make; the short setup guide leaves its page out. The layout itself needs none of that.
#include <dlfcn.h>
#include <stdio.h>
#include <string.h>
#include <unistd.h>
#define C "_ZN4OHOS12MiscServices21InputMethodController"
#define STRING "NSt3__h12basic_stringIcNS3_11char_traitsIcEENS3_9allocatorIcEEEE"
/// libc++'s std::string and what is given back through an address (sptr)
typedef struct { unsigned long cap,len; const char*p; } Text; typedef struct { void*p; long room[3]; } Ref;
static Text text(const char*s){ Text t={(strlen(s)+16&~15ul)|1,strlen(s),s}; return t; }
int main(int n,char**a){ if(n<3){ puts("msh_ime KEYBOARD LAYOUT"); return 2; } setvbuf(stdout,0,_IOLBF,0); void*l=dlopen("libinputmethod_client.z.so",RTLD_NOW); if(!l)l=dlopen("/system/lib64/platformsdk/libinputmethod_client.z.so",RTLD_NOW); if(!l){ printf("msh_ime: %s\n",dlerror()); return 1; }
  Ref(*get)(void)=(Ref(*)(void))dlsym(l,C "11GetInstanceEv"); int(*to)(void*,int,const Text*,const Text*,int)=(int(*)(void*,int,const Text*,const Text*,int))dlsym(l,C "17SwitchInputMethodENS0_13SwitchTriggerERK" STRING "SB_i"); if(!to)to=(int(*)(void*,int,const Text*,const Text*,int))dlsym(l,C "17SwitchInputMethodENS0_13SwitchTriggerERK" STRING "SB_"); // before users could be named
  if(!get||!to){ puts("msh_ime: this HarmonyOS has another way"); return 1; } Ref r=get(); if(!r.p){ puts("msh_ime: no input service"); return 1; } Text k=text(a[1]),s=text(a[2]); int e=to(r.p,3,&k,&s,-1); printf("msh_ime: %s, %s: %d\n",a[1],a[2],e); fflush(stdout); _exit(e?1:0); }
