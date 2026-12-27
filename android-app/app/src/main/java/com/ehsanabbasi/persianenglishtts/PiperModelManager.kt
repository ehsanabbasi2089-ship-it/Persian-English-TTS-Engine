package com.ehsanabbasi.persianenglishtts

import android.content.Context
import org.apache.commons.compress.compressors.bzip2.BZip2CompressorInputStream
import org.apache.commons.compress.archivers.tar.TarArchiveInputStream
import java.io.BufferedInputStream
import java.io.File
import java.net.HttpURLConnection
import java.net.URL

object PiperModelManager {
    private const val RELEASE = "https://github.com/k2-fsa/sherpa-onnx/releases/download/tts-models/"
    private val models = mapOf(
        "fa" to "vits-piper-fa_IR-reza_ibrahim-medium.tar.bz2",
        "en" to "vits-piper-en_US-reza_ibrahim-medium.tar.bz2"
    )

    fun isInstalled(context: Context, language: String): Boolean =
        modelFile(context, language)?.exists() == true

    fun modelFile(context: Context, language: String): File? {
        val root = File(context.filesDir, "models/$language")
        return root.walkTopDown().firstOrNull {
            it.isFile && it.extension.equals("onnx", ignoreCase = true)
        }
    }

    fun install(context: Context, language: String, progress: (String) -> Unit) {
        val archiveName = models[language] ?: error("Unsupported language: $language")
        val target = File(context.filesDir, "models/$language")
        target.deleteRecursively()
        target.mkdirs()
        val archive = File(context.cacheDir, archiveName)
        val connection = (URL(RELEASE + archiveName).openConnection() as HttpURLConnection).apply {
            connectTimeout = 20000
            readTimeout = 60000
            instanceFollowRedirects = true
        }
        try {
            connection.connect()
            check(connection.responseCode in 200..299) {
                "Model download failed: HTTP ${connection.responseCode}"
            }
            connection.inputStream.use { input ->
                archive.outputStream().use { output ->
                    val buffer = ByteArray(64 * 1024)
                    while (true) {
                        val count = input.read(buffer)
                        if (count < 0) break
                        output.write(buffer, 0, count)
                    }
                }
            }
        } finally {
            connection.disconnect()
        }

        progress("در حال آماده‌سازی مدل…")
        try {
            TarArchiveInputStream(
                BZip2CompressorInputStream(BufferedInputStream(archive.inputStream()))
            ).use { tar ->
                var entry = tar.nextTarEntry
                while (entry != null) {
                    val out = File(target, entry.name).canonicalFile
                    check(out.path.startsWith(target.canonicalPath + File.separator)) {
                        "Invalid model archive entry"
                    }
                    if (entry.isDirectory) {
                        out.mkdirs()
                    } else {
                        out.parentFile?.mkdirs()
                        out.outputStream().use { output ->
                            val buffer = ByteArray(64 * 1024)
                            var remaining = entry.size
                            while (remaining > 0) {
                                val count = tar.read(buffer, 0, minOf(buffer.size.toLong(), remaining).toInt())
                                check(count > 0) { "Unexpected end of model archive" }
                                output.write(buffer, 0, count)
                                remaining -= count
                            }
                        }
                    }
                    entry = tar.nextTarEntry
                }
            }
        } finally {
            archive.delete()
        }
        check(modelFile(context, language)?.exists() == true) {
            "The downloaded archive did not contain an ONNX model"
        }
        progress("مدل آماده شد.")
    }
}
