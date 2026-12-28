package com.ehsanabbasi.persianenglishtts

class MossSentencePieceTokenizer {
    fun encode(modelPath: String, text: String): IntArray = nativeEncode(modelPath, text)
    private external fun nativeEncode(modelPath: String, text: String): IntArray

    companion object {
        init { System.loadLibrary("moss_sentencepiece_jni") }
    }
}
