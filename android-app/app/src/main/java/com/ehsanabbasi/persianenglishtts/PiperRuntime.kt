package com.ehsanabbasi.persianenglishtts

import android.content.Context
import com.github.csukuangfj.piper.phonemize.piperPhonemizeInitialize
import com.github.csukuangfj.piper.phonemize.piperPhonemizeText
import com.k2fsa.sherpa.onnx.GenerationConfig
import com.k2fsa.sherpa.onnx.OfflineTts
import com.k2fsa.sherpa.onnx.getOfflineTtsConfig

object PiperRuntime {
    @Volatile private var initialized = false
    @Volatile private var bilingual: OfflineTts? = null

    @Synchronized
    fun initialize(context: Context) {
        if (!initialized) {
            piperPhonemizeInitialize(context.applicationContext)
            initialized = true
        }
    }

    @Synchronized
    private fun engine(context: Context): OfflineTts {
        bilingual?.let { return it }
        // The voice files are packaged in the APK and copied locally on first use.
        PiperModelManager.ensureInstalled(context.applicationContext)
        initialize(context)
        val model = PiperModelManager.modelFile(context, "fa")
            ?: error("مدل واحد فارسی و انگلیسی نصب نشده است.")
        val modelDirectory = model.parentFile
            ?: error("پوشه مدل پیدا نشد.")
        val config = getOfflineTtsConfig(
            modelDir = modelDirectory.absolutePath,
            modelName = model.name,
            numThreads = 2
        )
        return OfflineTts(config = config).also { bilingual = it }
    }

    private fun phonemes(text: String, language: String): Array<IntArray> {
        // Keep one bilingual speaker/model, but phonemize each script correctly.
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
        require(language == "fa" || language == "en") { "Unsupported language: $language" }
        val tts = engine(context)
        val config = GenerationConfig(
            speed = speed.coerceIn(0.5f, 2.0f),
            phonemeCodepoints = phonemes(text, language)
        )
        tts.generateWithConfigAndCallback("", config, onSamples)
    }

    @Synchronized
    fun release() {
        bilingual?.release()
        bilingual = null
    }
}
