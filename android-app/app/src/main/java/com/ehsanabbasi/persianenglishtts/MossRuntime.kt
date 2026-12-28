package com.ehsanabbasi.persianenglishtts

import android.content.Context
import java.io.File

/**
 * Single-process MOSS runtime shared by the demo screen and Android TTS service.
 * Model assets are verified before ONNX sessions are created; synthesis is
 * serialized because this app exposes one CPU inference pipeline.
 */
object MossRuntime {
    @Volatile private var engine: MossOnnxDemoEngine? = null
    @Volatile private var tokenizer: MossSentencePieceTokenizer? = null

    @Synchronized
    private fun ensureReady(context: Context): Pair<MossOnnxDemoEngine, MossSentencePieceTokenizer> {
        if (engine != null && tokenizer != null) return engine!! to tokenizer!!

        val app = context.applicationContext
        MossModelManager.ensureInstalled(app)

        val root = MossModelManager.modelRoot(app)
        val tokenizerFile = File(root, "MOSS-TTS-Nano-100M-ONNX/tokenizer.model")
        check(tokenizerFile.isFile && tokenizerFile.length() > 1000L) {
            "فایل tokenizer مدل MOSS ناقص یا پیدا نشد."
        }

        val sentencePiece = MossSentencePieceTokenizer()
        // Four intra-op threads are a better starting point for modern
        // multi-core phones than the previous two-thread configuration.
        val onnxEngine = MossOnnxDemoEngine(root, app.cacheDir, cpuThreads = 4)
        tokenizer = sentencePiece
        engine = onnxEngine
        return onnxEngine to sentencePiece
    }

    /** Preload assets and create ONNX sessions before the first speech request. */
    @Synchronized
    fun prepare(context: Context) {
        ensureReady(context.applicationContext)
    }

    @Synchronized
    fun synthesize(context: Context, text: String, maxFrames: Int): Pair<Int, FloatArray> {
        require(text.isNotBlank()) { "متن خالی است." }
        val (runtime, sentencePiece) = ensureReady(context.applicationContext)
        val tokenizerFile = File(
            MossModelManager.modelRoot(context),
            "MOSS-TTS-Nano-100M-ONNX/tokenizer.model"
        )
        val tokenIds = sentencePiece.encode(tokenizerFile.absolutePath, text)
        check(tokenIds.isNotEmpty()) { "توکن‌سازی متن ناموفق بود." }

        val (sampleRate, pcm) = runtime.synthesizePcm(
            tokenIds,
            maxFrames = maxFrames.coerceIn(1, 160)
        )
        check(sampleRate > 0 && pcm.isNotEmpty()) { "مدل MOSS خروجی صوتی معتبر تولید نکرد." }
        return sampleRate to pcm
    }

    @Synchronized
    fun synthesizeStreaming(
        context: Context,
        text: String,
        maxFrames: Int,
        onPcmChunk: (Int, FloatArray) -> Unit,
    ) {
        require(text.isNotBlank()) { "متن خالی است." }
        val (runtime, sentencePiece) = ensureReady(context.applicationContext)
        val tokenizerFile = File(
            MossModelManager.modelRoot(context),
            "MOSS-TTS-Nano-100M-ONNX/tokenizer.model"
        )
        val tokenIds = sentencePiece.encode(tokenizerFile.absolutePath, text)
        check(tokenIds.isNotEmpty()) { "توکن‌سازی متن ناموفق بود." }
        val sampleRate = runtime.synthesizePcmStreaming(
            tokenIds,
            maxFrames = maxFrames.coerceIn(1, 160),
        ) { pcm -> onPcmChunk(codecSampleRate(context), pcm) }
        check(sampleRate > 0) { "نرخ نمونه‌برداری MOSS نامعتبر است." }
    }

    private fun codecSampleRate(context: Context): Int = 48000

    @Synchronized
    fun release() {
        engine?.close()
        engine = null
        tokenizer = null
    }
}