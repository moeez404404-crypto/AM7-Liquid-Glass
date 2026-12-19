package com.am7.liquidglass

import android.app.Activity
import android.content.Intent
import android.graphics.Color
import android.graphics.Typeface
import android.net.Uri
import android.os.Bundle
import android.provider.Settings
import android.view.Gravity
import android.view.View
import android.widget.*

class MainActivity : Activity() {
    private val bg = 0xFF090A0D.toInt()
    private val card = 0xFF20232A.toInt()
    private val muted = 0xFFB5BBC6.toInt()
    private fun dp(v: Int) = (v * resources.displayMetrics.density).toInt()

    private fun text(value: String, size: Float, color: Int = Color.WHITE, bold: Boolean = false) =
        TextView(this).apply {
            text = value; textSize = size; setTextColor(color)
            if (bold) typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
            includeFontPadding = false
        }

    private fun cardBackground() = android.graphics.drawable.GradientDrawable().apply {
        setColor(card); cornerRadius = dp(24).toFloat()
        setStroke(dp(1), 0x35FFFFFF)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.statusBarColor = bg
        window.navigationBarColor = bg
        render()
    }

    private fun render() {
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(20), dp(28), dp(20), dp(18))
            setBackgroundColor(bg)
        }
        val scroll = ScrollView(this)
        val body = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        body.addView(text("FLUX", 34f, Color.WHITE, true))
        body.addView(text("Redefine Your Interface.", 14f, muted).apply {
            setPadding(0, dp(5), 0, dp(24))
        })

        val hero = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(20), dp(20), dp(20), dp(20))
            background = cardBackground()
        }
        hero.addView(text("LIQUID GLASS EXPERIENCE", 10f, 0xFFE0E4EB.toInt(), true))
        hero.addView(text("Your controls.\nA softer surface.", 27f, Color.WHITE, true).apply {
            setPadding(0, dp(12), 0, dp(9))
        })
        hero.addView(text("A custom Control Center and notification shade inspired by iOS, built as an Android overlay.", 13f, muted))
        body.addView(hero, LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = dp(20) })

        body.addView(section("QUICK ACCESS"))
        body.addView(action("Control Center", "Open quick settings, media panel and sliders") {
            launchOverlay("control")
        })
        body.addView(action("Notification Center", "Open the custom notification shade") {
            launchOverlay("notifications")
        })

        body.addView(section("PERSONALIZE"))
        body.addView(action("Choose notification wallpaper", "Use an image behind the glass shade") {
            val picker = Intent(Intent.ACTION_OPEN_DOCUMENT).setType("image/*")
                .addCategory(Intent.CATEGORY_OPENABLE)
            startActivityForResult(picker, 44)
        })
        body.addView(action("Background blur", "Choose live blur or a frosted fallback") {
            val options = arrayOf("Live blur", "Frosted fallback")
            val current = getSharedPreferences("am7", 0).getString("blur_mode", "live")
            android.app.AlertDialog.Builder(this)
                .setTitle("Background effect")
                .setSingleChoiceItems(options, if (current == "frosted") 1 else 0) { dialog, which ->
                    getSharedPreferences("am7", 0).edit()
                        .putString("blur_mode", if (which == 0) "live" else "frosted").apply()
                    dialog.dismiss()
                }.setNegativeButton("Close", null).show()
        })

        body.addView(section("PERMISSIONS"))
        body.addView(action("Display over other apps", "Required to show the custom panels") {
            startActivity(Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:$packageName")))
        })
        body.addView(action("Notification access", "Allow FLUX to display incoming notifications") {
            startActivity(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS))
        })
        body.addView(action("Modify system settings", "Required for the brightness slider") {
            startActivity(Intent(Settings.ACTION_MANAGE_WRITE_SETTINGS, Uri.parse("package:$packageName")))
        })

        body.addView(section("ANDROID LIMITATIONS"))
        body.addView(text(
            "FLUX draws its own panels; it does not replace Android SystemUI or intercept the system swipe gestures. Android restricts direct control of protected toggles, so some tiles open the matching system panel. Live blur depends on Android 12+ and device compositor support. Shizuku alone cannot guarantee SystemUI replacement.",
            11f, muted
        ).apply { setPadding(dp(4), dp(4), dp(4), dp(18)) })

        scroll.addView(body)
        root.addView(scroll, LinearLayout.LayoutParams(-1, 0, 1f))
        root.addView(text("FLUX  •  REDEFINE YOUR INTERFACE", 10f, 0xFF77808E.toInt()).apply {
            gravity = Gravity.CENTER; setPadding(0, dp(15), 0, 0)
        })
        setContentView(root)
    }

    private fun section(value: String) = text(value, 10f, 0xFF8F9AA9.toInt(), true).apply {
        letterSpacing = 0.12f; setPadding(dp(4), dp(18), 0, dp(9))
    }

    private fun action(title: String, description: String, click: () -> Unit): View {
        val box = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(16), dp(15), dp(16), dp(15))
            background = cardBackground()
            isClickable = true; isFocusable = true
            setOnClickListener { click() }
        }
        box.addView(text(title, 15f, Color.WHITE, true))
        box.addView(text(description, 11f, muted).apply { setPadding(0, dp(5), 0, 0) })
        return box.apply {
            layoutParams = LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = dp(9) }
        }
    }

    private fun launchOverlay(which: String) {
        if (!Settings.canDrawOverlays(this)) {
            startActivity(Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:$packageName")))
            return
        }
        startService(Intent(this, GlassOverlayService::class.java).putExtra("mode", which))
    }

    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (requestCode == 44 && resultCode == RESULT_OK && data?.data != null) {
            val uri = data.data!!
            runCatching { contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION) }
            getSharedPreferences("am7", 0).edit().putString("wallpaper", uri.toString()).apply()
            Toast.makeText(this, "Wallpaper saved", Toast.LENGTH_SHORT).show()
        }
    }
}
