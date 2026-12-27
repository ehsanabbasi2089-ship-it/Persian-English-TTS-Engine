package com.ehsanabbasi.persianenglishtts

import android.app.Activity
import android.content.Intent
import android.os.Bundle
import android.provider.Settings
import android.view.Gravity
import android.view.ViewGroup
import android.widget.Button
import android.widget.LinearLayout
import android.widget.TextView
import java.util.concurrent.Executors

class MainActivity : Activity() {
    private val worker = Executors.newSingleThreadExecutor()
    private lateinit var status: TextView

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val layout = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_HORIZONTAL
            setPadding(32, 32, 32, 32)
            contentDescription = "تنظیم موتور گفتار فارسی و انگلیسی"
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
        }
        layout.addView(title, matchWrap())
        layout.addView(status, matchWrap())
        layout.addView(actionButton("دریافت صدای واحد فارسی و انگلیسی") { downloadBoth() }, matchWrap())
        layout.addView(actionButton("باز کردن تنظیمات اندروید") {
            // The TTS settings action is not part of the public Android SDK.
            // Open the system Settings app instead of calling a missing SDK constant.
            startActivity(Intent(Settings.ACTION_SETTINGS))
        }, matchWrap())
        layout.addView(actionButton("راهنمای تنظیم موتور") {
            status.text = "پس از دریافت صدای واحد، در تنظیمات اندروید وارد بخش مدیریت عمومی، تبدیل نوشتار به گفتار شو و «موتور گفتار فارسی و انگلیسی» را انتخاب کن. نام مسیر ممکن است در نسخه‌های مختلف سامسونگ کمی متفاوت باشد. این موتور برای هر دو زبان از هویت صوتی رضا ابراهیم استفاده می‌کند."
            status.contentDescription = status.text
        }, matchWrap())
        setContentView(layout)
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

    private fun downloadBoth() {
        status.text = "دریافت صدای واحد فارسی و انگلیسی شروع شد. لطفاً تا پایان هر دو دریافت صبر کن."
        status.contentDescription = status.text
        worker.execute {
            try {
                PiperModelManager.install(this, "fa") { message ->
                    runOnUiThread {
                        status.text = "بخش فارسی صدای واحد: $message"
                        status.contentDescription = status.text
                    }
                }
                PiperModelManager.install(this, "en") { message ->
                    runOnUiThread {
                        status.text = "بخش انگلیسی همان صدا: $message"
                        status.contentDescription = status.text
                    }
                }
                runOnUiThread {
                    status.text = modelStatus()
                    status.contentDescription = status.text
                }
            } catch (error: Throwable) {
                runOnUiThread {
                    status.text = "خطا در دریافت صدای واحد: ${error.message ?: "نامشخص"}"
                    status.contentDescription = status.text
                }
            }
        }
    }

    private fun modelStatus(): String {
        val fa = if (PiperModelManager.isInstalled(this, "fa")) "آماده" else "دریافت نشده"
        val en = if (PiperModelManager.isInstalled(this, "en")) "آماده" else "دریافت نشده"
        return "وضعیت صدای واحد رضا ابراهیم\nبخش فارسی: $fa\nبخش انگلیسی: $en"
    }

    override fun onDestroy() {
        worker.shutdown()
        super.onDestroy()
    }
}
