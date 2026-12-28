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
            accessibilityLiveRegion = View.ACCESSIBILITY_LIVE_REGION_NONE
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
        layout.addView(actionButton("آماده‌سازی موتور آفلاین MOSS") { prepareVoice() }, matchWrap())
        layout.addView(actionButton("باز کردن تنظیمات اندروید") {
            startActivity(Intent(Settings.ACTION_SETTINGS))
        }, matchWrap())
        layout.addView(actionButton("راهنمای تنظیم موتور") {
            updateStatus("در تنظیمات اندروید وارد بخش مدیریت عمومی و سپس تبدیل نوشتار به گفتار شو و موتور گفتار فارسی و انگلیسی را انتخاب کن. مسیر دقیق ممکن است در نسخه‌های مختلف سامسونگ کمی متفاوت باشد. یک مدل و یک هویت صوتی برای هر دو زبان استفاده می‌شود.")
        }, matchWrap())
        setContentView(layout)
        speech = TextToSpeech(this, TextToSpeech.OnInitListener { result ->
            runOnUiThread {
                speechReady = result == TextToSpeech.SUCCESS
                if (speechReady) speech?.language = Locale.forLanguageTag("fa-IR")
            }
        }, packageName)
        prepareVoice()
    }
    private fun readSample() {
        val value = textInput.text?.toString()?.trim().orEmpty()
        if (value.isEmpty()) { updateStatus("ابتدا متن فارسی یا انگلیسی را وارد کن."); return }
        if (!MossModelManager.isInstalled(this)) {
            updateStatus("مدل‌های آفلاین هنوز آماده نشده‌اند. کمی صبر کن و دوباره تلاش کن."); return
        }
        val engine = speech
        if (!speechReady || engine == null) { updateStatus("موتور گفتار در حال آماده‌سازی است."); return }
        engine.setLanguage(Locale.forLanguageTag("fa-IR"))
        engine.setSpeechRate(1.0f)
        if (engine.speak(value, TextToSpeech.QUEUE_FLUSH, null, "avakhan-preview") == TextToSpeech.ERROR) {
            updateStatus("خواندن متن شروع نشد. موتور را در تنظیمات تبدیل نوشتار به گفتار انتخاب کن.")
        } else updateStatus("متن برای خواندن به موتور MOSS ارسال شد.")
    }
    private fun updateStatus(message: String) { status.text = message }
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
        updateStatus("در حال آماده‌سازی مدل‌های MOSS که داخل APK قرار گرفته‌اند…")
        worker.execute {
            try {
                MossModelManager.ensureInstalled(this) { message ->
                    runOnUiThread { updateStatus(message) }
                }
                runOnUiThread { updateStatus(modelStatus() + "\nمی‌توانی متن را آزمایش کنی.") }
            } catch (error: Throwable) {
                runOnUiThread { updateStatus("آماده‌سازی مدل ناموفق بود: " + (error.message ?: "خطای نامشخص")) }
            }
        }
    }
    private fun modelStatus(): String =
        "موتور گفتار MOSS\nوضعیت مدل‌های فارسی و انگلیسی: " +
            if (MossModelManager.isInstalled(this)) "آماده" else "در انتظار آماده‌سازی"
    override fun onDestroy() {
        speech?.stop()
        speech?.shutdown()
        worker.shutdown()
        super.onDestroy()
    }
}
