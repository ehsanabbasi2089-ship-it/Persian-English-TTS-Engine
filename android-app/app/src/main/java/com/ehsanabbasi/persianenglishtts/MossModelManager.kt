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
    private const val READY_MARKER = ".install_complete"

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
        val marker = File(root, READY_MARKER)
        val required = listOf(
            File(tts, "browser_poc_manifest.json"),
            File(tts, "tts_browser_onnx_meta.json"),
            File(tts, "tokenizer.model"),
            File(tts, "moss_tts_global_shared.data"),
            File(tts, "moss_tts_local_shared.data"),
            File(tts, "moss_tts_prefill.onnx"),
            File(tts, "moss_tts_decode_step.onnx"),
            File(tts, "moss_tts_local_fixed_sampled_frame.onnx"),
            File(codec, "codec_browser_onnx_meta.json"),
            File(codec, "moss_audio_tokenizer_decode_full.onnx"),
            File(codec, "moss_audio_tokenizer_decode_step.onnx"),
            File(codec, "moss_audio_tokenizer_decode_shared.data")
        )
        if (marker.isFile && required.all { it.isFile && it.length() > 0L }) return

        onProgress("در حال نصب مدل صوتیِ همراه برنامه در حافظه داخلی…")
        if (root.exists()) {
            check(root.deleteRecursively()) { "پاک‌سازی نصب ناقص مدل صوتی ناموفق بود." }
        }
        check(root.mkdirs() || root.isDirectory) { "ساخت پوشهٔ مدل صوتی ناموفق بود." }
        copyAssetTree(app, ASSET_ROOT, root)
        val missing = required.filterNot { it.isFile && it.length() > 0L }
        check(missing.isEmpty()) {
            "فایل‌های داخلی مدل ناقص‌اند: " + missing.joinToString { it.name }
        }
        marker.writeText("Avakhan MOSS assets installed", Charsets.UTF_8)
    }

    private fun copyAssetTree(context: Context, assetPath: String, destination: File) {
        val children = context.assets.list(assetPath).orEmpty()
        if (children.isNotEmpty()) {
            check(destination.mkdirs() || destination.isDirectory) {
                "ساخت پوشهٔ مدل ناموفق بود: ${destination.name}"
            }
            for (child in children) {
                copyAssetTree(context, "$assetPath/$child", File(destination, child))
            }
            return
        }

        destination.parentFile?.let { parent ->
            check(parent.mkdirs() || parent.isDirectory) { "ساخت پوشهٔ فایل مدل ناموفق بود." }
        }
        val temporary = File(destination.parentFile, destination.name + ".partial")
        if (temporary.exists()) temporary.delete()
        context.assets.open(assetPath).use { input ->
            FileOutputStream(temporary).use { output ->
                input.copyTo(output, 1024 * 1024)
                output.fd.sync()
            }
        }
        if (destination.exists()) destination.delete()
        check(temporary.renameTo(destination)) {
            "ثبت فایل مدل ناموفق بود: ${destination.name}"
        }
    }
}
