// Checks runtime/mnt.h on the computer with the list of mounts that storage_daemon really makes. usage: mounts storage_mount_info.json-lines (see the end); prints what fails
#include <cstdint>
#include <cstdio>
#include <cstdlib>
#include <cstring>
typedef uint16_t u16; typedef uint32_t u32; typedef int64_t i64;
static inline bool eq(const char*a,const char*b){ return !strcmp(a,b); }
#include "../runtime/mnt.h"
static GMounts G; static int bad;
static void is(const char*g,const char*want){ char o[600]; if(!g_map(&G,g,o,600))strcpy(o,g); if(strcmp(o,want)){ bad++; printf("WRONG %s\n   -> %s\n want %s\n",g,o,want); } }
static void hm(const char*d,const char*s){ const char*v[]={"/device_view/local","/merge_view","/cloud_merge_view"}; for(auto*x:v){ char w[300]; snprintf(w,300,"%s%s",d,x); if(!g_add(&G,w,s))bad++; } }
#define U "/mnt/user/100/"
#define F "/mnt/data/100/media_fuse/"
#define S "/data/service/el2/100/hmdfs/"
static void part(const char*g,const char*want){ Media m; char o[300]="-"; if(m_parts(g,m))snprintf(o,300,"%s|%.*s|%s",m.dir,(int)(m.end-m.name),m.name,m.ext); if(strcmp(o,want)){ bad++; printf("WRONG %s\n   -> %s\n want %s\n",g,o,want); } }
int main(){ auto add=[](const char*s,const char*d){ if(!g_add(&G,d,s)){ bad++; printf("no room\n"); } };
  add(U "nosharefs/docs",U "nosharefs/docs"); add(U "sharefs/docs",U "sharefs/docs"); add("/data/app/el1/100/base",U "nosharefs/appdata/el1/base");
  add(S "account","/storage/media/100/local"); add(S "account","/storage/cloud/100"); hm("/mnt/hmdfs/100/account",S "account"); add("/mnt/hmdfs/100/account/device_view","/storage/media/100"); add("/mnt/hmdfs/100/account/cloud_merge_view","/storage/cloud/100"); add("/mnt/hmdfs/100/account/device_view/local/files/Docs","/storage/cloud/100/files/Docs"); hm("/mnt/hmdfs/100/non_account",S "non_account"); add(S "cloud","/mnt/hmdfs/100/cloud");
  add("/data/app/el2/100/base",U "nosharefs/appdata/el2/base"); add("/mnt/hmdfs/100/cloud/data",U "nosharefs/appdata/el2/cloud"); add("/mnt/hmdfs/100/account/merge_view/data",U "nosharefs/appdata/el2/distributedfiles"); add("/data/app/el5/100/base",U "nosharefs/appdata/el5/base");
  add("/storage/media/100/local/files/Docs",U "currentUser/other"); add(U "nosharefs/appdata",U "currentUser/other/appdata"); add("/storage/media/100/local/files/Docs",U "currentUser/filemgr"); add(U "nosharefs/appdata",U "currentUser/filemgr/appdata"); add(U "currentUser/other",U "sharefs/docs/currentUser"); add(U "currentUser/filemgr",U "nosharefs/docs/currentUser");
  printf("%u entries\n",G.n);
  is("/storage/media/100/local/files/Photo/1/a.jpg",S "account/files/Photo/1/a.jpg"); is("/storage/media/100/local",S "account"); is("/storage/media/100","/mnt/hmdfs/100/account/device_view"); is("/storage/media/1000/x","/storage/media/1000/x");
  is("/mnt/hmdfs/100/account/merge_view/data/com.a/x",S "account/data/com.a/x"); is("/mnt/hmdfs/100/non_account/merge_view/data",S "non_account/data"); is("/storage/cloud/100/files/Docs/a",S "account/files/Docs/a");
  is(U "sharefs/docs/currentUser/Download/a.pdf",S "account/files/Docs/Download/a.pdf"); is(U "nosharefs/docs/currentUser/Documents",S "account/files/Docs/Documents"); is(U "sharefs/docs/currentUser/appdata/el2/base/com.a/f","/data/app/el2/100/base/com.a/f"); is(U "nosharefs/docs/currentUser/appdata/el2/distributedfiles/com.a",S "account/data/com.a"); is(U "sharefs/docs","/mnt/user/100/sharefs/docs"); is("/mnt/sandbox/100/x","/mnt/sandbox/100/x"); is(U "nosharefs/appdata/el2/cloud/a",S "cloud/data/a");
  u32 k=0; char o[600]; int n=0; bool docs=false,med=false; while(g_name(&G,S "account/files/Docs/Download/a",k,o,600)){ n++; docs|=eq(o,U "sharefs/docs/currentUser/Download/a"); med|=eq(o,"/storage/media/100/local/files/Docs/Download/a"); } if(!docs||!med){ bad++; printf("names: %d %d of %d\n",docs,med,n); }
  u32 before=G.n; add(S "account","/storage/media/100/local"); add("/storage/media/100/local/files/Docs",U "currentUser/other"); printf("again: %u -> %u entries\n",before,G.n); is(U "currentUser/other/appdata/el1/base/x","/data/app/el1/100/base/x");
  char v[200]; const char*op="local_dst=/mnt/x,user_id=100,ra_pages=512,cache_dir=/data/c/,cloud_disk"; if(!g_opt(op,"cloud_disk",v,200)||*v||!g_opt(op,"cache_dir",v,200)||strcmp(v,"/data/c")||g_opt(op,"merge",v,200)){ bad++; printf("options\n"); }
  g_del(&G,"/storage/media/100"); is("/storage/media/100/local/files","/storage/media/100/local/files"); is("/mnt/hmdfs/100/cloud/x",S "cloud/x");
  part(F "Photo/12/IMG_1766_001/a b.c.jpg","/data/service/el2/100/hmdfs/account/files/Photo|IMG_1766_001|.jpg"); part(F "Audio/3/AUD_1/x","/data/service/el2/100/hmdfs/account/files/Audio|AUD_1|"); part(F "Photo/12/IMG_1766_001","-"); part(F "Photo/12/IMG_1/x/y.jpg","-"); part(F "Photo/x/IMG_1/y.jpg","-"); part(F "Photo/1/.thumbs/y.jpg","-"); part(F "Photo","-"); part("/mnt/data/100/fuse/Photo/1/IMG_1/y.jpg","-"); part("/mnt","-"); part("/data/x","-");
  printf(bad?"%d WRONG\n":"all right\n",bad); return bad!=0; }
