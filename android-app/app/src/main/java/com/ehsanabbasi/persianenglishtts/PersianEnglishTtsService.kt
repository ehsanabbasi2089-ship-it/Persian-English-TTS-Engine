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
    private val generation = AtomicLong(0L)

    override fun onIsLanguageAvailable(lang: String?, country: String?, variant: String?): Int =
        when (lang?.lowercase(Locale.ROOT)) {
            "fa", "fas", "per", "en", "eng" -> TextToSpeech.LANG_AVAILABLE
            else -> TextToSpeech.LANG_NOT_SUPPORTED
        }

    override fun onLoadLanguage(lang: String?, country: String?, variant: String?): Int =
        onIsLanguageAvailable(lang, country, variant)

    override fun onGetLanguage(): Array<String> = arrayOf("fa", "IR", "")

    override fun onGetVoices(): List<Voice> = listOf(
        Voice("moss-bilingual", Locale.forLanguageTag("fa-IR"),
            Voice.QUALITY_NORMAL, Voice.LATENCY_NORMAL, false, emptySet())
    )

    override fun onIsValidVoiceName(voiceName: String?): Int =
        if (voiceName == "moss-bilingual") TextToSpeech.SUCCESS else TextToSpeech.ERROR

    override fun onLoadVoice(voiceName: String?): Int =
        if (onIsValidVoiceName(voiceName) == TextToSpeech.SUCCESS)
            TextToSpeech.SUCCESS else TextToSpeech.ERROR

    override fun onGetDefaultVoiceNameFor(lang: String?, country: String?, variant: String?): String? =
        if (onIsLanguageAvailable(lang, country, variant) == TextToSpeech.LANG_AVAILABLE)
            "moss-bilingual" else null

    override fun onStop() {
        generation.incrementAndGet()
        super.onStop()
    }

    override fun onDestroy() {
        generation.incrementAndGet()
        MossRuntime.release()
        super.onDestroy()
    }

    override fun onSynthesizeText(request: SynthesisRequest?, callback: SynthesisCallback?) {
        if (request == null || callback == null) return
        val current = generation.incrementAndGet()
        fun cancelled() = generation.get() != current
        val input = request.charSequenceText?.toString().orEmpty()
        if (input.isBlank()) {
            callback.start(24000, AudioFormat.ENCODING_PCM_16BIT, 1)
            callback.done()
            return
        }

        try {
            val fallback = if (request.language.equals("en", true) ||
                request.language.equals("eng", true)) "en" else "fa"
            val runs = splitByScript(input, fallback)
            var started = false

            for ((_, run) in runs) {
                for (sentence in splitForProsody(run)) {
                    if (cancelled()) {
                        callback.error()
                        return
                    }
                    if (sentence.isBlank()) continue
                    val (sampleRate, pcm) = MossRuntime.synthesize(
                        applicationContext, sentence, maxFrames = 375
                    )
                    if (!started) {
                        callback.start(sampleRate, AudioFormat.ENCODING_PCM_16BIT, 1)
                        started = true
                    }
                    val bytes = toPcm16(pcm)
                    val maxChunk = (callback.maxBufferSize.coerceAtLeast(2) / 2) * 2
                    var offset = 0
                    while (offset < bytes.size && !cancelled()) {
                        val count = minOf(maxChunk, bytes.size - offset)
                        if (callback.audioAvailable(bytes, offset, count) != TextToSpeech.SUCCESS) {
                            callback.error()
                            return
                        }
                        offset += count
                    }
                    if (cancelled()) {
                        callback.error()
                        return
                    }
                    val pause = pauseAfter(sentence)
                    if (pause > 0 && !sendSilence(callback, sampleRate, pause, ::cancelled)) {
                        callback.error()
                        return
                    }
                }
            }
            if (!started) callback.start(24000, AudioFormat.ENCODING_PCM_16BIT, 1)
            if (cancelled()) callback.error() else callback.done()
        } catch (_: Throwable) {
            callback.error()
        }
    }

    private fun splitForProsody(text: String): List<String> =
        Regex("(?<=[,،;؛:!?؟.!])|\\n+").split(text)
            .map { it.trim() }.filter { it.isNotEmpty() }

    private fun pauseAfter(text: String): Int = when (text.trimEnd().lastOrNull()) {
        ',', '،', ';', '؛', ':' -> 120
        '?', '؟' -> 280
        '!', '.', '۔' -> 240
        else -> 0
    }

    private fun sendSilence(
        callback: SynthesisCallback, sampleRate: Int, durationMs: Int, isCancelled: () -> Boolean
    ): Boolean {
        val total = sampleRate * 2 * durationMs / 1000
        val chunkSize = (callback.maxBufferSize.coerceAtLeast(2) / 2) * 2
        val silence = ByteArray(chunkSize)
        var remaining = total - total % 2
        while (remaining > 0 && !isCancelled()) {
            val count = minOf(remaining, silence.size)
            if (callback.audioAvailable(silence, 0, count) != TextToSpeech.SUCCESS) return false
            remaining -= count
        }
        return !isCancelled()
    }

    private fun splitByScript(text: String, fallback: String): List<Pair<String, String>> {
        val result = mutableListOf<Pair<String, String>>()
        val pattern = Regex("[\\u0600-\\u06FF\\u0750-\\u077F\\u08A0-\\u08FF]+|[^\\u0600-\\u06FF\\u0750-\\u077F\\u08A0-\\u08FF]+")
        for (match in pattern.findAll(text)) {
            val part = match.value
            val language = when {
                part.any { it.code in 0x0600..0x06FF || it.code in 0x0750..0x077F || it.code in 0x08A0..0x08FF } -> "fa"
                part.any { it in 'A'..'Z' || it in 'a'..'z' } -> "en"
                else -> fallback
            }
            if (result.lastOrNull()?.first == language) {
                val previous = result.removeAt(result.lastIndex)
                result.add(language to (previous.second + part))
            } else result.add(language to part)
        }
        return result
    }

    private fun toPcm16(samples: FloatArray): ByteArray {
        val bytes = ByteArray(samples.size * 2)
        for (i in samples.indices) {
            val value = (samples[i].coerceIn(-1f, 1f) * 32767f).toInt()
            bytes[i * 2] = value.toByte()
            bytes[i * 2 + 1] = (value shr 8).toByte()
        }
        return bytes
    }
}
