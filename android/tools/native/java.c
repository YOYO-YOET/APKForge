#include <stdlib.h>
#include <stdio.h>
#include <string.h>
#include <dlfcn.h>
#include <malloc.h>
#include <limits.h>
typedef int (*launch_t)(int,char**,int,const char**, int,const char**,const char*,const char*,const char*,const char*,unsigned char,unsigned char,unsigned char,int);
int main(int argc,char **argv) {
    // Android's tagged pointers are incompatible with HotSpot's native pointers.
    mallopt(M_BIONIC_SET_HEAP_TAGGING_LEVEL, M_HEAP_TAGGING_LEVEL_NONE);
    const char *home=getenv("JAVA_HOME");
    if (!home || home[0]!='/') {fprintf(stderr,"JAVA_HOME missing\n");return 93;}
    char path[PATH_MAX];
    if (snprintf(path,sizeof(path),"%s/lib/libjli.so",home)>=(int)sizeof(path))return 94;
    void *jli=dlopen(path,RTLD_NOW | RTLD_GLOBAL);
    if (!jli){fprintf(stderr,"%s\n",dlerror());return 95;}
    launch_t launch=(launch_t)dlsym(jli,"JLI_Launch");
    if (!launch){fprintf(stderr,"%s\n",dlerror());return 96;}
    return launch(argc,argv,0,NULL,0,NULL,"17.0.21.1+0","17.0","java","openjdk",0,1,0,0);
}
