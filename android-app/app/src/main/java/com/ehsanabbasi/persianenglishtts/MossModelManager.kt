package com.ehsanabbasi.persianenglishtts

import android.content.Context
import java.io.File
import java.io.FileOutputStream

/**
 * Installs the bundled MOSS ONNX models into app-private storage.
 * No network access or first-run model download is required.
 */
object MossModelManager {
    private const val ASSET_ROOT = "moss_tts_onnx"
    private const val ROOT = "moss_tts_onnx"

    fun modelRoot(context: Context): File =
        File(context.applicationContext.filesDir, ROOT)

    fun ttsDir(context: Context): File =
        File(modelRoot(context), "MOSS-TTS-Nano-100M-ONNX")

    @Synchronized
    fun ensureInstalled(context: Context, onProgress: (String) -> Unit = {}) {
        val app = context.applicationContext
        val root = modelRoot(app)
        val tts = ttsDir(app)
        val codec = File(root, "MOSS-Audio-Tokenizer-Nano-ONNX")
        val required = listOf(
            File(tts, "browser_poc_manifest.json"),
            File(tts, "tokenizer.model"),
            File(tts, "moss_tts_global_shared.data"),
            File(tts, "moss_tts_local_shared.data"),
            File(tts, "moss_tts_prefill.onnx"),
            File(tts, "moss_tts_decode_step.onnx"),
            File(tts, "moss_tts_local_fixed_sampled_frame.onnx"),
            File(codec, "codec_browser_onnx_meta.json"),
            File(codec, "moss_audio_tokenizer_decode_full.onnx"),
            File(codec, "moss_audio_tokenizer_decode_shared.data")
        )
        if (required.all { it.isFile && it.length() > 0L }) return

        onProgress("در حال نصب مدل صوتیِ همراه برنامه در حافظه داخلی…")
        root.mkdirs()
        copyAssetTree(app, ASSET_ROOT, root)
        val missing = required.filterNot { it.isFile && it.length() > 0L }
        check(missing.isEmpty()) {
            "فایل‌های داخلی مدل ناقص‌اند: " + missing.joinToString { it.name }
        }
    }

    private fun copyAssetTree(context: Context, assetPath: String, destination: File) {
        val children = context.assets.list(assetPath).orEmpty()
        if (children.isNotEmpty()) {
            destination.mkdirs()
            for (child in children) {
                copyAssetTree(context, "$assetPath/$child", File(destination, child))
            }
            return
        }
        destination.parentFile?.mkdirs()
        context.assets.open(assetPath).use { input ->
            FileOutputStream(destination).use { output ->
                input.copyTo(output, 1024 * 1024)
                output.fd.sync()
            }
        }
    }
}
