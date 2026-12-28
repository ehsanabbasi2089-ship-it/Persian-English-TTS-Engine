package com.ehsanabbasi.persianenglishtts
import android.content.Context
import java.io.File
object MossModelManager {
    private const val ASSET_ROOT = "moss_models"
    private const val MARKER = ".moss_models_ready_v1"
    fun modelRoot(context: Context) = File(context.filesDir, ASSET_ROOT)
    fun tokenizerFile(context: Context) = File(modelRoot(context), "MOSS-TTS-Nano-100M-ONNX/tokenizer.model")
    fun isInstalled(context: Context): Boolean {
        val root = modelRoot(context)
        return File(root, MARKER).isFile &&
            File(root, "MOSS-TTS-Nano-100M-ONNX/browser_poc_manifest.json").isFile &&
            tokenizerFile(context).isFile &&
            File(root, "MOSS-Audio-Tokenizer-Nano-ONNX/codec_browser_onnx_meta.json").isFile
    }
    @Synchronized fun ensureInstalled(context: Context, progress: (String) -> Unit = {}) {
        if (isInstalled(context)) { progress("مدل آفلاین MOSS از قبل آماده است."); return }
        val staging = File(context.filesDir, ".moss_models_staging")
        staging.deleteRecursively()
        check(staging.mkdirs()) { "ساخت پوشه آماده‌سازی مدل ناموفق بود." }
        try {
            progress("در حال آماده‌سازی موتور گفتار داخلی…")
            copyTree(context, ASSET_ROOT, staging)
            val tts = File(staging, "MOSS-TTS-Nano-100M-ONNX")
            val codec = File(staging, "MOSS-Audio-Tokenizer-Nano-ONNX")
            check(File(tts, "browser_poc_manifest.json").isFile) { "فایل manifest مدل MOSS وجود ندارد." }
            check(File(tts, "tokenizer.model").isFile) { "فایل SentencePiece مدل MOSS وجود ندارد." }
            check(File(codec, "codec_browser_onnx_meta.json").isFile) { "اطلاعات رمزگشای صوتی MOSS وجود ندارد." }
            check(File(tts, "moss_tts_prefill.onnx").isFile) { "مدل ONNX اصلی MOSS ناقص است." }
            check(File(tts, "moss_tts_decode_step.onnx").isFile) { "مدل decode مدل MOSS ناقص است." }
            check(File(tts, "moss_tts_local_fixed_sampled_frame.onnx").isFile) { "مدل frame مدل MOSS ناقص است." }
            check(File(codec, "moss_audio_tokenizer_decode_full.onnx").isFile) { "مدل رمزگشای صوتی MOSS ناقص است." }
            File(staging, MARKER).writeText("MOSS offline models ready\n")
            val target = modelRoot(context)
            val backup = File(context.filesDir, ".moss_models_backup")
            backup.deleteRecursively()
            if (target.exists()) check(target.renameTo(backup)) { "نگهداری مدل قبلی ناموفق بود." }
            if (!staging.renameTo(target)) {
                if (backup.exists()) backup.renameTo(target)
                error("انتقال مدل‌های آفلاین ناموفق بود.")
            }
            backup.deleteRecursively()
            progress("موتور MOSS و مدل‌های داخلی آماده شدند.")
        } finally { staging.deleteRecursively() }
    }
    private fun copyTree(context: Context, asset: String, target: File) {
        val children = context.assets.list(asset).orEmpty()
        if (children.isEmpty()) {
            target.parentFile?.mkdirs()
            context.assets.open(asset).use { input ->
                target.outputStream().buffered().use { output -> input.copyTo(output) }
            }
        } else {
            target.mkdirs()
            children.forEach { child -> copyTree(context, "$asset/$child", File(target, child)) }
        }
    }
}
