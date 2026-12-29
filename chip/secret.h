// The secrets of one container. Onemony makes them on the phone (Chip.kt) and puts each service's part into /dev/msh_tee/<service>/.
#pragma once
#include <fcntl.h>
#include <stddef.h>
#include <sys/stat.h>
#include <unistd.h>
static inline long secret(const char*path,void*p,size_t max){ int f=open(path,O_RDONLY|O_CLOEXEC); if(f<0)return -1; size_t n=0; long r; while(n<max&&(r=read(f,(char*)p+n,max-n))>0)n+=r; close(f); return (long)n; }
