package com.ehsanabbasi.persianenglishtts

import android.content.Context
import org.apache.commons.compress.archivers.tar.TarArchiveInputStream
import org.apache.commons.compress.compressors.bzip2.BZip2CompressorInputStream
import java.io.BufferedInputStream
import java.io.File
import java.net.HttpURLConnection
import java.net.URL

object PiperModelManager {
    private const val RELEASE =
        "https://github.com/k2-fsa/sherpa-onnx/releases/download/tts-models/"
    private val models = mapOf(
        "fa" to "vits-piper-fa_IR-reza_ibrahim-medium.tar.bz2",
        "en" to "vits-piper-en_US-reza_ibrahim-medium.tar.bz2"
    )

    fun isInstalled(context: Context, language: String): Boolean =
        modelFile(context, language)?.let { it.isFile && it.length() > 0L } == true

    fun modelFile(context: Context, language: String): File? {
        if (language !in models) return null
        val root = File(context.filesDir, "models/$language")
        if (!root.isDirectory) return null
        return root.walkTopDown().firstOrNull {
            it.isFile && it.extension.equals("onnx", ignoreCase = true) && it.length() > 0L
        }
    }

    /**
     * Downloads and extracts into a staging directory. The previous working
     * model is kept until the new archive has been fully downloaded and checked.
     */
    @Synchronized
    fun install(context: Context, language: String, progress: (String) -> Unit) {
        val archiveName = models[language] ?: error("Unsupported language: $language")
        val modelsRoot = File(context.filesDir, "models").apply { mkdirs() }
        val target = File(modelsRoot, language)
        val staging = File(modelsRoot, ".$language-staging")
        val backup = File(modelsRoot, ".$language-backup")
        val archive = File(context.cacheDir, "$archiveName.part")

        staging.deleteRecursively()
        backup.deleteRecursively()
        archive.delete()
        staging.mkdirs()

        try {
            progress("در حال دریافت فایل مدل…")
            val connection = (URL(RELEASE + archiveName).openConnection() as HttpURLConnection).apply {
                connectTimeout = 30000
                readTimeout = 120000
                instanceFollowRedirects = true
                requestMethod = "GET"
                setRequestProperty("User-Agent", "Persian-English-TTS-Engine")
            }
            try {
                connection.connect()
                val code = connection.responseCode
                check(code in 200..299) { "دریافت مدل ناموفق بود (HTTP $code)." }
                val expectedLength = connection.contentLengthLong
                connection.inputStream.use { input ->
                    archive.outputStream().buffered().use { output ->
                        val buffer = ByteArray(64 * 1024)
                        while (true) {
                            val count = input.read(buffer)
                            if (count < 0) break
                            output.write(buffer, 0, count)
                        }
                    }
                }
                check(archive.isFile && archive.length() > 0L) {
                    "فایل مدل خالی دریافت شد."
                }
                if (expectedLength > 0L) {
                    check(archive.length() == expectedLength) {
                        "دریافت مدل کامل نشد؛ دوباره تلاش کن."
                    }
                }
            } finally {
                connection.disconnect()
            }

            progress("در حال استخراج و بررسی مدل…")
            val stagingCanonical = staging.canonicalFile
            TarArchiveInputStream(
                BZip2CompressorInputStream(BufferedInputStream(archive.inputStream()))
            ).use { tar ->
                var entry = tar.nextTarEntry
                while (entry != null) {
                    check(!entry.isSymbolicLink && !entry.isLink) {
                        "آرشیو مدل شامل پیوند غیرمجاز است."
                    }
                    val out = File(stagingCanonical, entry.name).canonicalFile
                    check(out.path.startsWith(stagingCanonical.path + File.separator)) {
                        "مسیر نامعتبر در آرشیو مدل."
                    }
                    when {
                        entry.isDirectory -> out.mkdirs()
                        entry.isFile -> {
                            out.parentFile?.mkdirs()
                            out.outputStream().buffered().use { output ->
                                val buffer = ByteArray(64 * 1024)
                                var remaining = entry.size
                                while (remaining > 0L) {
                                    val count = tar.read(
                                        buffer, 0,
                                        minOf(buffer.size.toLong(), remaining).toInt()
                                    )
                                    check(count > 0) { "استخراج مدل ناقص است." }
                                    output.write(buffer, 0, count)
                                    remaining -= count
                                }
                            }
                        }
                        else -> error("نوع فایل ناشناخته در آرشیو مدل.")
                    }
                    entry = tar.nextTarEntry
                }
            }

            val extractedModel = staging.walkTopDown().firstOrNull {
                it.isFile && it.extension.equals("onnx", ignoreCase = true) && it.length() > 0L
            }
            check(extractedModel != null) {
                "فایل مدل ONNX در آرشیو پیدا نشد."
            }

            // Swap directories only after successful validation. Restore the
            // previous directory if the final rename fails.
            if (target.exists()) {
                check(target.renameTo(backup)) {
                    "امکان نگهداری نسخه قبلی مدل وجود ندارد."
                }
            }
            if (!staging.renameTo(target)) {
                if (backup.exists()) backup.renameTo(target)
                error("نصب مدل انجام نشد.")
            }
            backup.deleteRecursively()
            progress("مدل با موفقیت آماده شد.")
        } finally {
            archive.delete()
            staging.deleteRecursively()
            // If installation failed after moving the old model, restore it.
            if (!target.exists() && backup.exists()) backup.renameTo(target)
            if (target.exists()) backup.deleteRecursively()
        }
    }
}
