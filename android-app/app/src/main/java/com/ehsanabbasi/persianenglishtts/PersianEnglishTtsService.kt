package com.ehsanabbasi.persianenglishtts

import android.media.AudioFormat
import android.speech.tts.SynthesisCallback
import android.speech.tts.SynthesisRequest
import android.speech.tts.TextToSpeech
import android.speech.tts.TextToSpeechService
import android.speech.tts.Voice
import java.util.Locale
import java.util.concurrent.atomic.AtomicBoolean

class PersianEnglishTtsService : TextToSpeechService() {
    private val stopped = AtomicBoolean(false)

    override fun onIsLanguageAvailable(lang: String?, country: String?, variant: String?): Int {
        return when (lang?.lowercase(Locale.ROOT)) {
            "fa", "fas", "per" -> TextToSpeech.LANG_AVAILABLE
            "en", "eng" -> TextToSpeech.LANG_AVAILABLE
            else -> TextToSpeech.LANG_NOT_SUPPORTED
        }
    }

    override fun onLoadLanguage(lang: String?, country: String?, variant: String?): Int {
        return onIsLanguageAvailable(lang, country, variant)
    }

    override fun onGetLanguage(): Array<String> = arrayOf("fa", "IR", "")

    override fun onGetVoices(): List<Voice> = listOf(
        Voice("fa-IR", Locale.forLanguageTag("fa-IR"),
            Voice.QUALITY_HIGH, Voice.LATENCY_NORMAL, false, emptySet()),
        Voice("en-US", Locale.forLanguageTag("en-US"),
            Voice.QUALITY_HIGH, Voice.LATENCY_NORMAL, false, emptySet())
    )

    override fun onIsValidVoiceName(voiceName: String?): Int =
        if (voiceName == "fa-IR" || voiceName == "en-US") {
            TextToSpeech.SUCCESS
        } else {
            TextToSpeech.ERROR
        }

    override fun onLoadVoice(voiceName: String?): Int =
        if (onIsValidVoiceName(voiceName) == TextToSpeech.SUCCESS) {
            TextToSpeech.SUCCESS
        } else TextToSpeech.ERROR

    override fun onGetDefaultVoiceNameFor(
        lang: String?, country: String?, variant: String?
    ): String? = when (lang?.lowercase(Locale.ROOT)) {
        "fa", "fas", "per" -> "fa-IR"
        "en", "eng" -> "en-US"
        else -> null
    }

    override fun onStop() {
        stopped.set(true)
    }

    override fun onSynthesizeText(request: SynthesisRequest?, callback: SynthesisCallback?) {
        if (request == null || callback == null) return
        stopped.set(false)

        val input = request.charSequenceText?.toString().orEmpty()
        if (input.isBlank()) {
            callback.start(22050, AudioFormat.ENCODING_PCM_16BIT, 1)
            callback.done()
            return
        }

        try {
            val defaultLanguage = if (
                request.voiceName == "en-US" ||
                request.language.equals("en", true) ||
                request.language.equals("eng", true)
            ) "en" else "fa"

            val runs = splitByScript(input, defaultLanguage)
            callback.start(22050, AudioFormat.ENCODING_PCM_16BIT, 1)

            val rate = (request.speechRate.takeIf { it > 0 } ?: 100) / 100f
            for ((language, segment) in runs) {
                if (stopped.get()) break
                if (segment.isBlank()) continue
                PiperRuntime.generate(
                    applicationContext,
                    segment,
                    language,
                    rate.coerceIn(0.5f, 2.0f)
                ) { samples ->
                    if (stopped.get()) return@generate 0
                    val bytes = toPcm16(samples)
                    var offset = 0
                    while (offset < bytes.size && !stopped.get()) {
                        val count = minOf(callback.maxBufferSize, bytes.size - offset)
                        val result = callback.audioAvailable(bytes, offset, count)
                        if (result != TextToSpeech.SUCCESS) return@generate 0
                        offset += count
                    }
                    if (stopped.get()) 0 else 1
                }
            }
            if (stopped.get()) callback.error() else callback.done()
        } catch (_: Throwable) {
            callback.error()
        }
    }

    private fun splitByScript(text: String, fallback: String): List<Pair<String, String>> {
        val result = mutableListOf<Pair<String, String>>()
        val regex = Regex("[\\u0600-\\u06FF\\u0750-\\u077F\\u08A0-\\u08FF]+|[^\\u0600-\\u06FF\\u0750-\\u077F\\u08A0-\\u08FF]+")
        for (match in regex.findAll(text)) {
            val part = match.value
            val language = when {
                part.any { it.code in 0x0600..0x06FF || it.code in 0x0750..0x077F || it.code in 0x08A0..0x08FF } -> "fa"
                part.any { it in 'A'..'Z' || it in 'a'..'z' } -> "en"
                else -> fallback
            }
            if (result.isNotEmpty() && result.last().first == language) {
                val last = result.removeAt(result.lastIndex)
                result.add(language to (last.second + part))
            } else {
                result.add(language to part)
            }
        }
        return result
    }

    private fun toPcm16(samples: FloatArray): ByteArray {
        val bytes = ByteArray(samples.size * 2)
        for (i in samples.indices) {
            val sample = (samples[i].coerceIn(-1f, 1f) * 32767f).toInt()
            bytes[i * 2] = sample.toByte()
            bytes[i * 2 + 1] = (sample shr 8).toByte()
        }
        return bytes
    }
}
