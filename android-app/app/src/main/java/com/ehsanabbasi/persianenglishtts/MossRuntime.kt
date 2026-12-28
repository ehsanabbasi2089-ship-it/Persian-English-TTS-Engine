package com.ehsanabbasi.persianenglishtts

import android.content.Context
import java.io.File
import java.io.RandomAccessFile

/**
 * One MOSS model and one built-in reference voice are shared by Persian and English.
 */
object MossRuntime {
    @Volatile private var engine: MossOnnxDemoEngine? = null
    @Volatile private var tokenizer: MossTextTokenizer? = null

    @Synchronized
    fun prepare(context: Context, onProgress: (String) -> Unit = {}) {
        if (engine != null && tokenizer != null) return
        val app = context.applicationContext
        MossModelManager.ensureInstalled(app, onProgress)
        val ttsDirectory = MossModelManager.ttsDir(app)
        val loadedTokenizer = MossTextTokenizer.load(File(ttsDirectory, "tokenizer.model"))
        val loadedEngine = MossOnnxDemoEngine(
            modelRoot = MossModelManager.modelRoot(app),
            outputDir = File(app.cacheDir, "moss-audio"),
            cpuThreads = 2
        )
        tokenizer = loadedTokenizer
        engine = loadedEngine
    }

    fun isPrepared(): Boolean = engine != null && tokenizer != null

    fun generate(
        context: Context,
        text: String,
        onProgress: (String) -> Unit = {}
    ): Pair<FloatArray, Int> {
        prepare(context, onProgress)
        val ids = tokenizer?.encode(text) ?: error("توکن‌ساز MOSS آماده نیست.")
        val output = File(context.cacheDir, "moss-audio/tts-${System.nanoTime()}.wav")
        val result = engine?.synthesize(
            textTokenIds = ids,
            outputFile = output,
            voice = "Junhao",
            maxFrames = 375
        ) ?: error("موتور MOSS آماده نیست.")
        val samples = readPcm16Wav(output)
        output.delete()
        return samples to result.sampleRate
    }

    private fun readPcm16Wav(file: File): FloatArray {
        RandomAccessFile(file, "r").use { input ->
            require(input.length() >= 44L) { "فایل صوتی خروجی MOSS معتبر نیست." }
            input.seek(20L)
            val format = readLeShort(input)
            val channels = readLeShort(input)
            input.seek(34L)
            val bitsPerSample = readLeShort(input)
            require(format == 1 && bitsPerSample == 16 && channels >= 1) {
                "قالب صوتی خروجی MOSS پشتیبانی نمی‌شود."
            }
            input.seek(40L)
            val dataSize = readLeInt(input).coerceAtMost((input.length() - 44L).toInt())
            require(dataSize > 0) { "مدل MOSS صدای قابل پخش تولید نکرد." }
            val count = dataSize / 2
            val samples = FloatArray(count)
            for (index in 0 until count) {
                val value = readLeShort(input).toShort().toInt()
                samples[index] = value / 32768f
            }
            return samples
        }
    }

    private fun readLeShort(input: RandomAccessFile): Int {
        val low = input.read()
        val high = input.read()
        require(low >= 0 && high >= 0) { "پایان غیرمنتظره فایل صوتی." }
        return low or (high shl 8)
    }

    private fun readLeInt(input: RandomAccessFile): Int {
        val b0 = input.read()
        val b1 = input.read()
        val b2 = input.read()
        val b3 = input.read()
        require(b0 >= 0 && b1 >= 0 && b2 >= 0 && b3 >= 0) {
            "پایان غیرمنتظره فایل صوتی."
        }
        return b0 or (b1 shl 8) or (b2 shl 16) or (b3 shl 24)
    }

    @Synchronized
    fun release() {
        engine?.close()
        engine = null
        tokenizer = null
    }
}
