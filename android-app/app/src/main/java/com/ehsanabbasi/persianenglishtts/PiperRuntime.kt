package com.ehsanabbasi.persianenglishtts

import android.content.Context
import com.github.csukuangfj.piper.phonemize.piperPhonemizeInitialize
import com.github.csukuangfj.piper.phonemize.piperPhonemizeText
import com.k2fsa.sherpa.onnx.GenerationConfig
import com.k2fsa.sherpa.onnx.OfflineTts
import com.k2fsa.sherpa.onnx.getOfflineTtsConfig
import java.io.File

object PiperRuntime {
    @Volatile private var initialized = false
    @Volatile private var persian: OfflineTts? = null
    @Volatile private var english: OfflineTts? = null

    @Synchronized
    fun initialize(context: Context) {
        if (!initialized) {
            piperPhonemizeInitialize(context.applicationContext)
            initialized = true
        }
    }

    @Synchronized
    fun engine(context: Context, language: String): OfflineTts {
        initialize(context)
        val existing = if (language == "fa") persian else english
        if (existing != null) return existing

        val model = PiperModelManager.modelFile(context, language)
            ?: error("مدل ${if (language == "fa") "فارسی" else "انگلیسی"} نصب نشده است.")
        val config = getOfflineTtsConfig(
            modelDir = model.parentFile!!.absolutePath,
            modelName = model.name,
            numThreads = 2
        )
        val created = OfflineTts(config = config)
        if (language == "fa") persian = created else english = created
        return created
    }

    fun phonemes(text: String, language: String): Array<IntArray> {
        val voice = if (language == "fa") "fa" else "en-us"
        val result = piperPhonemizeText(text, voice)
            ?: error("تبدیل متن به واج ناموفق بود.")
        return try {
            Array(result.numSentences) { index -> result.getPhonemes(index) }
        } finally {
            result.close()
        }
    }

    fun generate(
        context: Context,
        text: String,
        language: String,
        speed: Float,
        onSamples: (FloatArray) -> Int
    ) {
        val tts = engine(context, language)
        val config = GenerationConfig(
            speed = speed.coerceIn(0.5f, 2.0f),
            phonemeCodepoints = phonemes(text, language)
        )
        if (tts.sampleRate() == 22050) {
            tts.generateWithConfigAndCallback("", config, onSamples)
        } else {
            // Android's synthesis callback accepts one sample rate per utterance.
            // Normalize the 16 kHz English model to the Persian model's 22.05 kHz.
            val audio = tts.generateWithConfig("", config)
            onSamples(resampleLinear(audio.samples, audio.sampleRate, 22050))
        }
    }

    private fun resampleLinear(input: FloatArray, sourceRate: Int, targetRate: Int): FloatArray {
        if (sourceRate == targetRate || input.isEmpty()) return input
        val outputSize = (input.size.toLong() * targetRate / sourceRate).toInt().coerceAtLeast(1)
        val output = FloatArray(outputSize)
        val scale = sourceRate.toDouble() / targetRate
        for (i in output.indices) {
            val position = i * scale
            val left = position.toInt().coerceAtMost(input.lastIndex)
            val right = (left + 1).coerceAtMost(input.lastIndex)
            val fraction = (position - left).toFloat()
            output[i] = input[left] * (1f - fraction) + input[right] * fraction
        }
        return output
    }

    @Synchronized
    fun release() {
        persian?.release()
        english?.release()
        persian = null
        english = null
    }
}
