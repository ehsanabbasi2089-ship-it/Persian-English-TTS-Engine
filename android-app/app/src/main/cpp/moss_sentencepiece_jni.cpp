#include <jni.h>
#include <sentencepiece_processor.h>
#include <mutex>
#include <string>
#include <vector>

// Keep the SentencePiece model loaded across utterances. Re-loading a model
// file for every TalkBack phrase added avoidable startup latency.
namespace {
std::mutex g_processor_mutex;
sentencepiece::SentencePieceProcessor g_processor;
std::string g_loaded_model_path;
bool g_processor_ready = false;
}

extern "C" JNIEXPORT jintArray JNICALL
Java_com_ehsanabbasi_persianenglishtts_MossSentencePieceTokenizer_nativeEncode(
    JNIEnv* env, jobject, jstring model_path, jstring input_text) {
    if (model_path == nullptr || input_text == nullptr) {
        jclass cls = env->FindClass("java/lang/IllegalArgumentException");
        env->ThrowNew(cls, "Model path and input text must not be null");
        return nullptr;
    }

    const char* model_chars = env->GetStringUTFChars(model_path, nullptr);
    if (model_chars == nullptr) return nullptr;
    const char* text_chars = env->GetStringUTFChars(input_text, nullptr);
    if (text_chars == nullptr) {
        env->ReleaseStringUTFChars(model_path, model_chars);
        return nullptr;
    }

    std::vector<int> ids;
    sentencepiece::Status status;
    {
        std::lock_guard<std::mutex> lock(g_processor_mutex);
        const std::string requested_path(model_chars);
        if (!g_processor_ready || g_loaded_model_path != requested_path) {
            status = g_processor.Load(requested_path);
            g_processor_ready = status.ok();
            if (g_processor_ready) g_loaded_model_path = requested_path;
        }
        if (g_processor_ready) {
            status = g_processor.Encode(std::string(text_chars), &ids);
        } else if (status.ok()) {
            status = sentencepiece::Status::Internal("SentencePiece model failed to load");
        }
    }

    env->ReleaseStringUTFChars(model_path, model_chars);
    env->ReleaseStringUTFChars(input_text, text_chars);

    if (!status.ok()) {
        jclass cls = env->FindClass("java/lang/IllegalStateException");
        env->ThrowNew(cls, status.ToString().c_str());
        return nullptr;
    }

    jintArray result = env->NewIntArray(static_cast<jsize>(ids.size()));
    if (!result) return nullptr;
    std::vector<jint> values(ids.begin(), ids.end());
    env->SetIntArrayRegion(result, 0, static_cast<jsize>(values.size()), values.data());
    return result;
}