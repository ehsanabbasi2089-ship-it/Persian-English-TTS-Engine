#include <jni.h>
#include <sentencepiece_processor.h>
#include <string>
#include <vector>

extern "C" JNIEXPORT jintArray JNICALL
Java_com_ehsanabbasi_persianenglishtts_MossSentencePieceTokenizer_nativeEncode(
    JNIEnv* env, jobject, jstring model_path, jstring input_text) {
    const char* model_chars = env->GetStringUTFChars(model_path, nullptr);
    const char* text_chars = env->GetStringUTFChars(input_text, nullptr);
    if (!model_chars || !text_chars) return nullptr;

    sentencepiece::SentencePieceProcessor processor;
    auto status = processor.Load(model_chars);
    std::vector<int> ids;
    if (status.ok()) status = processor.Encode(std::string(text_chars), &ids);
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
