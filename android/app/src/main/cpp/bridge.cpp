#include <jni.h>
#include <llama.h>
#include <vector>
#include <string>
#include <memory>
#include <mutex>
#include <algorithm>
#include <chrono>
#include <sys/stat.h>
#include <android/log.h>
static std::unique_ptr<llama_model,decltype(&llama_model_free)> cached(nullptr,llama_model_free);
static std::string cached_path;
static ino_t cached_inode=0;
static off_t cached_size=0;
static time_t cached_mtime=0;
using Clock=std::chrono::steady_clock;
static long ms(Clock::time_point t){return std::chrono::duration_cast<std::chrono::milliseconds>(Clock::now()-t).count();}
static std::mutex lock;
extern "C" JNIEXPORT void JNICALL Java_com_documind_ai_NativeEngine_release(JNIEnv*,jobject){std::lock_guard<std::mutex> guard(lock);cached.reset();cached_path.clear();}
extern "C" JNIEXPORT jstring JNICALL Java_com_documind_ai_NativeEngine_run(JNIEnv* e,jobject,jstring path,jbyteArray prompt,jobject sink) {
 std::lock_guard<std::mutex> guard(lock);
 static bool initialized=[](){llama_backend_init();return true;}();
 const char* p=e->GetStringUTFChars(path,nullptr); if(!p)return nullptr;
 std::string filename(p);e->ReleaseStringUTFChars(path,p);
 struct stat st{};if(stat(filename.c_str(),&st)!=0)return e->NewStringUTF("Model file missing");
 auto t=Clock::now();bool warm=cached && cached_path==filename && cached_inode==st.st_ino && cached_size==st.st_size && cached_mtime==st.st_mtime;
 if(!warm){cached.reset();auto mp=llama_model_default_params();mp.n_gpu_layers=0;mp.use_mmap=true;cached.reset(llama_model_load_from_file(filename.c_str(),mp));if(!cached)return e->NewStringUTF("Model load failed");cached_path=filename;cached_inode=st.st_ino;cached_size=st.st_size;cached_mtime=st.st_mtime;}
 auto raw=cached.get();
 __android_log_print(ANDROID_LOG_INFO,"DocuMindAI","model_ms=%ld warm=%d",ms(t),warm);
 t=Clock::now();
 auto cp=llama_context_default_params();cp.n_ctx=1536;cp.n_batch=256;cp.n_threads=4;cp.n_threads_batch=4;
 std::unique_ptr<llama_context,decltype(&llama_free)> ctx(llama_init_from_model(raw,cp),llama_free);
 if(!ctx)return e->NewStringUTF("Context allocation failed");
 auto vocab=llama_model_get_vocab(raw);
 std::string text(e->GetArrayLength(prompt),'\0');e->GetByteArrayRegion(prompt,0,text.size(),reinterpret_cast<jbyte*>(text.data()));
 int n=llama_tokenize(vocab,text.data(),text.size(),nullptr,0,true,true);if(n>=0)return e->NewStringUTF("Tokenization failed");
 std::vector<llama_token> tokens(-n);n=llama_tokenize(vocab,text.data(),text.size(),tokens.data(),tokens.size(),true,true);
 if(n<=0||n>1400)return e->NewStringUTF("Prompt exceeds context limit");
 jclass cls=e->GetObjectClass(sink);jmethodID emit=e->GetMethodID(cls,"emit","([B)Z");if(!emit)return nullptr;
 auto send=[&](const char* data,int len){auto arr=e->NewByteArray(len);if(len)e->SetByteArrayRegion(arr,0,len,reinterpret_cast<const jbyte*>(data));bool keep=e->CallBooleanMethod(sink,emit,arr);e->DeleteLocalRef(arr);return keep&&!e->ExceptionCheck();};
 __android_log_print(ANDROID_LOG_INFO,"DocuMindAI","setup_ms=%ld prompt_tokens=%d",ms(t),n);t=Clock::now();
 for(int i=0;i<n;i+=256){if(!send(nullptr,0))return e->NewStringUTF("Cancelled");if(llama_decode(ctx.get(),llama_batch_get_one(tokens.data()+i,std::min(256,n-i))))return e->NewStringUTF("Prompt decode failed");}
 __android_log_print(ANDROID_LOG_INFO,"DocuMindAI","prompt_ms=%ld",ms(t));t=Clock::now();
 std::unique_ptr<llama_sampler,decltype(&llama_sampler_free)> sampler(llama_sampler_init_greedy(),llama_sampler_free);
 int generated=0;
 for(int i=0;i<96;i++){auto token=llama_sampler_sample(sampler.get(),ctx.get(),-1);if(llama_vocab_is_eog(vocab,token))break;char buf[256];int len=llama_token_to_piece(vocab,token,buf,sizeof(buf),0,false);if(len<0)return e->NewStringUTF("Token output too large");generated++;if(!send(buf,len))return e->NewStringUTF("Cancelled");if(llama_decode(ctx.get(),llama_batch_get_one(&token,1)))return e->NewStringUTF("Generation decode failed");}
 __android_log_print(ANDROID_LOG_INFO,"DocuMindAI","generation_ms=%ld tokens=%d",ms(t),generated);
 return e->NewStringUTF(generated == 96 ? "Output limit reached — answer may be incomplete" : "");
}
