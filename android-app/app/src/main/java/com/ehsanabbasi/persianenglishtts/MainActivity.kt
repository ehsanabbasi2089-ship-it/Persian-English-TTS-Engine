package com.ehsanabbasi.persianenglishtts

import android.app.Activity
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import android.os.Bundle
import android.provider.Settings
import android.content.Intent
import android.text.InputType
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.Button
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.TextView
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicLong

class MainActivity : Activity() {
    private val worker = Executors.newSingleThreadExecutor()
    private val generation = AtomicLong(0L)
    @Volatile private var activeTrack: AudioTrack? = null
    private lateinit var status: TextView
    private lateinit var textInput: EditText

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val layout = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_HORIZONTAL
            setPadding(32, 32, 32, 32)
            contentDescription = "تنظیم و آزمایش موتور گفتار فارسی و انگلیسی"
        }
        val title = TextView(this).apply {
            text = "آواخوان؛ موتور گفتار فارسی و انگلیسی"
            textSize = 23f
            gravity = Gravity.CENTER
            contentDescription = text
        }
        status = TextView(this).apply {
            textSize = 17f
            text = "موتور MOSS به‌صورت آفلاین آماده‌سازی می‌شود. اولین اجرا ممکن است کمی طول بکشد."
            setPadding(0, 24, 0, 24)
            accessibilityLiveRegion = View.ACCESSIBILITY_LIVE_REGION_NONE
        }
        val inputLabel = TextView(this).apply {
            text = "متن برای تبدیل به گفتار"
            textSize = 17f
        }
        textInput = EditText(this).apply {
            hint = "متن فارسی و انگلیسی را وارد کن"
            minLines = 3
            maxLines = 7
            gravity = Gravity.TOP or Gravity.START
            inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_MULTI_LINE
            contentDescription = "متن فارسی و انگلیسی برای خواندن با موتور MOSS"
        }

        layout.addView(title, matchWrap())
        layout.addView(status, matchWrap())
        layout.addView(inputLabel, matchWrap())
        layout.addView(textInput, matchWrap())
        layout.addView(actionButton("آزمایش صدای آفلاین MOSS") { readText() }, matchWrap())
        layout.addView(actionButton("توقف صدا") { stopPlayback() }, matchWrap())
        layout.addView(actionButton("باز کردن تنظیمات تبدیل نوشتار به گفتار") {
            startActivity(Intent(Settings.ACTION_TEXT_TO_SPEECH_SETTINGS))
        }, matchWrap())
        layout.addView(actionButton("راهنمای انتخاب موتور در اندروید") {
            updateStatus("در تنظیمات گوشی وارد مدیریت عمومی، سپس تبدیل نوشتار به گفتار شو و آواخوان را به‌عنوان موتور ترجیحی انتخاب کن. نام مسیر در نسخه‌های مختلف سامسونگ ممکن است کمی متفاوت باشد.")
        }, matchWrap())
        setContentView(layout)
    }

    private fun readText() {
        val value = textInput.text?.toString()?.trim().orEmpty()
        if (value.isEmpty()) {
            updateStatus("ابتدا متن فارسی یا انگلیسی وارد کن.")
            return
        }
        if (value.length > 1200) {
            updateStatus("برای آزمایش اولیه، متن کوتاه‌تری وارد کن. خواندن متن‌های طولانی از طریق سرویس TTS انجام می‌شود.")
            return
        }
        stopPlayback()
        val requestId = generation.incrementAndGet()
        updateStatus("در حال تولید صدا با مدل MOSS روی گوشی؛ بدون اینترنت…")
        worker.execute {
            try {
                val (sampleRate, samples) = MossRuntime.synthesize(
                    applicationContext,
                    value,
                    maxFrames = 375
                )
                if (generation.get() != requestId) return@execute
                if (samples.isEmpty() || sampleRate <= 0) {
                    throw IllegalStateException("مدل خروجی صوتی معتبری تولید نکرد.")
                }
                playPcm16(samples, sampleRate, requestId)
                if (generation.get() == requestId) {
                    runOnUiThread { updateStatus("آزمایش صوتی تمام شد. موتور MOSS صدا را به‌صورت محلی تولید کرد.") }
                }
            } catch (error: Throwable) {
                if (generation.get() == requestId) {
                    val message = error.message ?: error.javaClass.simpleName
                    runOnUiThread { updateStatus("خطا در اجرای مدل MOSS: $message") }
                }
            }
        }
    }

    private fun playPcm16(samples: FloatArray, sampleRate: Int, requestId: Long) {
        val bytes = ByteArray(samples.size * 2)
        for (i in samples.indices) {
            val value = (samples[i].coerceIn(-1f, 1f) * 32767f).toInt()
            bytes[i * 2] = value.toByte()
            bytes[i * 2 + 1] = (value shr 8).toByte()
        }
        val minBuffer = AudioTrack.getMinBufferSize(
            sampleRate,
            AudioFormat.CHANNEL_OUT_MONO,
            AudioFormat.ENCODING_PCM_16BIT
        ).coerceAtLeast(8192)
        val track = AudioTrack.Builder()
            .setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_ASSISTANCE_ACCESSIBILITY)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                    .build()
            )
            .setAudioFormat(
                AudioFormat.Builder()
                    .setSampleRate(sampleRate)
                    .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                    .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                    .build()
            )
            .setBufferSizeInBytes(minBuffer)
            .setTransferMode(AudioTrack.MODE_STREAM)
            .build()
        activeTrack = track
        try {
            track.play()
            var offset = 0
            while (offset < bytes.size && generation.get() == requestId) {
                val count = minOf(16 * 1024, bytes.size - offset)
                val written = track.write(bytes, offset, count, AudioTrack.WRITE_BLOCKING)
                if (written < 0) throw IllegalStateException("پخش صدا با خطای AudioTrack متوقف شد: $written")
                if (written == 0) continue
                offset += written
            }
            if (generation.get() == requestId) {
                while (generation.get() == requestId && track.playState == AudioTrack.PLAYSTATE_PLAYING && track.playbackHeadPosition.toLong() < samples.size) {
                    Thread.sleep(25)
                }
            }
        } finally {
            try { track.pause() } catch (_: Throwable) {}
            try { track.flush() } catch (_: Throwable) {}
            track.release()
            if (activeTrack === track) activeTrack = null
        }
    }

    private fun stopPlayback() {
        generation.incrementAndGet()
        val track = activeTrack
        try { track?.pause() } catch (_: Throwable) {}
        try { track?.flush() } catch (_: Throwable) {}
        try { track?.stop() } catch (_: Throwable) {}
    }

    private fun updateStatus(message: String) {
        status.text = message
    }

    private fun actionButton(label: String, action: () -> Unit) =
        Button(this).apply {
            text = label
            textSize = 16f
            isAllCaps = false
            contentDescription = label
            setOnClickListener { action() }
        }

    private fun matchWrap() = LinearLayout.LayoutParams(
        ViewGroup.LayoutParams.MATCH_PARENT,
        ViewGroup.LayoutParams.WRAP_CONTENT
    ).apply { bottomMargin = 18 }

    override fun onDestroy() {
        stopPlayback()
        worker.shutdownNow()
        super.onDestroy()
    }
}
