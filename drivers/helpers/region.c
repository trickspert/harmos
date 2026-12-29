// msh_region REGION: HarmonyOS lies in this country ("US"), as if it had been chosen in its Settings under Language & region (I18nServiceAbility::SetSystemRegion; it wants the permission UPDATE_CONFIGURATION, which i18n_service itself has).
// HUAWEI ID's login page goes by it (AccountLoginUtil.getDefaultLoginMethod): in China it wants a phone number and a code by SMS, everywhere else "Phone/Email/Login ID" and a password.
#include <dlfcn.h>
#include <stdio.h>
#include <string.h>
#include <unistd.h>
#define STRING "NSt3__h12basic_stringIcNS3_11char_traitsIcEENS3_9allocatorIcEEEE"
/// libc++'s std::string
typedef struct { unsigned long cap,len; const char*p; } Text;
int main(int n,char**a){ if(n<2||strlen(a[1])!=2){ puts("msh_region REGION, two letters"); return 2; } setvbuf(stdout,0,_IOLBF,0); void*l=dlopen("libi18n_sa_client.z.so",RTLD_NOW); if(!l)l=dlopen("/system/lib64/platformsdk/libi18n_sa_client.z.so",RTLD_NOW); if(!l){ printf("msh_region: %s\n",dlerror()); return 1; }
  int(*set)(const Text*)=(int(*)(const Text*))dlsym(l,"_ZN4OHOS6Global4I18n24I18nServiceAbilityClient15SetSystemRegionERK" STRING); if(!set){ puts("msh_region: this HarmonyOS has another way"); return 1; }
  Text t={(strlen(a[1])+16&~15ul)|1,strlen(a[1]),a[1]}; int e=set(&t); printf("msh_region: %s: %d\n",a[1],e); fflush(stdout); _exit(e?1:0); }
