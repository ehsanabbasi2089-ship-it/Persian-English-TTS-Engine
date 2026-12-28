package com.ehsanabbasi.persianenglishtts.moss
import java.io.File
object MossSentencePiece {
    init { System.loadLibrary("moss_sentencepiece") }
    private external fun nativeCreate(modelPath: String): Long
    private external fun nativeEncode(handle: Long, text: String): IntArray
    private external fun nativeDestroy(handle: Long)
    fun encode(modelFile: File, text: String): IntArray {
        require(modelFile.isFile) { "Missing SentencePiece model: " + modelFile.absolutePath }
        val handle = nativeCreate(modelFile.absolutePath)
        check(handle != 0L) { "Could not initialize the offline SentencePiece tokenizer." }
        return try {
            nativeEncode(handle, text).also { check(it.isNotEmpty()) { "SentencePiece returned no token IDs." } }
        } finally { nativeDestroy(handle) }
    }
}
