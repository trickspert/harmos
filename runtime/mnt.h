// The mounts that everybody sees. storage_daemon puts a user's files together from about 25 of them ("/storage/media/100/local" is really "/data/service/el2/100/hmdfs/account"),
// among them HarmonyOS' own file systems hmdfs (the files of all devices of an account in one tree) and sharefs (the same files with other rights). An app of Android can mount nothing,
// so the table lies in the shared memory and every path passes through it, after the table of the process (see "mounts" in sys.cc). The latest entry above a path counts.
// Included by sys.cc and, for the test, by tests/mounts.cc
#pragma once
struct GMnt{ u16 tl,sl; char t[126],s[126]; }; struct GMounts{ u32 n; GMnt m[200]; };
static bool g_under(const char*g,const char*t,int l){ return !memcmp(g,t,l)&&(!g[l]||g[l]=='/'); }
static bool g_map(const GMounts*G,const char*g,char*o,int cap){ if(!G||g[0]!='/'||(g[1]!='m'&&g[1]!='s'))return false; int gl=strlen(g); for(int i=(int)__atomic_load_n(&G->n,__ATOMIC_ACQUIRE)-1;i>=0;i--){ const GMnt&m=G->m[i]; int tl=__atomic_load_n(&m.tl,__ATOMIC_ACQUIRE); if(!tl||gl<tl||!g_under(g,m.t,tl))continue; if(m.sl+gl-tl+1>cap)return false; memcpy(o,m.s,m.sl); memcpy(o+m.sl,g+tl,gl-tl+1); return true; } return false; }
static bool g_put(GMounts*G,const char*t,int tl,const char*r,int rl,const char*s,int sl){ if(G->n==200||tl+rl>125||sl>125||!tl||!sl)return false; GMnt&m=G->m[G->n]; memcpy(m.t,t,tl); memcpy(m.t+tl,r,rl); m.t[tl+rl]=0; memcpy(m.s,s,sl); m.s[sl]=0; m.sl=sl; m.tl=tl+rl; __atomic_store_n(&G->n,G->n+1,__ATOMIC_RELEASE); return true; }
// s appears at t, with everything that is mounted below s
static bool g_add(GMounts*G,const char*t,const char*s){ char q[300],w[300]; if(!g_map(G,s,q,300)){ int l=strlen(s); if(l>=300)return false; memcpy(q,s,l+1); } if(!g_map(G,t,w,300)){ int l=strlen(t); if(l>=300)return false; memcpy(w,t,l+1); }
  int tl=strlen(t),l=strlen(s); if(eq(w,q)){ bool below=false; for(u32 i=0;i<G->n;i++)below|=G->m[i].tl>l&&g_under(G->m[i].t,s,l); if(!below||eq(s,t))return true; } u32 n=G->n; if(!g_put(G,t,tl,"",0,q,strlen(q)))return false;
  for(u32 i=0;i<n;i++){ GMnt m=G->m[i]; if(m.tl>l&&g_under(m.t,s,l)&&!g_put(G,t,tl,m.t+l,m.tl-l,m.s,m.sl))return false; } return true; }
static void g_del(GMounts*G,const char*t){ int l=strlen(t); for(u32 i=0;i<G->n;i++)if(G->m[i].tl>=l&&g_under(G->m[i].t,t,l))__atomic_store_n(&G->m[i].tl,(u16)0,__ATOMIC_RELEASE); u32 n=G->n; while(n&&!G->m[n-1].tl)n--; __atomic_store_n(&G->n,n,__ATOMIC_RELEASE); }
// the other names of the file p: the k-th one that really leads there
static bool g_name(const GMounts*G,const char*p,u32&k,char*o,int cap){ if(!G)return false; int pl=strlen(p); char q[600]; for(;k<G->n;){ const GMnt&m=G->m[k++]; if(!m.tl||m.sl>pl||!g_under(p,m.s,m.sl)||m.tl+pl-m.sl+1>cap)continue; memcpy(o,m.t,m.tl); memcpy(o+m.tl,p+m.sl,pl-m.sl+1); if(g_map(G,o,q,600)&&eq(q,p))return true; } return false; }
// a value out of the options of a mount: "a=1,cache_dir=/x/,merge"
static bool g_opt(const char*o,const char*k,char*v,int cap){ int kl=strlen(k); while(o&&*o){ const char*e=o; while(*e&&*e!=',')e++; if(e-o>=kl&&!memcmp(o,k,kl)&&(o+kl==e||o[kl]=='=')){ int l=o+kl==e?0:e-o-kl-1; if(l>=cap)return false; memcpy(v,o+kl+(l?1:0),l); while(l>1&&v[l-1]=='/')l--; v[l]=0; return true; } o=*e?e+1:e; } return false; }
// A photo that was picked reaches an app as file://media/Photo/ID/NAME/WHAT-IT-IS-CALLED.jpg, and the app opens "/data/storage/el2/media" with the rest behind it: a file system in the media library's own process (FUSE), "/mnt/data/100/media_fuse"
// outside of the app's tree. There is no /dev/fuse for an app of Android. The file itself is ".../files/Photo/NUMBER/NAME.jpg", with a number the address does not tell: this takes the address apart, media_file in sys.cc looks for it.
struct Media{ char dir[80]; const char*name,*end,*ext; }; // name to end is NAME, ext what comes from the last point on
static bool m_parts(const char*g,Media&m){ static const char a[]="/mnt/data/",b[]="/media_fuse/",c[]="/data/service/el2/",d[]="/hmdfs/account/files/"; if(strlen(g)<30||memcmp(g,a,sizeof a-1))return false; const char*u=g+sizeof a-1,*p=u; while(*p>='0'&&*p<='9')p++; int ul=p-u; if(!ul||ul>9||strlen(p)<sizeof b+9||memcmp(p,b,sizeof b-1))return false; const char*k=p+sizeof b-1; if(memcmp(k,"Photo/",6)&&memcmp(k,"Audio/",6))return false;
  p=k+6; const char*i=p; while(*p>='0'&&*p<='9')p++; if(p==i||*p!='/')return false; m.name=++p; while(*p&&*p!='/')p++; m.end=p; if(p==m.name||*p!='/'||!p[1]||m.name[0]=='.')return false; m.ext=0; for(p++;*p;p++){ if(*p=='/')return false; if(*p=='.')m.ext=p; } if(!m.ext)m.ext=p;
  char*o=m.dir; memcpy(o,c,sizeof c-1); o+=sizeof c-1; memcpy(o,u,ul); o+=ul; memcpy(o,d,sizeof d-1); o+=sizeof d-1; memcpy(o,k,5); o[5]=0; return true; }
