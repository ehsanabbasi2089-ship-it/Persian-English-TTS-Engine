package com.ehsanabbasi.persianenglishtts

import android.media.AudioFormat
import android.speech.tts.SynthesisCallback
import android.speech.tts.SynthesisRequest
import android.speech.tts.TextToSpeech
import android.speech.tts.TextToSpeechService
import android.speech.tts.Voice
import android.util.Log
import java.util.Locale
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicLong

class PersianEnglishTtsService : TextToSpeechService() {
    private val generation = AtomicLong(0L)
    private val warmupExecutor = Executors.newSingleThreadExecutor()
    @Volatile private var loadedLanguage = arrayOf("fa", "IR", "")

    override fun onCreate() {
        super.onCreate()
        // Load the large offline model and create ONNX sessions before the first
        // utterance whenever Android starts the TTS service early enough.
        warmupExecutor.execute {
            try {
                MossRuntime.prepare(applicationContext)
            } catch (error: Throwable) {
                Log.e("AvakhanTTS", "MOSS warm-up failed; it will retry on demand", error)
            }
        }
    }

    override fun onIsLanguageAvailable(lang: String?, country: String?, variant: String?): Int =
        when (lang?.lowercase(Locale.ROOT)) {
            "fa", "fas", "per", "en", "eng" -> TextToSpeech.LANG_AVAILABLE
            else -> TextToSpeech.LANG_NOT_SUPPORTED
        }

    override fun onLoadLanguage(lang: String?, country: String?, variant: String?): Int {
        val result = onIsLanguageAvailable(lang, country, variant)
        if (result == TextToSpeech.LANG_AVAILABLE) {
            val isEnglish = lang.equals("en", true) || lang.equals("eng", true)
            loadedLanguage = arrayOf(
                if (isEnglish) "en" else "fa",
                country ?: if (isEnglish) "US" else "IR",
                variant.orEmpty()
            )
        }
        return result
    }

    override fun onGetLanguage(): Array<String> = loadedLanguage.copyOf()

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
    }

    override fun onDestroy() {
        generation.incrementAndGet()
        warmupExecutor.shutdownNow()
        MossRuntime.release()
        super.onDestroy()
    }

    override fun onSynthesizeText(request: SynthesisRequest?, callback: SynthesisCallback?) {
        if (request == null || callback == null) return
        val current = generation.incrementAndGet()
        fun cancelled() = generation.get() != current

        // Keep the exact utterance intact: splitting it can trigger multiple
        // expensive model runs and can damage bilingual pronunciation.
        val input = request.charSequenceText?.toString().orEmpty()
        if (input.isBlank()) {
            callback.start(48000, AudioFormat.ENCODING_PCM_16BIT, 1)
            callback.done()
            return
        }

        try {
            if (cancelled()) {
                callback.error()
                return
            }
            // Generate and deliver bounded text segments one at a time. The previous
            // implementation waited for the entire utterance before callback.start(),
            // so TalkBack received no audio until every frame had been generated.
            val segments = splitForStreaming(input)
            var audioStarted = false
            var outputSampleRate = 0
            val maxChunk = (callback.maxBufferSize.coerceAtLeast(2) / 2) * 2

            for (segment in segments) {
                if (cancelled()) {
                    callback.error()
                    return
                }
                val (sampleRate, pcm) = MossRuntime.synthesize(
                    applicationContext, segment, maxFrames = 160
                )
                if (sampleRate <= 0 || pcm.isEmpty()) {
                    callback.error()
                    return
                }
                if (!audioStarted) {
                    outputSampleRate = sampleRate
                    callback.start(outputSampleRate, AudioFormat.ENCODING_PCM_16BIT, 1)
                    audioStarted = true
                } else if (sampleRate != outputSampleRate) {
                    callback.error()
                    return
                }

                val bytes = toPcm16(pcm)
                var offset = 0
                while (offset < bytes.size && !cancelled()) {
                    val count = minOf(maxChunk, bytes.size - offset)
                    if (callback.audioAvailable(bytes, offset, count) != TextToSpeech.SUCCESS) {
                        callback.error()
                        return
                    }
                    offset += count
                }
            }
            if (cancelled() || !audioStarted) callback.error() else callback.done()
        } catch (error: Throwable) {
            Log.e("AvakhanTTS", "MOSS synthesis failed", error)
            callback.error()
        }
    }

    /**
     * Keep sentence boundaries where possible, but cap each inference request so
     * long paragraphs can start playing before the full paragraph is synthesized.
     */
    private fun splitForStreaming(text: String, maxChars: Int = 120): List<String> {
        val sentences = text.trim().split(Regex("(?<=[.!?؟؛۔])\\s+"))
            .filter { it.isNotBlank() }
        val result = ArrayList<String>()
        for (sentence in sentences) {
            if (sentence.length <= maxChars) {
                result += sentence
                continue
            }
            val words = sentence.split(Regex("\\s+"))
            var current = StringBuilder()
            for (word in words) {
                if (current.isNotEmpty() && current.length + 1 + word.length > maxChars) {
                    result += current.toString()
                    current = StringBuilder()
                }
                if (word.length > maxChars) {
                    if (current.isNotEmpty()) {
                        result += current.toString()
                        current = StringBuilder()
                    }
                    var start = 0
                    while (start < word.length) {
                        val end = minOf(start + maxChars, word.length)
                        result += word.substring(start, end)
                        start = end
                    }
                } else {
                    if (current.isNotEmpty()) current.append(' ')
                    current.append(word)
                }
            }
            if (current.isNotEmpty()) result += current.toString()
        }
        return result.ifEmpty { listOf(text.trim()) }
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