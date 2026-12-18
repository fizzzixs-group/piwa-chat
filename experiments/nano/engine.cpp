#include "llama.h"
#include <algorithm>
#include <string>
#include <vector>
#include <chrono>
#include <cstdio>
using namespace std;
static llama_model *model;
static llama_context *ctx;
static vector<llama_token> cache;
template<typename Callback>
static int generate(const string& path,const string& input,Callback write,unsigned seed){
 if(!model){
  llama_backend_init();
  model=llama_model_load_from_file(path.c_str(),llama_model_default_params());
  if(!model)return -1;
 }
 if(!ctx){
  auto opt=llama_context_default_params();
  opt.n_ctx=2048;opt.n_batch=256;opt.n_ubatch=128;
  opt.n_threads=4;opt.n_threads_batch=4;
#ifndef __ANDROID__
  opt.n_threads=opt.n_threads_batch=1;
#endif
  ctx=llama_init_from_model(model,opt);
  if(!ctx)return -1;
#ifdef __ANDROID__
  string patch=path+".nano";
  const char *adapter=patch.c_str();
#else
  const char *adapter=getenv("ADAPTER");
#endif
  if(adapter){
   auto a=llama_adapter_lora_init(model,adapter);
   if(!a || llama_set_adapter_lora(ctx,a,1.0f)!=0){
    llama_free(ctx);ctx=nullptr;return -4;
   }
  }
 }
 auto v=llama_model_get_vocab(model);
 vector<llama_token> t(input.size()+16);
 int n=llama_tokenize(v,input.data(),input.size(),t.data(),t.size(),false,true);
 if(n<=0||n>1900)return -2;
 t.resize(n);
 int common=0;
 while(common<n-1 && common<(int)cache.size()&&cache[common]==t[common])++common;
 auto mem=llama_get_memory(ctx);
 if(!common||!llama_memory_seq_rm(mem,0,common,-1)){
   llama_memory_clear(mem,true);common=0;
 }
 cache.clear();
 auto start=chrono::steady_clock::now();
 for(int i=common;i<n;i+=256){
   if(!write("",0,0))return 0;
   if(llama_decode(ctx,llama_batch_get_one(t.data()+i,min(n-i,256))))return -3;
 }
 cache=t;
 auto s=llama_sampler_chain_init(llama_sampler_chain_default_params());
 const char *breaks[]={"\n"};
 llama_sampler_chain_add(s,llama_sampler_init_dry(v,2048,1.4f,1.9f,5,512,breaks,1));
 llama_sampler_chain_add(s,llama_sampler_init_penalties(96,1.02f,0.03f,0));
 llama_sampler_chain_add(s,llama_sampler_init_top_k(30));
 llama_sampler_chain_add(s,llama_sampler_init_top_p(.88f,1));
 llama_sampler_chain_add(s,llama_sampler_init_temp(.30f));
 llama_sampler_chain_add(s,llama_sampler_init_dist(seed));
 for(int i=max(0,n-512);i<n;i++)llama_sampler_accept(s,t[i]);
 int count=0;
 for(int i=0;i<72;i++){
   auto id=llama_sampler_sample(s,ctx,-1);
   if(llama_vocab_is_eog(v,id))break;
   char buf[1024];
   int len=llama_token_to_piece(v,id,buf,sizeof(buf),0,false);
   if(len<0)break;
   if(!count)start=chrono::steady_clock::now();
   count++;
   if(!write(buf,len,count))break;
   if(llama_decode(ctx,llama_batch_get_one(&id,1))){cache.clear();count=-3;break;}
   cache.push_back(id);
 }
 llama_sampler_free(s);
 return count<1?count:int(count*1000./max(1.,chrono::duration<double,milli>(chrono::steady_clock::now()-start).count()));
}
#ifdef __ANDROID__
#include <jni.h>
extern "C" JNIEXPORT jint JNICALL Java_chat_piwa_Main_runModel(JNIEnv* e,jobject app,jstring path,jbyteArray data){
 const char *c=e->GetStringUTFChars(path,nullptr);
 string file(c);e->ReleaseStringUTFChars(path,c);
 string prompt(e->GetArrayLength(data),0);
 e->GetByteArrayRegion(data,0,prompt.size(),(jbyte*)prompt.data());
 auto method=e->GetMethodID(e->GetObjectClass(app),"piece","([B)Z");
 return generate(file,prompt,[&](const char *p,int n,int){
   auto bytes=e->NewByteArray(n);
   e->SetByteArrayRegion(bytes,0,n,(const jbyte*)p);
   bool ok=e->CallBooleanMethod(app,method,bytes);
   e->DeleteLocalRef(bytes);return ok;
 },LLAMA_DEFAULT_SEED);
}
#else
#include <iostream>
int main(){
 string line;
 while(getline(cin,line)){
  replace(line.begin(),line.end(),'~','\n');
  int speed=generate(getenv("GGUF")?getenv("GGUF"):"piwa-mini.gguf",line,[](const char*p,int n,int){cout.write(p,n);return true;},42);
  cout<<" ["<<speed<<"]"<<endl;
 }
}
#endif
