package com.ehsanabbasi.persianenglishtts

import android.app.Activity
import android.content.Intent
import android.os.Bundle
import android.provider.Settings
import android.speech.tts.TextToSpeech
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.text.InputType
import android.widget.Button
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.TextView
import java.util.Locale
import java.util.concurrent.Executors

class MainActivity : Activity() {
    private val worker = Executors.newSingleThreadExecutor()
    private lateinit var status: TextView
    private lateinit var textInput: EditText
    private var speech: TextToSpeech? = null
    @Volatile private var speechReady = false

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
            textSize = 18f
            text = "مدل صوتیِ داخلی آماده‌سازی می‌شود"
            setPadding(0, 24, 0, 24)
            accessibilityLiveRegion = View.ACCESSIBILITY_LIVE_REGION_POLITE
        }
        val inputLabel = TextView(this).apply {
            text = "متن برای تبدیل به گفتار"
            textSize = 17f
            contentDescription = text
        }
        textInput = EditText(this).apply {
            hint = "متن فارسی و انگلیسی را اینجا وارد کن"
            minLines = 3
            maxLines = 6
            gravity = Gravity.TOP or Gravity.START
            inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_MULTI_LINE
            contentDescription = "متن فارسی و انگلیسی برای خواندن"
        }

        layout.addView(title, matchWrap())
        layout.addView(status, matchWrap())
        layout.addView(inputLabel, matchWrap())
        layout.addView(textInput, matchWrap())
        layout.addView(actionButton("خواندن متن آزمایشی") { readSample() }, matchWrap())
        layout.addView(actionButton("آماده‌سازی موتور MOSS") { prepareVoice() }, matchWrap())
        layout.addView(actionButton("باز کردن تنظیمات تبدیل نوشتار به گفتار") {
            startActivity(Intent(Settings.ACTION_TEXT_TO_SPEECH_SETTINGS))
        }, matchWrap())
        layout.addView(actionButton("راهنمای تنظیم موتور") {
            updateStatus("مدل صوتی همراه برنامه نصب شده و برای آماده‌سازی و خواندن متن نیازی به اینترنت نیست. در تنظیمات تبدیل نوشتار به گفتار، «آواخوان» را انتخاب کن. فارسی و انگلیسی از یک صدای مشترک استفاده می‌کنند.")
        }, matchWrap())
        setContentView(layout)
        initializeSpeech()
        prepareVoice()
    }

    private fun initializeSpeech() {
        speech = TextToSpeech(this, TextToSpeech.OnInitListener { result ->
            runOnUiThread {
                speechReady = result == TextToSpeech.SUCCESS
                if (speechReady) {
                    speech?.language = Locale.forLanguageTag("fa-IR")
                    updateStatus(if (MossRuntime.isPrepared()) "مدل MOSS آماده است." else "در حال آماده‌سازی مدل داخلی MOSS…")
                } else {
                    updateStatus("سرویس TTS هنوز آماده نیست. بعد از آماده‌سازی، موتور را در تنظیمات انتخاب کن.")
                }
            }
        }, packageName)
    }

    private fun readSample() {
        val value = textInput.text?.toString()?.trim().orEmpty()
        if (value.isEmpty()) {
            updateStatus("ابتدا متن فارسی یا انگلیسی را وارد کن.")
            return
        }
        val engine = speech
        if (!MossRuntime.isPrepared()) {
            updateStatus("مدل داخلی MOSS هنوز آماده نیست. کمی صبر کن تا آماده‌سازی تمام شود.")
            return
        }
        if (!speechReady || engine == null) {
            updateStatus("سرویس گفتار در حال آماده‌سازی است. کمی بعد دوباره تلاش کن.")
            return
        }
        val hasPersian = value.any { it in '\\u0600'..'\\u06FF' }
        engine.setLanguage(Locale.forLanguageTag(if (hasPersian) "fa-IR" else "en-US"))
        engine.setSpeechRate(1.0f)
        val result = engine.speak(value, TextToSpeech.QUEUE_FLUSH, null, "avakhan-preview")
        if (result == TextToSpeech.ERROR) {
            updateStatus("خواندن متن شروع نشد. آواخوان را در تنظیمات تبدیل نوشتار به گفتار انتخاب کن.")
        } else {
            updateStatus("متن برای خواندن به موتور MOSS ارسال شد.")
        }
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
        ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT
    ).apply { bottomMargin = 18 }

    private fun prepareVoice() {
        updateStatus("در حال آماده‌سازی مدل صوتیِ همراه برنامه؛ این مرحله بدون اینترنت انجام می‌شود…")
        worker.execute {
            try {
                MossRuntime.prepare(this) { message ->
                    runOnUiThread { updateStatus(message) }
                }
                runOnUiThread {
                    updateStatus("مدل داخلی MOSS آماده است. اینترنت لازم نیست؛ حالا متن فارسی یا انگلیسی را آزمایش کن.")
                }
            } catch (error: Throwable) {
                runOnUiThread {
                    updateStatus("آماده‌سازی MOSS ناموفق بود: " + (error.message ?: "خطای نامشخص"))
                }
            }
        }
    }

    override fun onDestroy() {
        speech?.stop()
        speech?.shutdown()
        worker.shutdown()
        super.onDestroy()
    }
}
