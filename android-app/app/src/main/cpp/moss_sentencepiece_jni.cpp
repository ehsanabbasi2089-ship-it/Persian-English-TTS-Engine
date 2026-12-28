#include <jni.h>
#include <sentencepiece_processor.h>
#include <memory>
#include <mutex>
#include <string>
#include <vector>

namespace {
std::mutex g_processor_mutex;
std::unique_ptr<sentencepiece::SentencePieceProcessor> g_processor;
std::string g_loaded_model_path;
}

extern "C" JNIEXPORT jintArray JNICALL
Java_com_ehsanabbasi_persianenglishtts_MossSentencePieceTokenizer_nativeEncode(
    JNIEnv* env, jobject, jstring model_path, jstring input_text) {
    if (model_path == nullptr || input_text == nullptr) {
        jclass cls = env->FindClass("java/lang/IllegalArgumentException");
        if (cls != nullptr) env->ThrowNew(cls, "model_path and input_text must not be null");
        return nullptr;
    }

    const char* model_chars = env->GetStringUTFChars(model_path, nullptr);
    if (model_chars == nullptr) return nullptr;
    const char* text_chars = env->GetStringUTFChars(input_text, nullptr);
    if (text_chars == nullptr) {
        env->ReleaseStringUTFChars(model_path, model_chars);
        return nullptr;
    }

    const std::string model_file(model_chars);
    const std::string text(text_chars);
    env->ReleaseStringUTFChars(model_path, model_chars);
    env->ReleaseStringUTFChars(input_text, text_chars);

    std::vector<int> ids;
    std::string error_message;
    {
        // Keep tokenizer.model resident and serialize shared processor access.
        std::lock_guard<std::mutex> lock(g_processor_mutex);
        if (!g_processor || g_loaded_model_path != model_file) {
            auto candidate = std::make_unique<sentencepiece::SentencePieceProcessor>();
            const auto status = candidate->Load(model_file);
            if (!status.ok()) {
                error_message = status.ToString();
            } else {
                g_processor = std::move(candidate);
                g_loaded_model_path = model_file;
            }
        }
        if (error_message.empty()) {
            const auto status = g_processor->Encode(text, &ids);
            if (!status.ok()) error_message = status.ToString();
        }
    }

    if (!error_message.empty()) {
        jclass cls = env->FindClass("java/lang/IllegalStateException");
        if (cls != nullptr) env->ThrowNew(cls, error_message.c_str());
        return nullptr;
    }

    jintArray result = env->NewIntArray(static_cast<jsize>(ids.size()));
    if (result == nullptr) return nullptr;
    std::vector<jint> values(ids.begin(), ids.end());
    if (!values.empty()) {
        env->SetIntArrayRegion(result, 0, static_cast<jsize>(values.size()), values.data());
    }
    return result;
}
