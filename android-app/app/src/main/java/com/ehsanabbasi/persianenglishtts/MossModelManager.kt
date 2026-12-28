package com.ehsanabbasi.persianenglishtts

import android.content.Context
import android.os.StatFs
import org.json.JSONArray
import java.io.BufferedInputStream
import java.io.File
import java.io.FileOutputStream
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder

/**
 * Downloads the official MOSS ONNX assets into app-private storage.
 * Large model weights stay outside the APK and are fetched only once.
 */
object MossModelManager {
    private const val ROOT = "moss_tts_onnx"
    private const val TTS_REPO = "OpenMOSS-Team/MOSS-TTS-Nano-100M-ONNX"
    private const val CODEC_REPO = "OpenMOSS-Team/MOSS-Audio-Tokenizer-Nano-ONNX"

    fun modelRoot(context: Context): File =
        File(context.applicationContext.filesDir, ROOT)

    fun ttsDir(context: Context): File = File(modelRoot(context), "MOSS-TTS-Nano-100M-ONNX")

    @Synchronized
    fun ensureInstalled(context: Context, onProgress: (String) -> Unit = {}) {
        val root = modelRoot(context)
        root.mkdirs()
        downloadRepository(TTS_REPO, ttsDir(context), onProgress)
        downloadRepository(CODEC_REPO, File(root, "MOSS-Audio-Tokenizer-Nano-ONNX"), onProgress)
        check(File(ttsDir(context), "tokenizer.model").isFile) {
            "فایل توکن‌ساز MOSS دریافت نشده است."
        }
        check(File(ttsDir(context), "browser_poc_manifest.json").isFile) {
            "فایل راهنمای مدل MOSS دریافت نشده است."
        }
    }

    private fun downloadRepository(repo: String, destination: File, onProgress: (String) -> Unit) {
        destination.mkdirs()
        val files = listRepositoryFiles(repo)
        require(files.isNotEmpty()) { "فهرست فایل‌های مدل $repo خالی است." }
        val required = files.filter { file ->
            val path = file.first
            path.endsWith(".onnx") || path.endsWith(".data") ||
                path.endsWith(".json") || path.endsWith(".model")
        }
        require(required.any { it.first.endsWith(".onnx") }) {
            "فایل‌های ONNX در مخزن $repo پیدا نشد."
        }

        val totalBytes = required.sumOf { it.second.coerceAtLeast(0L) }
        val usableBytes = StatFs(destination.absolutePath).availableBytes
        require(totalBytes == 0L || usableBytes > totalBytes + 250L * 1024L * 1024L) {
            "فضای خالی کافی برای دریافت مدل MOSS وجود ندارد."
        }

        for ((relativePath, expectedSize) in required) {
            val target = File(destination, relativePath).canonicalFile
            require(target.path.startsWith(destination.canonicalPath + File.separator)) {
                "مسیر نامعتبر در فهرست فایل‌های مدل."
            }
            if (target.isFile && (expectedSize <= 0L || target.length() == expectedSize)) {
                continue
            }
            target.parentFile?.mkdirs()
            onProgress("دریافت مدل گفتار: ${target.name}")
            downloadFile(repo, relativePath, target, expectedSize)
        }
    }

    private fun listRepositoryFiles(repo: String): List<Pair<String, Long>> {
        val url = URL("https://huggingface.co/api/models/$repo/tree/main?recursive=true&expand=true&limit=1000")
        val connection = (url.openConnection() as HttpURLConnection).apply {
            connectTimeout = 20000
            readTimeout = 60000
            requestMethod = "GET"
            setRequestProperty("User-Agent", "Avakhan-Android/0.4")
            setRequestProperty("Accept", "application/json")
        }
        try {
            check(connection.responseCode in 200..299) {
                "دریافت فهرست مدل ناموفق بود: HTTP ${connection.responseCode}"
            }
            val body = connection.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
            val json = JSONArray(body)
            val result = ArrayList<Pair<String, Long>>(json.length())
            for (index in 0 until json.length()) {
                val item = json.getJSONObject(index)
                if (item.optString("type") != "file") continue
                val path = item.optString("path")
                if (path.isNotBlank()) result += path to item.optLong("size", 0L)
            }
            return result
        } finally {
            connection.disconnect()
        }
    }

    private fun downloadFile(repo: String, path: String, target: File, expectedSize: Long) {
        val encodedPath = path.split("/").joinToString("/") {
            URLEncoder.encode(it, "UTF-8").replace("+", "%20")
        }
        val temporary = File(target.parentFile, target.name + ".part")
        var offset = if (temporary.isFile) temporary.length() else 0L
        if (expectedSize > 0L && offset == expectedSize) {
            if (target.exists()) target.delete()
            check(temporary.renameTo(target)) { "ذخیره فایل ${target.name} ناموفق بود." }
            return
        }
        if (expectedSize > 0L && offset > expectedSize) {
            temporary.delete()
            offset = 0L
        }
        val connection = (URL("https://huggingface.co/$repo/resolve/main/$encodedPath")
            .openConnection() as HttpURLConnection).apply {
            connectTimeout = 30000
            readTimeout = 120000
            instanceFollowRedirects = true
            requestMethod = "GET"
            setRequestProperty("User-Agent", "Avakhan-Android/0.4")
            if (offset > 0L) setRequestProperty("Range", "bytes=$offset-")
        }
        try {
            val response = connection.responseCode
            check(response == HttpURLConnection.HTTP_OK || response == HttpURLConnection.HTTP_PARTIAL) {
                "دریافت ${target.name} ناموفق بود: HTTP $response"
            }
            val append = offset > 0L && response == HttpURLConnection.HTTP_PARTIAL
            BufferedInputStream(connection.inputStream).use { input ->
                FileOutputStream(temporary, append).use { output ->
                    val buffer = ByteArray(1024 * 1024)
                    while (true) {
                        val count = input.read(buffer)
                        if (count < 0) break
                        output.write(buffer, 0, count)
                    }
                    output.fd.sync()
                }
            }
            check(temporary.isFile && temporary.length() > 0L) {
                "فایل ${target.name} خالی دریافت شد."
            }
            check(expectedSize <= 0L || temporary.length() == expectedSize) {
                "اندازه فایل ${target.name} هنوز کامل نیست؛ اجرای بعدی دریافت را ادامه می‌دهد."
            }
            if (target.exists()) target.delete()
            check(temporary.renameTo(target)) { "ذخیره فایل ${target.name} ناموفق بود." }
        } finally {
            connection.disconnect()
            // Keep a partial file after network errors so the next attempt can resume it.
        }
    }
}
