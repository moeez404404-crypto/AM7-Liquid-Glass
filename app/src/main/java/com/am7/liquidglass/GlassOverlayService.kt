package com.am7.liquidglass

import android.app.Service
import android.content.Intent
import android.graphics.Color
import android.graphics.PixelFormat
import android.graphics.drawable.GradientDrawable
import android.os.IBinder
import android.provider.Settings
import android.view.Gravity
import android.view.WindowManager
import android.widget.LinearLayout
import android.widget.TextView

class GlassOverlayService : Service() {
    private var windowManager: WindowManager? = null
    private var panel: LinearLayout? = null
    private fun dp(v: Int) = (v * resources.displayMetrics.density).toInt()

    override fun onCreate() {
        super.onCreate()
        if (!Settings.canDrawOverlays(this)) { stopSelf(); return }
        windowManager = getSystemService(WINDOW_SERVICE) as WindowManager
        val card = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(22), dp(22), dp(22), dp(18))
            background = GradientDrawable().apply {
                setColor(0xEE202635.toInt())
                cornerRadius = dp(30).toFloat()
                setStroke(dp(1), 0x557F91B5)
            }
        }
        val heading = TextView(this).apply {
            text = "AM7  •  CONTROL CENTER"
            textSize = 17f
            setTextColor(Color.WHITE)
        }
        card.addView(heading)
        val info = TextView(this).apply {
            text = "Liquid Glass preview\n\nWi-Fi and Bluetooth controls are opened through Android settings. Protected system toggles cannot be changed directly by a normal app."
            textSize = 14f
            setTextColor(0xFFE0E5F0.toInt())
            setPadding(0, dp(16), 0, dp(12))
        }
        card.addView(info)
        val settings = TextView(this).apply {
            text = "OPEN INTERNET SETTINGS"
            textSize = 12f
            setTextColor(0xFFB8D7FF.toInt())
            setPadding(0, dp(12), 0, dp(12))
            setOnClickListener { startActivity(Intent(android.provider.Settings.Panel.ACTION_INTERNET_CONNECTIVITY).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
        }
        card.addView(settings)
        val close = TextView(this).apply {
            text = "CLOSE PANEL"
            textSize = 12f
            setTextColor(0xFFFFC4C4.toInt())
            setPadding(0, dp(8), 0, dp(4))
            setOnClickListener { stopSelf() }
        }
        card.addView(close)
        panel = card
        val params = WindowManager.LayoutParams(
            dp(330), WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
            PixelFormat.TRANSLUCENT
        ).apply { gravity = Gravity.TOP or Gravity.CENTER_HORIZONTAL; y = dp(48) }
        windowManager?.addView(card, params)
    }

    override fun onDestroy() {
        panel?.let { runCatching { windowManager?.removeView(it) } }
        panel = null
        super.onDestroy()
    }
    override fun onBind(intent: Intent?): IBinder? = null
}
