package com.ehsanabbasi.persianenglishtts

import android.content.Context
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.security.MessageDigest

object PiperModelManager {
    private const val MODEL_REVISION = "8fe4400ed5491c9af2717f5814a6b1867b3b2a45"
    private const val MODEL_BASE =
        "https://huggingface.co/rhasspy/piper-voices/resolve/$MODEL_REVISION/fa/fa_IR/reza-and-ibrahim/"
    private const val MODEL_NAME =
        "fa_en-rezahedayatfar-ibrahimwalk-medium.onnx"
    private const val MODEL_SHA256 =
        "99f0c31464a2120831ca87d079e10a9a2b3e426cc1ee662d80ff9042df15cd3c"

    fun isInstalled(context: Context, language: String): Boolean =
        language in setOf("fa", "en") &&
            modelFile(context, language)?.let { it.isFile && it.length() > 50_000_000L } == true

    fun modelFile(context: Context, language: String): File? {
        if (language !in setOf("fa", "en")) return null
        val file = File(File(context.filesDir, "models/reza-ibrahim"), MODEL_NAME)
        val metadata = File(file.parentFile, "$MODEL_NAME.json")
        return file.takeIf {
            it.isFile && it.length() > 50_000_000L &&
                metadata.isFile && metadata.length() > 1_000L
        }
    }

    @Synchronized
    fun install(context: Context, language: String, progress: (String) -> Unit) {
        require(language == "fa" || language == "en") { "Unsupported language: $language" }
        if (isInstalled(context, language)) {
            progress("صدای واحد فارسی و انگلیسی از قبل نصب شده است.")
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
            progress("در حال دریافت مدل دوزبانه (حدود ۶۴ مگابایت)…")
            download("$MODEL_BASE$MODEL_NAME", model, 50_000_000L)
            progress("در حال بررسی سلامت فایل مدل…")
            check(sha256(model) == MODEL_SHA256) {
                "اعتبارسنجی مدل ناموفق بود؛ فایل دریافتی با نسخه تأییدشده مطابقت ندارد."
            }

            progress("در حال دریافت اطلاعات تلفظ مدل…")
            download("$MODEL_BASE$MODEL_NAME.json", metadata, 1_000L)
            val json = metadata.readText(Charsets.UTF_8)
            check(json.contains("\"phoneme_id_map\"") && json.contains("\"num_symbols\"")) {
                "فایل اطلاعات مدل معتبر نیست."
            }

            if (target.exists()) {
                check(target.renameTo(backup)) { "نگهداری نسخه قبلی مدل ناموفق بود." }
            }
            if (!staging.renameTo(target)) {
                if (backup.exists()) backup.renameTo(target)
                error("نصب مدل انجام نشد.")
            }
            backup.deleteRecursively()
            progress("مدل واحد فارسی و انگلیسی با موفقیت نصب شد.")
        } finally {
            staging.deleteRecursively()
            if (!target.exists() && backup.exists()) backup.renameTo(target)
            if (target.exists()) backup.deleteRecursively()
        }
    }

    private fun download(url: String, destination: File, minimumBytes: Long) {
        val connection = (URL(url).openConnection() as HttpURLConnection).apply {
            connectTimeout = 30_000
            readTimeout = 180_000
            instanceFollowRedirects = true
            requestMethod = "GET"
            setRequestProperty("User-Agent", "Avakhan-Android-TTS")
        }
        try {
            connection.connect()
            val code = connection.responseCode
            check(code in 200..299) { "دریافت فایل ناموفق بود (HTTP $code)." }
            val expectedLength = connection.contentLengthLong
            connection.inputStream.use { input ->
                destination.outputStream().buffered().use { output ->
                    val buffer = ByteArray(64 * 1024)
                    while (true) {
                        val count = input.read(buffer)
                        if (count < 0) break
                        output.write(buffer, 0, count)
                    }
                }
            }
            check(destination.isFile && destination.length() >= minimumBytes) {
                "فایل دریافتی ناقص یا خالی است."
            }
            if (expectedLength > 0L) {
                check(destination.length() == expectedLength) { "دریافت فایل کامل نشد." }
            }
        } finally {
            connection.disconnect()
        }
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
