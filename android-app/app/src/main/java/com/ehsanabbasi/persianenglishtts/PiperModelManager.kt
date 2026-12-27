package com.ehsanabbasi.persianenglishtts

import android.content.Context
import org.json.JSONObject
import java.io.File
import java.security.MessageDigest

object PiperModelManager {
    private const val MODEL_NAME = "fa_en-rezahedayatfar-ibrahimwalk-medium.onnx"
    private const val MODEL_SHA256 =
        "99f0c31464a2120831ca87d079e10a9a2b3e426cc1ee662d80ff9042df15cd3c"
    private const val ASSET_DIRECTORY = "models/reza-ibrahim"

    fun isInstalled(context: Context, language: String): Boolean =
        language in setOf("fa", "en") &&
            modelFile(context, language)?.let { it.isFile && it.length() > 50_000_000L } == true

    fun modelFile(context: Context, language: String): File? {
        if (language !in setOf("fa", "en")) return null
        val directory = File(context.filesDir, "models/reza-ibrahim")
        val file = File(directory, MODEL_NAME)
        val tokens = File(directory, "tokens.txt")
        return file.takeIf {
            it.isFile && it.length() > 50_000_000L &&
                tokens.isFile && tokens.length() > 100L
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
            check(sha256(model) == MODEL_SHA256) {
                "اعتبارسنجی مدل صوتی ناموفق بود."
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

    private fun sha256(file: File): String {
        val digest = MessageDigest.getInstance("SHA-256")
        file.inputStream().buffered().use { input ->
            val buffer = ByteArray(128 * 1024)
            while (true) {
                val count = input.read(buffer)
                if (count < 0) break
                digest.update(buffer, 0, count)
            }
        }
        return digest.digest().joinToString("") { "%02x".format(it) }
    }
}
