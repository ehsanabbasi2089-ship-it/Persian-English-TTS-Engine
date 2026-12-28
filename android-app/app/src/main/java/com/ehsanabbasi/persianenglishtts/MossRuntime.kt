package com.ehsanabbasi.persianenglishtts

import android.content.Context
import java.io.File

object MossRuntime {
    @Volatile private var engine: MossOnnxDemoEngine? = null
    @Volatile private var tokenizer: MossSentencePieceTokenizer? = null

    @Synchronized
    private fun ensureReady(context: Context): Pair<MossOnnxDemoEngine, MossSentencePieceTokenizer> {
        if (engine != null && tokenizer != null) return engine!! to tokenizer!!
        val root = File(context.filesDir, "moss_tts_onnx")
        if (!File(root, "MOSS-TTS-Nano-100M-ONNX/browser_poc_manifest.json").isFile) {
            copyAssetTree(context, "moss_tts_onnx", root)
        }
        val model = File(root, "MOSS-TTS-Nano-100M-ONNX/tokenizer.model")
        check(model.isFile && model.length() > 1000L) { "فایل tokenizer مدل MOSS پیدا نشد." }
        val sp = MossSentencePieceTokenizer()
        val onnx = MossOnnxDemoEngine(root, context.cacheDir, cpuThreads = 2)
        tokenizer = sp
        engine = onnx
        return onnx to sp
    }

    fun synthesize(context: Context, text: String, maxFrames: Int): Pair<Int, FloatArray> {
        require(text.isNotBlank()) { "متن خالی است." }
        val root = File(context.filesDir, "moss_tts_onnx/MOSS-TTS-Nano-100M-ONNX/tokenizer.model")
        val (runtime, sp) = ensureReady(context.applicationContext)
        val ids = sp.encode(root.absolutePath, text)
        check(ids.isNotEmpty()) { "توکن‌سازی متن ناموفق بود." }
        return runtime.synthesizePcm(ids, maxFrames = maxFrames)
    }

    @Synchronized fun release() {
        engine?.close()
        engine = null
        tokenizer = null
    }

    private fun copyAssetTree(context: Context, path: String, target: File) {
        val children = context.assets.list(path).orEmpty()
        if (children.isEmpty()) {
            target.parentFile?.mkdirs()
            context.assets.open(path).use { input ->
                target.outputStream().buffered().use { output -> input.copyTo(output) }
            }
        } else {
            target.mkdirs()
            children.forEach { child -> copyAssetTree(context, "$path/$child", File(target, child)) }
        }
    }
}
