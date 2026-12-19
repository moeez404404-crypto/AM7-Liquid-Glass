package com.am7.liquidglass

import android.app.Service
import android.content.Intent
import android.graphics.Color
import android.graphics.PixelFormat
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.media.AudioManager
import android.os.Build
import android.os.IBinder
import android.provider.Settings
import android.view.Gravity
import android.view.View
import android.view.WindowManager
import android.widget.*
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class GlassOverlayService : Service() {
    private var wm: WindowManager? = null
    private var overlay: View? = null
    private var currentMode: String = "control"
    private val ink = 0xFFF8FAFF.toInt()
    private val muted = 0xFFC5D0E0.toInt()
    private fun dp(v: Int) = (v * resources.displayMetrics.density).toInt()

    private fun glass(radius: Int = 26, bright: Boolean = false): GradientDrawable =
        GradientDrawable(GradientDrawable.Orientation.TL_BR, if (bright)
            intArrayOf(0xAFFFFFFF.toInt(), 0x705C91C0, 0x50445F80)
        else intArrayOf(0xA83D536D.toInt(), 0x7840526B, 0x5B17283E)).apply {
            cornerRadius = dp(radius).toFloat()
            setStroke(dp(1), 0x70FFFFFF)
        }

    private fun txt(s: String, size: Float, color: Int = ink, bold: Boolean = false) =
        TextView(this).apply {
            text = s; textSize = size; setTextColor(color)
            if (bold) typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
            includeFontPadding = true
        }

    override fun onCreate() { super.onCreate(); wm = getSystemService(WINDOW_SERVICE) as WindowManager }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (!Settings.canDrawOverlays(this)) { stopSelf(); return START_NOT_STICKY }
        show(intent?.getStringExtra("mode") ?: "control")
        return START_NOT_STICKY
    }

    private fun show(mode: String) {
        currentMode = mode
        overlay?.let { runCatching { wm?.removeView(it) } }; overlay = null
        val shade = mode == "notifications"
        val root = FrameLayout(this).apply { setBackgroundColor(Color.TRANSPARENT) }
        val wallpaper = getSharedPreferences("am7", 0).getString("wallpaper", null)
        if (shade && wallpaper != null) runCatching {
            root.addView(ImageView(this).apply {
                setImageURI(android.net.Uri.parse(wallpaper)); scaleType = ImageView.ScaleType.CENTER_CROP
            }, FrameLayout.LayoutParams(-1, -1))
        }
        val blurMode = getSharedPreferences("am7", 0).getString("blur_mode", "live") ?: "live"
        root.addView(View(this).apply {
            setBackgroundColor(if (blurMode == "live") 0x18050A14 else 0xA8050A14.toInt())
        }, FrameLayout.LayoutParams(-1, -1))

        val panel = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(17), dp(if (shade) 22 else 19), dp(17), dp(18))
            background = glass(if (shade) 34 else 30)
            elevation = dp(22).toFloat()
            isClickable = true
        }
        buildBlurOptions(panel, blurMode)
        if (shade) buildShade(panel) else buildControl(panel)
        val scroll = ScrollView(this).apply {
            isFillViewport = false; clipToPadding = false
            setPadding(0, 0, 0, 0)
            addView(panel, FrameLayout.LayoutParams(-1, -2))
            setOnClickListener { stopSelf() }
        }
        val params = FrameLayout.LayoutParams(-1, if (shade) -1 else -2).apply {
            leftMargin = dp(10); rightMargin = dp(10)
            topMargin = if (shade) dp(10) else dp(42)
            bottomMargin = if (shade) dp(10) else dp(42)
            gravity = if (shade) Gravity.TOP else Gravity.BOTTOM
        }
        root.addView(scroll, params)
        val lp = WindowManager.LayoutParams(
            -1, -1, WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or WindowManager.LayoutParams.FLAG_DIM_BEHIND,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.CENTER_HORIZONTAL
            dimAmount = if (blurMode == "live") 0.02f else 0f
            if (blurMode == "live" && Build.VERSION.SDK_INT >= 31) {
                flags = flags or WindowManager.LayoutParams.FLAG_BLUR_BEHIND
                setBlurBehindRadius(dp(if (shade) 72 else 54))
            }
        }
        overlay = root
        wm?.addView(root, lp)
        root.alpha = 0f
        root.translationY = if (shade) -dp(26).toFloat() else dp(24).toFloat()
        root.animate().alpha(1f).translationY(0f).setDuration(260).start()
    }

    private fun buildBlurOptions(parent: LinearLayout, selected: String) {
        val wrap = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(11), dp(8), dp(11), dp(9))
            background = glass(19)
        }
        wrap.addView(txt("BACKGROUND EFFECT", 9f, muted, true))
        val row = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            setPadding(0, dp(6), 0, 0)
        }
        fun option(label: String, mode: String) = TextView(this).apply {
            text = label
            textSize = 11f
            gravity = Gravity.CENTER
            setTextColor(ink)
            setPadding(dp(9), dp(9), dp(9), dp(9))
            background = glass(15, selected == mode)
            layoutParams = LinearLayout.LayoutParams(0, -2, 1f).apply {
                setMargins(dp(3), 0, dp(3), 0)
            }
            setOnClickListener {
                getSharedPreferences("am7", 0).edit().putString("blur_mode", mode).apply()
                show(currentMode)
            }
        }
        row.addView(option("Live blur", "live"))
        row.addView(option("Frosted fallback", "frosted"))
        wrap.addView(row)
        parent.addView(wrap, LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = dp(10) })
    }

    private fun section(parent: LinearLayout, name: String) {
        parent.addView(txt(name.uppercase(Locale.getDefault()), 10f, muted, true).apply {
            setPadding(dp(4), dp(16), 0, dp(7)); letterSpacing = 0.13f
        })
    }

    private fun tile(name: String, symbol: String, active: Boolean = false): LinearLayout = LinearLayout(this).apply {
        orientation = LinearLayout.VERTICAL; gravity = Gravity.CENTER_VERTICAL
        setPadding(dp(14), dp(12), dp(9), dp(12))
        background = glass(22, active)
        addView(txt(symbol, 22f, ink, true))
        addView(txt(name, 12f, ink, true).apply { setPadding(0, dp(7), 0, 0) })
        setOnClickListener { openTile(name) }
    }

    private fun buildControl(root: LinearLayout) {
        val top = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL }
        top.addView(txt("Control Center", 24f, ink, true), LinearLayout.LayoutParams(0, -2, 1f))
        top.addView(txt("AM7  ◈", 11f, muted, true))
        root.addView(top)
        root.addView(txt(SimpleDateFormat("EEEE, d MMMM", Locale.getDefault()).format(Date()), 12f, muted).apply {
            setPadding(dp(2), dp(4), 0, dp(13))
        })
        val grid = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        listOf(listOf("Airplane mode" to "✈", "Bluetooth" to "ᛒ"), listOf("Internet" to "◉", "Do Not Disturb" to "◌")).forEach { pair ->
            val row = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
            pair.forEach { (name, symbol) -> row.addView(tile(name, symbol, name == "Internet"), LinearLayout.LayoutParams(0, dp(91), 1f).apply { setMargins(dp(4), dp(4), dp(4), dp(4)) }) }
            grid.addView(row)
        }
        root.addView(grid)
        val media = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(dp(15), dp(12), dp(15), dp(12)); background = glass(22) }
        media.addView(txt("NOW PLAYING", 10f, muted, true))
        media.addView(txt("Media controls", 14f, ink, true).apply { setPadding(0, dp(4), 0, dp(6)) })
        media.addView(txt("◁◁              ▶              ▷▷", 19f, ink).apply { gravity = Gravity.CENTER })
        root.addView(media, LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(9) })
        section(root, "Display & sound")
        root.addView(slider("Brightness", true))
        root.addView(slider("Volume", false))
    }

    private fun slider(title: String, brightness: Boolean): LinearLayout {
        val box = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(dp(14), dp(9), dp(14), dp(7)); background = glass(20) }
        box.addView(txt(title, 12f, ink, true))
        val seek = SeekBar(this).apply { max = 100 }
        if (brightness) {
            val current = runCatching { Settings.System.getInt(contentResolver, Settings.System.SCREEN_BRIGHTNESS) }.getOrDefault(128)
            seek.progress = current * 100 / 255
            seek.setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
                override fun onProgressChanged(b: SeekBar?, v: Int, user: Boolean) { if (user && Settings.System.canWrite(this@GlassOverlayService)) runCatching { Settings.System.putInt(contentResolver, Settings.System.SCREEN_BRIGHTNESS, v * 255 / 100) } }
                override fun onStartTrackingTouch(b: SeekBar?) {}
                override fun onStopTrackingTouch(b: SeekBar?) {}
            })
        } else {
            val audio = getSystemService(AUDIO_SERVICE) as AudioManager
            val max = audio.getStreamMaxVolume(AudioManager.STREAM_MUSIC).coerceAtLeast(1)
            seek.progress = audio.getStreamVolume(AudioManager.STREAM_MUSIC) * 100 / max
            seek.setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
                override fun onProgressChanged(b: SeekBar?, v: Int, user: Boolean) { if (user) audio.setStreamVolume(AudioManager.STREAM_MUSIC, v * max / 100, 0) }
                override fun onStartTrackingTouch(b: SeekBar?) {}
                override fun onStopTrackingTouch(b: SeekBar?) {}
            })
        }
        box.addView(seek)
        return box.apply { layoutParams = LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(7) } }
    }

    private fun openTile(name: String) {
        val action = when (name) {
            "Internet" -> Settings.Panel.ACTION_INTERNET_CONNECTIVITY
            "Bluetooth" -> Settings.ACTION_BLUETOOTH_SETTINGS
            "Do Not Disturb" -> Settings.ACTION_SOUND_SETTINGS
            "Airplane mode" -> Settings.ACTION_AIRPLANE_MODE_SETTINGS
            else -> Settings.ACTION_SETTINGS
        }
        runCatching { startActivity(Intent(action).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
    }

    private fun buildShade(root: LinearLayout) {
        val header = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL }
        header.addView(txt("Notification Center", 13f, ink, true), LinearLayout.LayoutParams(0, -2, 1f))
        header.addView(txt("Clear", 12f, 0xFFE4F0FF.toInt(), true).apply {
            setPadding(dp(12), dp(7), dp(12), dp(7)); background = glass(30)
            setOnClickListener { GlassNotificationListener.items.clear(); show("notifications") }
        })
        root.addView(header)
        root.addView(txt(SimpleDateFormat("EEEE, d MMMM", Locale.getDefault()).format(Date()), 14f, 0xFFE8EFFA.toInt(), true).apply {
            gravity = Gravity.CENTER; setPadding(0, dp(32), 0, 0)
        })
        root.addView(txt(SimpleDateFormat("H:mm", Locale.getDefault()).format(Date()), 70f, 0xFFFFFFFF.toInt()).apply {
            gravity = Gravity.CENTER; letterSpacing = -0.055f; setPadding(0, 0, 0, dp(18))
        })
        section(root, "Notifications")
        val notifications = GlassNotificationListener.items
        if (notifications.isEmpty()) {
            root.addView(txt("No Notifications", 14f, ink, true).apply {
                gravity = Gravity.CENTER; background = glass(24); setPadding(dp(18), dp(24), dp(18), dp(24))
            })
        } else notifications.take(20).forEachIndexed { index, item ->
            val card = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL; setPadding(dp(14), dp(12), dp(14), dp(12))
                background = glass(23, index == 0)
                elevation = dp(3).toFloat()
            }
            val row = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL }
            row.addView(TextView(this).apply {
                text = "●"; textSize = 15f; gravity = Gravity.CENTER; setTextColor(0xFFDCEBFF.toInt())
                background = GradientDrawable().apply { shape = GradientDrawable.OVAL; setColor(0x557FA7D5) }
            }, LinearLayout.LayoutParams(dp(28), dp(28)).apply { rightMargin = dp(9) })
            row.addView(txt(item.first, 13f, ink, true), LinearLayout.LayoutParams(0, -2, 1f))
            row.addView(txt("now", 10f, muted))
            card.addView(row)
            if (item.second.isNotBlank()) card.addView(txt(item.second, 12f, 0xFFF0F4FA.toInt()).apply { setPadding(dp(37), dp(5), 0, 0) })
            card.setOnTouchListener(object : View.OnTouchListener {
                private var downX = 0f
                override fun onTouch(v: View, e: android.view.MotionEvent): Boolean {
                    when (e.action) {
                        android.view.MotionEvent.ACTION_DOWN -> { downX = e.x; return true }
                        android.view.MotionEvent.ACTION_UP -> {
                            if (kotlin.math.abs(e.x - downX) > dp(65)) {
                                GlassNotificationListener.items.remove(item); root.removeView(card)
                            } else v.performClick()
                            return true
                        }
                    }
                    return true
                }
            })
            root.addView(card, LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = dp(8) })
        }
        root.addView(txt("Swipe a notification left or right to dismiss", 10f, muted).apply { gravity = Gravity.CENTER; setPadding(0, dp(8), 0, dp(6)) })
        val shortcuts = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER }
        listOf("Flashlight" to "☼", "Camera" to "◉").forEach { (name, symbol) ->
            shortcuts.addView(txt(symbol, 24f, ink).apply {
                gravity = Gravity.CENTER; background = glass(40)
                setOnClickListener { if (name == "Camera") runCatching { startActivity(Intent("android.media.action.IMAGE_CAPTURE").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) } }
            }, LinearLayout.LayoutParams(dp(58), dp(58)).apply { setMargins(dp(18), dp(17), dp(18), dp(4)) })
        }
        root.addView(shortcuts)
    }

    override fun onDestroy() { super.onDestroy(); overlay?.let { runCatching { wm?.removeView(it) } }; overlay = null }
    override fun onBind(intent: Intent?): IBinder? = null
}