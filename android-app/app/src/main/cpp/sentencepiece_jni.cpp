#include <jni.h>
#include <sentencepiece_processor.h>
#include <string>
#include <vector>
static void throwState(JNIEnv* env, const std::string& msg) {
    jclass cls = env->FindClass("java/lang/IllegalStateException");
    if (cls) env->ThrowNew(cls, msg.c_str());
}
extern "C" JNIEXPORT jlong JNICALL
Java_com_ehsanabbasi_persianenglishtts_moss_MossSentencePiece_nativeCreate(
    JNIEnv* env, jobject, jstring modelPath) {
    if (!modelPath) { throwState(env, "SentencePiece model path is null"); return 0; }
    const char* path = env->GetStringUTFChars(modelPath, nullptr);
    if (!path) return 0;
    auto* processor = new sentencepiece::SentencePieceProcessor();
    auto status = processor->Load(path);
    env->ReleaseStringUTFChars(modelPath, path);
    if (!status.ok()) { delete processor; throwState(env, status.ToString()); return 0; }
    return reinterpret_cast<jlong>(processor);
}
extern "C" JNIEXPORT jintArray JNICALL
Java_com_ehsanabbasi_persianenglishtts_moss_MossSentencePiece_nativeEncode(
    JNIEnv* env, jobject, jlong handle, jstring text) {
    auto* processor = reinterpret_cast<sentencepiece::SentencePieceProcessor*>(handle);
    if (!processor || !text) { throwState(env, "SentencePiece processor or text is null"); return nullptr; }
    const char* chars = env->GetStringUTFChars(text, nullptr);
    if (!chars) return nullptr;
    std::vector<int> ids;
    auto status = processor->Encode(std::string(chars), &ids);
    env->ReleaseStringUTFChars(text, chars);
    if (!status.ok()) { throwState(env, status.ToString()); return nullptr; }
    jintArray result = env->NewIntArray(static_cast<jsize>(ids.size()));
    if (!result) return nullptr;
    env->SetIntArrayRegion(result, 0, static_cast<jsize>(ids.size()), reinterpret_cast<const jint*>(ids.data()));
    return result;
}
extern "C" JNIEXPORT void JNICALL
Java_com_ehsanabbasi_persianenglishtts_moss_MossSentencePiece_nativeDestroy(
    JNIEnv*, jobject, jlong handle) {
    delete reinterpret_cast<sentencepiece::SentencePieceProcessor*>(handle);
}
