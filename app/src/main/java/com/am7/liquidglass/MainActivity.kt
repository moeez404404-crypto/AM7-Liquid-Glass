package com.am7.liquidglass

import android.app.Activity
import android.content.Intent
import android.graphics.Color
import android.net.Uri
import android.os.Bundle
import android.provider.Settings
import android.view.Gravity
import android.widget.Button
import android.widget.LinearLayout
import android.widget.TextView

class MainActivity : Activity() {
    private fun dp(v: Int) = (v * resources.displayMetrics.density).toInt()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.statusBarColor = Color.rgb(10, 12, 20)
        window.navigationBarColor = Color.rgb(10, 12, 20)

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_HORIZONTAL
            setPadding(dp(24), dp(44), dp(24), dp(24))
            setBackgroundColor(Color.rgb(10, 12, 20))
        }
        val title = TextView(this).apply {
            text = "AM7  /  LIQUID GLASS"
            textSize = 25f
            setTextColor(Color.WHITE)
            gravity = Gravity.CENTER
        }
        val subtitle = TextView(this).apply {
            text = "A glass-inspired control panel for Android"
            textSize = 14f
            setTextColor(0xFFB8C0D4.toInt())
            gravity = Gravity.CENTER
            setPadding(0, dp(12), 0, dp(30))
        }
        root.addView(title)
        root.addView(subtitle)
        root.addView(actionButton("Grant overlay permission") {
            startActivity(Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:$packageName")))
        })
        root.addView(actionButton("Enable notification access") {
            startActivity(Intent("android.settings.ACTION_NOTIFICATION_LISTENER_SETTINGS"))
        })
        root.addView(actionButton("Launch Liquid Glass panel") {
            if (Settings.canDrawOverlays(this)) {
                startService(Intent(this, GlassOverlayService::class.java))
            } else {
                startActivity(Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:$packageName")))
            }
        })
        val note = TextView(this).apply {
            text = "Android keeps parts of System UI protected. This app provides an overlay panel and notification access only after you grant permission; it does not replace the system shade."
            textSize = 12f
            setTextColor(0xFF8D96AA.toInt())
            setPadding(0, dp(28), 0, 0)
        }
        root.addView(note)
        setContentView(root)
    }

    private fun actionButton(label: String, action: () -> Unit) = Button(this).apply {
        text = label
        isAllCaps = false
        setOnClickListener { action() }
        layoutParams = LinearLayout.LayoutParams(-1, dp(54)).apply { bottomMargin = dp(12) }
    }
}
