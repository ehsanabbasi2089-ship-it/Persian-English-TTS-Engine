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
            text = "موتور گفتار فارسی و انگلیسی"
            textSize = 23f
            gravity = Gravity.CENTER
            contentDescription = text
        }
        status = TextView(this).apply {
            textSize = 18f
            text = modelStatus()
            setPadding(0, 24, 0, 24)
            contentDescription = text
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
        layout.addView(actionButton("آماده‌سازی صدای داخلی فارسی و انگلیسی") { prepareVoice() }, matchWrap())
        layout.addView(actionButton("باز کردن تنظیمات اندروید") {
            startActivity(Intent(Settings.ACTION_SETTINGS))
        }, matchWrap())
        layout.addView(actionButton("راهنمای تنظیم موتور") {
            updateStatus("پس از آماده‌سازی خودکار صدا، در تنظیمات اندروید وارد بخش مدیریت عمومی، تبدیل نوشتار به گفتار شو و «موتور گفتار فارسی و انگلیسی» را انتخاب کن. نام مسیر ممکن است در نسخه‌های مختلف سامسونگ کمی متفاوت باشد. یک مدل و یک گوینده برای هر دو زبان استفاده می‌شود.")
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
                    updateStatus(modelStatus() + "\nموتور آزمایشی آماده است.")
                } else {
                    updateStatus("موتور آزمایشی هنوز آماده نیست. وضعیت صدای داخلی را بررسی کن.")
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
        if (!PiperModelManager.isInstalled(this, "fa")) {
            updateStatus("صدای داخلی هنوز در حال آماده‌سازی است. کمی صبر کن و دوباره بخوان.")
            return
        }
        val engine = speech
        if (!speechReady || engine == null) {
            updateStatus("موتور گفتار در حال آماده‌سازی است. کمی بعد دوباره تلاش کن.")
            return
        }
        val languageResult = engine.setLanguage(Locale.forLanguageTag("fa-IR"))
        if (languageResult == TextToSpeech.LANG_MISSING_DATA ||
            languageResult == TextToSpeech.LANG_NOT_SUPPORTED
        ) {
            updateStatus("موتور فارسی در دسترس نیست.")
            return
        }
        engine.setSpeechRate(1.0f)
        val result = engine.speak(value, TextToSpeech.QUEUE_FLUSH, null, "avakhan-preview")
        if (result == TextToSpeech.ERROR) {
            updateStatus("خواندن متن شروع نشد. موتور را در تنظیمات تبدیل نوشتار به گفتار انتخاب کن.")
        } else {
            updateStatus("متن برای خواندن ارسال شد:\n" + value)
        }
    }

    private fun updateStatus(message: String) {
        status.text = message
        status.contentDescription = message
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
        updateStatus("صدای فارسی و انگلیسی داخل برنامه قرار دارد؛ در حال آماده‌سازی برای استفاده…")
        worker.execute {
            try {
                PiperModelManager.install(this, "fa") { message ->
                    runOnUiThread { updateStatus(message) }
                }
                runOnUiThread { updateStatus(modelStatus() + "\nمی‌توانی متن را آزمایش کنی.") }
            } catch (error: Throwable) {
                runOnUiThread {
                    updateStatus("آماده‌سازی صدای داخلی ناموفق بود: " + (error.message ?: "خطای نامشخص"))
                }
            }
        }
    }

    private fun modelStatus(): String {
        val installed = PiperModelManager.isInstalled(this, "fa")
        val state = if (installed) "آماده" else "در حال آماده‌سازی"
        return "وضعیت صدای واحد رضا ابراهیم\nفارسی و انگلیسی: " + state
    }

    override fun onDestroy() {
        speech?.stop()
        speech?.shutdown()
        worker.shutdown()
        super.onDestroy()
    }
}
