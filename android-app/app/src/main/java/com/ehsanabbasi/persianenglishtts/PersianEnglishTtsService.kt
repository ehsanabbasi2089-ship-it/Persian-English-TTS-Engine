package com.ehsanabbasi.persianenglishtts

import android.media.AudioFormat
import android.speech.tts.SynthesisCallback
import android.speech.tts.SynthesisRequest
import android.speech.tts.TextToSpeech
import android.speech.tts.TextToSpeechService
import android.speech.tts.Voice
import java.util.Locale
import java.util.concurrent.atomic.AtomicLong

class PersianEnglishTtsService : TextToSpeechService() {
    private val synthesisGeneration = AtomicLong(0L)
    @Volatile private var loadedLanguage = "fa"

    override fun onIsLanguageAvailable(lang: String?, country: String?, variant: String?): Int =
        when (lang?.lowercase(Locale.ROOT)) {
            "fa", "fas", "per", "en", "eng" -> TextToSpeech.LANG_AVAILABLE
            else -> TextToSpeech.LANG_NOT_SUPPORTED
        }

    override fun onLoadLanguage(lang: String?, country: String?, variant: String?): Int {
        val result = onIsLanguageAvailable(lang, country, variant)
        if (result >= TextToSpeech.LANG_AVAILABLE && lang != null) {
            loadedLanguage = when (lang.lowercase(Locale.ROOT)) {
                "en", "eng" -> "en"
                else -> "fa"
            }
        }
        return result
    }

    override fun onGetLanguage(): Array<String> =
        if (loadedLanguage == "en") arrayOf("en", "US", "") else arrayOf("fa", "IR", "")

    // Android gets a locale-correct voice entry for each language, but both
    // entries deliberately synthesize with the exact same MOSS speaker prompt.
    override fun onGetVoices(): List<Voice> = listOf(
        Voice(
            "moss-shared-speaker-fa",
            Locale.forLanguageTag("fa-IR"),
            Voice.QUALITY_HIGH,
            Voice.LATENCY_NORMAL,
            false,
            emptySet()
        ),
        Voice(
            "moss-shared-speaker-en",
            Locale.forLanguageTag("en-US"),
            Voice.QUALITY_HIGH,
            Voice.LATENCY_NORMAL,
            false,
            emptySet()
        )
    )

    override fun onIsValidVoiceName(voiceName: String?): Int =
        if (voiceName == "moss-shared-speaker-fa" || voiceName == "moss-shared-speaker-en") {
            TextToSpeech.SUCCESS
        } else {
            TextToSpeech.ERROR
        }

    override fun onLoadVoice(voiceName: String?): Int =
        if (onIsValidVoiceName(voiceName) == TextToSpeech.SUCCESS) {
            TextToSpeech.SUCCESS
        } else {
            TextToSpeech.ERROR
        }

    override fun onGetDefaultVoiceNameFor(
        lang: String?, country: String?, variant: String?
    ): String? = when (lang?.lowercase(Locale.ROOT)) {
        "fa", "fas", "per" -> "moss-shared-speaker-fa"
        "en", "eng" -> "moss-shared-speaker-en"
        else -> null
    }

    override fun onStop() {
        synthesisGeneration.incrementAndGet()
    }

    override fun onDestroy() {
        synthesisGeneration.incrementAndGet()
        MossRuntime.release()
        super.onDestroy()
    }

    override fun onSynthesizeText(request: SynthesisRequest?, callback: SynthesisCallback?) {
        if (request == null || callback == null) return
        val generation = synthesisGeneration.incrementAndGet()
        fun cancelled() = synthesisGeneration.get() != generation
        val input = request.charSequenceText?.toString().orEmpty()
        if (input.isBlank()) {
            callback.start(48000, AudioFormat.ENCODING_PCM_16BIT, 1)
            callback.done()
            return
        }

        try {
            val (samples, sampleRate) = MossRuntime.generate(applicationContext, input)
            if (cancelled()) {
                callback.error()
                return
            }
            callback.start(sampleRate, AudioFormat.ENCODING_PCM_16BIT, 1)
            val maxSamples = (callback.maxBufferSize.coerceAtLeast(2) / 2).coerceAtLeast(1)
            var offset = 0
            while (offset < samples.size) {
                if (cancelled()) {
                    callback.error()
                    return
                }
                val count = minOf(maxSamples, samples.size - offset)
                val bytes = ByteArray(count * 2)
                for (index in 0 until count) {
                    val value = (samples[offset + index].coerceIn(-1f, 1f) * 32767f).toInt()
                    bytes[index * 2] = value.toByte()
                    bytes[index * 2 + 1] = (value shr 8).toByte()
                }
                if (callback.audioAvailable(bytes, 0, bytes.size) != TextToSpeech.SUCCESS) {
                    callback.error()
                    return
                }
                offset += count
            }
            if (cancelled()) callback.error() else callback.done()
        } catch (_: Throwable) {
            callback.error()
        }
    }
}
