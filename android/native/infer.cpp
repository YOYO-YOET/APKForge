#include "llama.h"
#include <algorithm>
#include <string>
#include <vector>
#include <cstdio>
#include <cstring>
#include <unistd.h>
#include <atomic>
#include <iostream>
#ifdef __ANDROID__
#include <jni.h>
#endif
static std::atomic<bool> stopped(false);
static int model_fd = -1;
#ifdef _WIN32
#include <windows.h>
#include <fcntl.h>
#include <io.h>
static std::string selected;
#else
// Only the read-only descriptor delivered by Binder can be read by ggml.
extern "C" FILE * __wrap_ggml_fopen(const char * name, const char * mode) {
    if (strcmp(name,"forge.gguf") || strcmp(mode,"rb") || model_fd<0) return nullptr;
    int fd=dup(model_fd);
    if(fd<0) return nullptr;
    lseek(fd,0,SEEK_SET);
    return fdopen(fd,mode);
}
#endif
static bool stop(void*) {return stopped.load();}
static bool progress(float,void*) {return !stop(nullptr);}
static std::string run(int fd, std::string prompt,int threads,int cap){
    stopped=false; model_fd=fd;
    llama_backend_init();
    auto mp=llama_model_default_params();
    mp.n_gpu_layers=0; mp.use_mmap=true; mp.progress_callback=progress;
#ifdef _WIN32
    auto *m=llama_model_load_from_file(selected.c_str(),mp);
#else
    auto *m=llama_model_load_from_file("forge.gguf",mp);
#endif
    if(!m) return "";
    auto *v=llama_model_get_vocab(m);
    std::vector<llama_token> tok(prompt.size()+16);
    int n=llama_tokenize(v,prompt.data(),prompt.size(),tok.data(),tok.size(),false,true);
    if(n<=0||n>cap-128){llama_model_free(m);return "";}
    auto p=llama_context_default_params();
    p.n_threads=p.n_threads_batch=threads;p.n_ctx=cap;p.n_batch=p.n_ubatch=128;
    p.abort_callback=stop;
    auto *ctx=llama_init_from_model(m,p);
    if(!ctx){llama_model_free(m);return "";}
    auto *s=llama_sampler_init_greedy();
    std::string out;
    for(int i=0;i<n;i+=128){
        auto b=llama_batch_get_one(tok.data()+i,std::min(128,n-i));
        if(llama_decode(ctx,b)) goto done;
    }
    for(int i=0;i<std::min(512,cap-n)&&!stopped;i++){
        auto t=llama_sampler_sample(s,ctx,-1);
        if(llama_vocab_is_eog(v,t)) break;
        char bytes[512]; int l=llama_token_to_piece(v,t,bytes,sizeof(bytes),0,false);
        if(l<0){out.clear();break;} out.append(bytes,l);
        if(out.size()>16384){out.clear();break;}
        if(llama_decode(ctx,llama_batch_get_one(&t,1))){out.clear();break;}
    }
done:
    llama_sampler_free(s); llama_free(ctx); llama_model_free(m); llama_backend_free(); model_fd=-1;
    return out;
}
#ifdef __ANDROID__
extern "C" JNIEXPORT void JNICALL Java_com_yoet_apkforge_mobile_Inference_cancel(JNIEnv*,jclass){stopped=true;}
extern "C" JNIEXPORT jbyteArray JNICALL Java_com_yoet_apkforge_mobile_Inference_infer(JNIEnv* e,jclass,jint fd,jbyteArray msg,jint threads,jint cap){
    std::string input(e->GetArrayLength(msg),' ');
    e->GetByteArrayRegion(msg,0,input.size(),(jbyte*)input.data());
    auto out=run(fd,input,threads,cap);
    auto a=e->NewByteArray(out.size()); e->SetByteArrayRegion(a,0,out.size(),(jbyte*)out.data());return a;
}
#elif defined(_WIN32)
int wmain(int argc,wchar_t** argv){
    if(argc!=2)return 2;
    char path[32768];if(!WideCharToMultiByte(CP_UTF8,0,argv[1],-1,path,sizeof path,nullptr,nullptr))return 3;
    selected=path;_setmode(_fileno(stdin),_O_BINARY);_setmode(_fileno(stdout),_O_BINARY);
    std::string prompt((std::istreambuf_iterator<char>(std::cin)),{});
    if(prompt.size()>8192)return 4;
    MEMORYSTATUSEX info={};info.dwLength=sizeof info;GlobalMemoryStatusEx(&info);
    SYSTEM_INFO cpu;GetSystemInfo(&cpu);
    auto r=run(-1,prompt,std::min(4,(int)cpu.dwNumberOfProcessors),info.ullAvailPhys>3000000000ULL?3072:1536);
    std::cout<<r;return r.empty();
}
#else
int main(int argc,char**argv){
    FILE* f=fopen(argv[1],"rb"); if(!f)return 2;
    std::string prompt((std::istreambuf_iterator<char>(std::cin)),{});
    auto r=run(fileno(f),prompt,4,2048);std::cout<<r;return r.empty();
}
#endif
