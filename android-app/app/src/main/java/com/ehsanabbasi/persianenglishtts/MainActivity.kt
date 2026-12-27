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
        }
        layout.addView(title, matchWrap())
        layout.addView(status, matchWrap())
        layout.addView(actionButton("دریافت صدای واحد فارسی و انگلیسی") { downloadBoth() }, matchWrap())
        layout.addView(actionButton("باز کردن تنظیمات خروجی تبدیل نوشتار به گفتار") {
            startActivity(Intent(Settings.ACTION_TEXT_TO_SPEECH_SETTINGS))
        }, matchWrap())
        layout.addView(actionButton("راهنمای تنظیم موتور") {
            status.text = "پس از دریافت صدای واحد، وارد تنظیمات خروجی تبدیل نوشتار به گفتار شو و «موتور گفتار فارسی و انگلیسی» را انتخاب کن. این موتور برای هر دو زبان از صدای رضا ابراهیم استفاده می‌کند."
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
        worker.execute {
            try {
                PiperModelManager.install(this, "fa") { message ->
                    runOnUiThread { status.text = "بخش فارسی صدای واحد: $message" }
                }
                PiperModelManager.install(this, "en") { message ->
                    runOnUiThread { status.text = "بخش انگلیسی همان صدا: $message" }
                }
                runOnUiThread { status.text = modelStatus() }
            } catch (error: Throwable) {
                runOnUiThread {
                    status.text = "خطا در دریافت صدای واحد: ${error.message ?: "نامشخص"}"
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
