package com.ehsanabbasi.persianenglishtts

import android.content.Context
import org.json.JSONObject
import java.io.File

object PiperModelManager {
    private const val MODEL_NAME = "fa_en-rezahedayatfar-ibrahimwalk-medium.onnx"
    private const val ASSET_DIRECTORY = "models/reza-ibrahim"

    fun isInstalled(context: Context, language: String): Boolean =
        language in setOf("fa", "en") && modelFile(context, language) != null

    fun modelFile(context: Context, language: String): File? {
        if (language !in setOf("fa", "en")) return null
        val directory = File(context.filesDir, "models/reza-ibrahim")
        return if (isValidModelDirectory(directory)) File(directory, MODEL_NAME) else null
    }

    private fun isValidModelDirectory(directory: File): Boolean {
        val model = File(directory, MODEL_NAME)
        val metadata = File(directory, "$MODEL_NAME.json")
        val tokens = File(directory, "tokens.txt")
        if (!model.isFile || model.length() <= 50_000_000L ||
            !metadata.isFile || metadata.length() <= 100L ||
            !tokens.isFile || tokens.length() <= 100L
        ) return false

        return try {
            val json = JSONObject(metadata.readText(Charsets.UTF_8))
            val audio = json.optJSONObject("audio")
            val phonemes = json.optJSONObject("phoneme_id_map")
            val espeak = json.optJSONObject("espeak")
            json.optInt("num_symbols", 0) > 100 &&
                (phonemes?.length() ?: 0) > 100 &&
                audio?.optInt("sample_rate", 0) == 22050 &&
                !espeak?.optString("voice").isNullOrBlank()
        } catch (_: Exception) {
            false
        }
    }

    /** Copies the sherpa-ready Piper model and its token map from the APK. */
    @Synchronized
    fun install(context: Context, language: String, progress: (String) -> Unit) {
        require(language == "fa" || language == "en") { "Unsupported language: $language" }
        if (isInstalled(context, language)) {
            progress("صدای واحد فارسی و انگلیسی از قبل آماده است.")
            return
        }

        val modelsRoot = File(context.filesDir, "models").apply { mkdirs() }
        val target = File(modelsRoot, "reza-ibrahim")
        val staging = File(modelsRoot, ".reza-ibrahim-staging")
        val backup = File(modelsRoot, ".reza-ibrahim-backup")
        staging.deleteRecursively()
        backup.deleteRecursively()
        check(staging.mkdirs()) { "ساخت پوشه موقت مدل ناموفق بود." }

        try {
            val model = File(staging, MODEL_NAME)
            val metadata = File(staging, "$MODEL_NAME.json")
            val tokens = File(staging, "tokens.txt")
            progress("در حال آماده‌سازی فایل صوتی داخلی برنامه…")
            context.assets.open("$ASSET_DIRECTORY/$MODEL_NAME").use { input ->
                model.outputStream().buffered().use { output -> input.copyTo(output) }
            }
            progress("در حال بررسی سلامت مدل صوتی…")
            check(model.isFile && model.length() > 50_000_000L) {
                "فایل صوتی داخل برنامه ناقص است."
            }

            context.assets.open("$ASSET_DIRECTORY/$MODEL_NAME.json").use { input ->
                metadata.outputStream().buffered().use { output -> input.copyTo(output) }
            }
            context.assets.open("$ASSET_DIRECTORY/tokens.txt").use { input ->
                tokens.outputStream().buffered().use { output -> input.copyTo(output) }
            }
            val json = JSONObject(metadata.readText(Charsets.UTF_8))
            check(json.has("phoneme_id_map") && json.has("num_symbols")) {
                "فایل اطلاعات تلفظ مدل معتبر نیست."
            }
            check(tokens.isFile && tokens.length() > 100L) {
                "فایل نگاشت واج‌های مدل وجود ندارد یا ناقص است."
            }

            if (target.exists()) {
                check(target.renameTo(backup)) { "نگهداری نسخه قبلی مدل ناموفق بود." }
            }
            if (!staging.renameTo(target)) {
                if (backup.exists()) backup.renameTo(target)
                error("آماده‌سازی مدل انجام نشد.")
            }
            backup.deleteRecursively()
            progress("صدای داخلی فارسی و انگلیسی آماده استفاده است.")
        } finally {
            staging.deleteRecursively()
            if (!target.exists() && backup.exists()) backup.renameTo(target)
            if (target.exists()) backup.deleteRecursively()
        }
    }

    fun ensureInstalled(context: Context) {
        if (!isInstalled(context, "fa")) install(context, "fa") { }
    }

}
