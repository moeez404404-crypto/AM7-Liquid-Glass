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
    private val ink = 0xFFF5F8FF.toInt()
    private val muted = 0xFFB9C7DA.toInt()
    private fun dp(v: Int) = (v * resources.displayMetrics.density).toInt()
    private fun glass(color: Int = 0xC91C2A40.toInt(), radius: Int = 27) =
        GradientDrawable().apply { setColor(color); cornerRadius = dp(radius).toFloat(); setStroke(dp(1), 0x668FAACB.toInt()) }
    private fun txt(s: String, size: Float, color: Int = ink, bold: Boolean = false) =
        TextView(this).apply { text = s; textSize = size; setTextColor(color); if (bold) typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL) }
    override fun onCreate() { super.onCreate(); wm = getSystemService(WINDOW_SERVICE) as WindowManager }
    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (!Settings.canDrawOverlays(this)) { stopSelf(); return START_NOT_STICKY }
        show(intent?.getStringExtra("mode") ?: "control")
        return START_NOT_STICKY
    }
    private fun show(mode: String) {
        overlay?.let { runCatching { wm?.removeView(it) } }; overlay = null
        val root = FrameLayout(this)
        val wallpaper = getSharedPreferences("am7", 0).getString("wallpaper", null)
        if (mode == "notifications" && wallpaper != null) runCatching {
            val image = ImageView(this).apply {
                setImageURI(android.net.Uri.parse(wallpaper)); scaleType = ImageView.ScaleType.CENTER_CROP
            }
            root.addView(image, FrameLayout.LayoutParams(-1, -1))
        }
        root.addView(View(this).apply { setBackgroundColor(if (mode == "notifications") 0x65050A14.toInt() else 0x4A050A14.toInt()) },
            FrameLayout.LayoutParams(-1, -1))
        root.setOnClickListener { stopSelf() }
        val scroll = ScrollView(this).apply { isFillViewport = true; clipToPadding = false }
        val content = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(18), dp(if (mode == "notifications") 42 else 30), dp(18), dp(28))
            isClickable = true
            background = glass(if (mode == "notifications") 0x8E17263A.toInt() else 0xB51A293E.toInt(), 32)
            elevation = dp(18).toFloat()
        }
        val close = txt("×", 30f, 0xFFE4F0FF.toInt()).apply {
            gravity = Gravity.CENTER
            setOnClickListener { stopSelf() }
            background = glass(0x552B3D55.toInt(), 30)
        }
        if (mode == "notifications") buildShade(content) else buildControl(content)
        scroll.addView(content)
        val panelParams = FrameLayout.LayoutParams(-1, -1).apply {
            setMargins(dp(9), dp(9), dp(9), dp(9))
        }
        root.addView(scroll, panelParams)
        val params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.MATCH_PARENT, WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or WindowManager.LayoutParams.FLAG_DIM_BEHIND,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.CENTER_HORIZONTAL
            dimAmount = 0.12f
            if (Build.VERSION.SDK_INT >= 31) {
                flags = flags or WindowManager.LayoutParams.FLAG_BLUR_BEHIND
                setBlurBehindRadius(dp(42))
            }
        }
        overlay = root
        wm?.addView(root, params)
        root.alpha = 0f
        root.translationY = -dp(18).toFloat()
        root.animate().alpha(1f).translationY(0f).setDuration(220).start()
    }
    private fun section(parent: LinearLayout, name: String) {
        parent.addView(txt(name.uppercase(Locale.getDefault()), 10f, 0xFFB9CDE6.toInt(), true).apply {
            setPadding(dp(4), dp(19), 0, dp(8)); letterSpacing = 0.12f
        })
    }
    private fun buildControl(root: LinearLayout) {
        val top = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL }
        top.addView(txt("Control Center", 25f, ink, true), LinearLayout.LayoutParams(0, -2, 1f))
        top.addView(txt("●  AM7", 11f, 0xFFBFD9F5.toInt(), true))
        root.addView(top)
        root.addView(txt(SimpleDateFormat("EEEE, d MMMM", Locale.getDefault()).format(Date()), 12f, muted).apply {
            setPadding(dp(2), dp(5), 0, dp(17))
        })
        val grid = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        val rows = listOf(listOf("Airplane mode", "Bluetooth"), listOf("Internet", "Do Not Disturb"))
        rows.forEach { pair ->
            val row = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
            pair.forEachIndexed { index, name ->
                val active = index == 0 && name == "Internet"
                val tile = LinearLayout(this).apply {
                    orientation = LinearLayout.VERTICAL
                    gravity = Gravity.CENTER_VERTICAL
                    setPadding(dp(15), dp(14), dp(10), dp(13))
                    background = glass(if (active) 0xDD4778A8.toInt() else 0xB92C3E56.toInt(), 23)
                    setOnClickListener { openTile(name) }
                }
                tile.addView(txt(when(name) { "Airplane mode" -> "✈"; "Bluetooth" -> "ᛒ"; "Internet" -> "◉"; else -> "◌" }, 21f, ink, true))
                tile.addView(txt(name, 12f, ink, true).apply { setPadding(0, dp(8), 0, 0) })
                row.addView(tile, LinearLayout.LayoutParams(0, dp(91), 1f).apply {
                    setMargins(dp(4), dp(4), dp(4), dp(4))
                })
            }
            grid.addView(row)
        }
        root.addView(grid)
        val media = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL; setPadding(dp(16), dp(13), dp(16), dp(12))
            background = glass(0xB92B3D55.toInt(), 22)
        }
        media.addView(txt("NOW PLAYING", 10f, muted, true))
        media.addView(txt("Media controls", 14f, ink, true).apply { setPadding(0, dp(5), 0, dp(7)) })
        media.addView(txt("‹‹                 ▶                 ››", 20f, 0xFFE3F0FF.toInt()).apply { gravity = Gravity.CENTER })
        root.addView(media, LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(10) })
        section(root, "Display & sound")
        root.addView(slider("Brightness", true))
        root.addView(slider("Volume", false))
        val footer = txt("AM7  ·  LIQUID GLASS", 10f, muted, true).apply {
            gravity = Gravity.CENTER; setPadding(0, dp(20), 0, dp(4))
        }
        root.addView(footer)
    }
    private fun slider(title: String, brightness: Boolean): LinearLayout {
        val box = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL; setPadding(dp(15), dp(10), dp(15), dp(8))
            background = glass(0xB92C3D55.toInt(), 22)
        }
        box.addView(txt(title, 12f, ink, true))
        val seek = SeekBar(this).apply { max = 100 }
        if (brightness) {
            val current = runCatching { Settings.System.getInt(contentResolver, Settings.System.SCREEN_BRIGHTNESS) }.getOrDefault(128)
            seek.progress = current * 100 / 255
            seek.setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
                override fun onProgressChanged(b: SeekBar?, v: Int, user: Boolean) {
                    if (user && Settings.System.canWrite(this@GlassOverlayService))
                        runCatching { Settings.System.putInt(contentResolver, Settings.System.SCREEN_BRIGHTNESS, v * 255 / 100) }
                }
                override fun onStartTrackingTouch(b: SeekBar?) {}
                override fun onStopTrackingTouch(b: SeekBar?) {}
            })
            if (!Settings.System.canWrite(this)) box.addView(txt("Grant modify-system-settings permission for brightness.", 10f, 0xFFFFD49A.toInt()))
        } else {
            val audio = getSystemService(AUDIO_SERVICE) as AudioManager
            val max = audio.getStreamMaxVolume(AudioManager.STREAM_MUSIC).coerceAtLeast(1)
            seek.progress = audio.getStreamVolume(AudioManager.STREAM_MUSIC) * 100 / max
            seek.setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
                override fun onProgressChanged(b: SeekBar?, v: Int, user: Boolean) {
                    if (user) audio.setStreamVolume(AudioManager.STREAM_MUSIC, v * max / 100, 0)
                }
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
        root.addView(txt("Notification Center", 12f, 0xFFD5E5F8.toInt(), true))
        root.addView(txt(SimpleDateFormat("EEEE, d MMMM", Locale.getDefault()).format(Date()), 15f, ink, true).apply {
            gravity = Gravity.CENTER; setPadding(0, dp(35), 0, dp(1))
        })
        root.addView(txt(SimpleDateFormat("H:mm", Locale.getDefault()).format(Date()), 68f, 0xFFEAF3FF.toInt()).apply {
            gravity = Gravity.CENTER; letterSpacing = -0.04f; setPadding(0, 0, 0, dp(24))
        })
        val notifications = GlassNotificationListener.items
        if (notifications.isEmpty()) {
            root.addView(txt("No Notifications", 15f, ink, true).apply {
                gravity = Gravity.CENTER; background = glass(0x9B26384F.toInt(), 24)
                setPadding(dp(20), dp(25), dp(20), dp(25))
            })
        } else notifications.take(18).forEach { item ->
            val card = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL; setPadding(dp(16), dp(13), dp(16), dp(13))
                background = glass(0xC92B405A.toInt(), 23)
            }
            val title = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL }
            title.addView(txt(item.first, 13f, ink, true), LinearLayout.LayoutParams(0, -2, 1f))
            title.addView(txt("now", 10f, muted))
            card.addView(title)
            if (item.second.isNotBlank()) card.addView(txt(item.second, 12f, 0xFFE1EAF5.toInt()).apply { setPadding(0, dp(5), 0, 0) })
            root.addView(card, LinearLayout.LayoutParams(-1, -2).apply {
                topMargin = dp(5); bottomMargin = dp(5)
            })
        }
        val shortcuts = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER }
        listOf("Flashlight", "Camera").forEach { name ->
            val b = txt(if (name == "Flashlight") "☼" else "◉", 23f, ink).apply {
                gravity = Gravity.CENTER; background = glass(0xA62B405A.toInt(), 40)
                setOnClickListener {
                    val i = if (name == "Camera") Intent("android.media.action.IMAGE_CAPTURE") else Intent(Settings.ACTION_SETTINGS)
                    runCatching { startActivity(i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
                }
            }
            shortcuts.addView(b, LinearLayout.LayoutParams(dp(58), dp(58)).apply { setMargins(dp(20), dp(22), dp(20), dp(5)) })
        }
        root.addView(shortcuts)
        root.addView(txt("Swipe down from the top edge to close", 10f, muted).apply {
            gravity = Gravity.CENTER; setPadding(0, dp(9), 0, dp(6))
        })
    }
    override fun onDestroy() {
        super.onDestroy()
        overlay?.let { runCatching { wm?.removeView(it) } }; overlay = null
    }
    override fun onBind(intent: Intent?): IBinder? = null
}