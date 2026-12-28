package com.ehsanabbasi.persianenglishtts
import android.media.AudioFormat
import android.speech.tts.SynthesisCallback
import android.speech.tts.SynthesisRequest
import android.speech.tts.TextToSpeech
import android.speech.tts.TextToSpeechService
import android.speech.tts.Voice
import com.ehsanabbasi.persianenglishtts.moss.MossOnnxEngine
import com.ehsanabbasi.persianenglishtts.moss.MossSentencePiece
import java.io.File
import java.io.FileInputStream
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
        Voice("moss-unified-bilingual", Locale.forLanguageTag("fa-IR"),
            Voice.QUALITY_NORMAL, Voice.LATENCY_NORMAL, false, emptySet())
    )
    override fun onIsValidVoiceName(voiceName: String?): Int =
        if (voiceName == "moss-unified-bilingual") TextToSpeech.SUCCESS else TextToSpeech.ERROR
    override fun onLoadVoice(voiceName: String?): Int =
        if (onIsValidVoiceName(voiceName) == TextToSpeech.SUCCESS) TextToSpeech.SUCCESS else TextToSpeech.ERROR
    override fun onGetDefaultVoiceNameFor(lang: String?, country: String?, variant: String?): String? =
        when (lang?.lowercase(Locale.ROOT)) {
            "fa", "fas", "per", "en", "eng" -> "moss-unified-bilingual"
            else -> null
        }
    override fun onStop() { generation.incrementAndGet() }
    override fun onDestroy() { generation.incrementAndGet(); super.onDestroy() }

    override fun onSynthesizeText(request: SynthesisRequest?, callback: SynthesisCallback?) {
        if (request == null || callback == null) return
        val id = generation.incrementAndGet()
        fun cancelled() = generation.get() != id
        val text = request.charSequenceText?.toString().orEmpty().trim()
        if (text.isEmpty()) {
            callback.start(48000, AudioFormat.ENCODING_PCM_16BIT, 1)
            callback.done()
            return
        }
        var output: File? = null
        try {
            MossModelManager.ensureInstalled(applicationContext)
            if (cancelled()) return
            val tokens = MossSentencePiece.encode(MossModelManager.tokenizerFile(applicationContext), text)
            if (cancelled()) return
            output = File(cacheDir, "moss_tts_" + id + ".wav")
            MossOnnxEngine(MossModelManager.modelRoot(applicationContext), cacheDir, 2).use { engine ->
                val result = engine.synthesize(tokens, output, "Junhao", 375, id)
                if (cancelled()) return
                callback.start(result.sampleRate, AudioFormat.ENCODING_PCM_16BIT, 1)
                FileInputStream(result.outputFile).use { stream ->
                    var skipped = 0L
                    while (skipped < 44L) {
                        val count = stream.skip(44L - skipped)
                        if (count <= 0L) error("Invalid WAV header")
                        skipped += count
                    }
                    val chunkSize = (callback.maxBufferSize.coerceAtLeast(2) / 2) * 2
                    val buffer = ByteArray(chunkSize)
                    while (!cancelled()) {
                        val count = stream.read(buffer)
                        if (count < 0) break
                        val even = count - count % 2
                        if (even > 0 && callback.audioAvailable(buffer, 0, even) != TextToSpeech.SUCCESS) return
                    }
                }
            }
            if (cancelled()) callback.error() else callback.done()
        } catch (_: Throwable) {
            if (!cancelled()) callback.error()
        } finally { output?.delete() }
    }
}
