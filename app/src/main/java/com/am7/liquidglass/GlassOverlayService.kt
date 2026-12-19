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
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager
import android.widget.*
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class GlassOverlayService : Service() {
    private lateinit var wm: WindowManager
    private var overlay: View? = null
    private var mode = "control"
    private val white = Color.WHITE
    private val secondary = 0xFFC7CBD4.toInt()
    private fun dp(v: Int) = (v * resources.displayMetrics.density).toInt()

    private fun shape(color: Int, radius: Int = 24, stroke: Int = 0x35FFFFFF): GradientDrawable =
        GradientDrawable().apply {
            setColor(color); cornerRadius = dp(radius).toFloat()
            setStroke(dp(1), stroke)
        }

    private fun glass(radius: Int = 24, selected: Boolean = false) = GradientDrawable(
        GradientDrawable.Orientation.TL_BR,
        if (selected) intArrayOf(0xB9FFFFFF.toInt(), 0x55DCEBFF, 0x38FFFFFF)
        else intArrayOf(0xA83B414C.toInt(), 0x78303642, 0x70444B58)
    ).apply {
        cornerRadius = dp(radius).toFloat()
        setStroke(dp(1), 0x45FFFFFF)
    }

    private fun label(value: String, size: Float, color: Int = white, bold: Boolean = false) =
        TextView(this).apply {
            text = value; textSize = size; setTextColor(color)
            if (bold) typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
            includeFontPadding = false
        }

    override fun onCreate() {
        super.onCreate()
        wm = getSystemService(WINDOW_SERVICE) as WindowManager
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (!Settings.canDrawOverlays(this)) { stopSelf(); return START_NOT_STICKY }
        show(intent?.getStringExtra("mode") ?: "control")
        return START_NOT_STICKY
    }

    private fun show(requestedMode: String) {
        mode = requestedMode
        overlay?.let { runCatching { wm.removeView(it) } }
        val notificationsMode = mode == "notifications"
        val prefs = getSharedPreferences("am7", 0)
        val blurMode = prefs.getString("blur_mode", "live") ?: "live"

        val root = FrameLayout(this).apply { setBackgroundColor(0x10000000) }
        val wallpaper = prefs.getString("wallpaper", null)
        if (notificationsMode && wallpaper != null) {
            runCatching {
                root.addView(ImageView(this).apply {
                    setImageURI(android.net.Uri.parse(wallpaper))
                    scaleType = ImageView.ScaleType.CENTER_CROP
                }, FrameLayout.LayoutParams(-1, -1))
            }
        }
        root.addView(View(this).apply {
            setBackgroundColor(if (blurMode == "live") 0x24060910 else 0xB809101B.toInt())
        }, FrameLayout.LayoutParams(-1, -1))

        val content = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(18), dp(12), dp(18), dp(18))
            background = glass(34)
            elevation = dp(24).toFloat()
        }
        val scroller = ScrollView(this).apply {
            isFillViewport = notificationsMode
            clipToPadding = false
            addView(content, FrameLayout.LayoutParams(-1, -2))
        }
        if (notificationsMode) {
            content.addView(grabber())
            buildNotificationShade(content)
        } else {
            content.addView(grabber())
            buildControlCenter(content, blurMode)
        }

        val panelParams = FrameLayout.LayoutParams(
            -1, if (notificationsMode) -1 else -2
        ).apply {
            leftMargin = dp(9); rightMargin = dp(9)
            topMargin = if (notificationsMode) dp(9) else dp(44)
            bottomMargin = if (notificationsMode) dp(9) else dp(38)
            gravity = if (notificationsMode) Gravity.TOP else Gravity.BOTTOM
        }
        root.addView(scroller, panelParams)

        val window = WindowManager.LayoutParams(
            -1, -1, WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
                WindowManager.LayoutParams.FLAG_DIM_BEHIND or
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.CENTER_HORIZONTAL
            dimAmount = if (blurMode == "live") 0.04f else 0.18f
            if (blurMode == "live" && Build.VERSION.SDK_INT >= 31) {
                flags = flags or WindowManager.LayoutParams.FLAG_BLUR_BEHIND
                setBlurBehindRadius(dp(if (notificationsMode) 70 else 58))
            }
        }
        overlay = root
        wm.addView(root, window)
        root.alpha = 0f
        root.translationY = if (notificationsMode) -dp(28).toFloat() else dp(26).toFloat()
        root.animate().alpha(1f).translationY(0f).setDuration(250).start()

        root.setOnTouchListener(object : View.OnTouchListener {
            private var startY = 0f
            override fun onTouch(v: View, event: MotionEvent): Boolean {
                if (event.action == MotionEvent.ACTION_DOWN) startY = event.rawY
                if (event.action == MotionEvent.ACTION_UP && kotlin.math.abs(event.rawY - startY) > dp(100)) {
                    closeOverlay()
                    return true
                }
                return false
            }
        })
    }

    private fun grabber() = View(this).apply {
        background = shape(0x88FFFFFF.toInt(), 8, 0x00FFFFFF)
        layoutParams = LinearLayout.LayoutParams(dp(38), dp(5)).apply {
            gravity = Gravity.CENTER_HORIZONTAL
            bottomMargin = dp(15)
        }
    }

    private fun heading(title: String, trailing: String? = null, action: (() -> Unit)? = null): View {
        val row = LinearLayout(this).apply { gravity = Gravity.CENTER_VERTICAL; orientation = LinearLayout.HORIZONTAL }
        row.addView(label(title, 23f, white, true), LinearLayout.LayoutParams(0, -2, 1f))
        if (trailing != null) row.addView(label(trailing, 12f, secondary, true).apply {
            setPadding(dp(10), dp(8), dp(10), dp(8))
            background = shape(0x35FFFFFF, 30)
            if (action != null) setOnClickListener { action() }
        })
        return row
    }

    private fun buildControlCenter(root: LinearLayout, blurMode: String) {
        root.addView(heading("Control Center", "FLUX"))
        root.addView(label(SimpleDateFormat("EEEE, d MMMM", Locale.getDefault()).format(Date()), 12f, secondary).apply {
            setPadding(dp(2), dp(5), 0, dp(13))
        })
        root.addView(quickTiles())
        root.addView(section("NOW PLAYING"))
        root.addView(mediaCard())
        root.addView(section("DISPLAY & SOUND"))
        root.addView(sliderCard("Brightness", true))
        root.addView(sliderCard("Volume", false))
        root.addView(section("APPEARANCE"))
        root.addView(blurSelector(blurMode))
        root.addView(label("Some protected Android toggles open system settings instead of changing silently.", 10f, secondary).apply {
            setPadding(dp(3), dp(12), dp(3), 0)
        })
    }

    private fun quickTiles(): View {
        val grid = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        val rows = listOf(
            listOf(Triple("Airplane mode", "✈", false), Triple("Bluetooth", "ᛒ", true)),
            listOf(Triple("Internet", "◉", true), Triple("Do Not Disturb", "☾", false))
        )
        rows.forEach { values ->
            val row = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
            values.forEach { (name, glyph, active) ->
                val tile = LinearLayout(this).apply {
                    orientation = LinearLayout.HORIZONTAL
                    gravity = Gravity.CENTER_VERTICAL
                    setPadding(dp(13), dp(15), dp(8), dp(15))
                    background = glass(22, active)
                    addView(label(glyph, 24f, if (active) 0xFF20242B.toInt() else white, true),
                        LinearLayout.LayoutParams(dp(34), -2))
                    addView(label(name, 12f, if (active) 0xFF20242B.toInt() else white, true))
                    setOnClickListener { openTile(name) }
                }
                row.addView(tile, LinearLayout.LayoutParams(0, dp(72), 1f).apply {
                    setMargins(dp(4), dp(4), dp(4), dp(4))
                })
            }
            grid.addView(row)
        }
        return grid
    }

    private fun mediaCard(): View = LinearLayout(this).apply {
        orientation = LinearLayout.VERTICAL
        setPadding(dp(15), dp(13), dp(15), dp(12))
        background = glass(23)
        addView(LinearLayout(this@GlassOverlayService).apply {
            orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL
            addView(label("♫", 27f), LinearLayout.LayoutParams(dp(43), dp(43)))
            addView(LinearLayout(this@GlassOverlayService).apply {
                orientation = LinearLayout.VERTICAL
                addView(label("No media session", 13f, white, true))
                addView(label("Play audio to see media here", 10f, secondary).apply { setPadding(0, dp(4), 0, 0) })
            }, LinearLayout.LayoutParams(0, -2, 1f))
            addView(label("•••", 18f, secondary))
        })
        addView(label("‹‹                 ▶                 ››", 19f, white).apply {
            gravity = Gravity.CENTER; setPadding(0, dp(11), 0, dp(2))
        })
    }

    private fun sliderCard(title: String, brightness: Boolean): View {
        val box = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(14), dp(10), dp(14), dp(6))
            background = glass(20)
        }
        box.addView(label(title, 12f, white, true))
        val seek = SeekBar(this).apply { max = 100 }
        if (brightness) {
            val value = runCatching { Settings.System.getInt(contentResolver, Settings.System.SCREEN_BRIGHTNESS) }.getOrDefault(128)
            seek.progress = value * 100 / 255
            seek.setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
                override fun onProgressChanged(bar: SeekBar?, progress: Int, fromUser: Boolean) {
                    if (fromUser && Settings.System.canWrite(this@GlassOverlayService))
                        runCatching { Settings.System.putInt(contentResolver, Settings.System.SCREEN_BRIGHTNESS, progress * 255 / 100) }
                }
                override fun onStartTrackingTouch(bar: SeekBar?) {}
                override fun onStopTrackingTouch(bar: SeekBar?) {}
            })
        } else {
            val audio = getSystemService(AUDIO_SERVICE) as AudioManager
            val maxVolume = audio.getStreamMaxVolume(AudioManager.STREAM_MUSIC).coerceAtLeast(1)
            seek.progress = audio.getStreamVolume(AudioManager.STREAM_MUSIC) * 100 / maxVolume
            seek.setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
                override fun onProgressChanged(bar: SeekBar?, progress: Int, fromUser: Boolean) {
                    if (fromUser) audio.setStreamVolume(AudioManager.STREAM_MUSIC, progress * maxVolume / 100, 0)
                }
                override fun onStartTrackingTouch(bar: SeekBar?) {}
                override fun onStopTrackingTouch(bar: SeekBar?) {}
            })
        }
        box.addView(seek)
        return box.apply { layoutParams = LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(8) } }
    }

    private fun blurSelector(selected: String): View {
        val row = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        listOf("Live blur" to "live", "Frosted" to "frosted").forEach { (title, value) ->
            row.addView(label(title, 12f, white, true).apply {
                gravity = Gravity.CENTER
                setPadding(dp(12), dp(12), dp(12), dp(12))
                background = glass(18, selected == value)
                setOnClickListener {
                    getSharedPreferences("am7", 0).edit().putString("blur_mode", value).apply()
                    show(mode)
                }
            }, LinearLayout.LayoutParams(0, -2, 1f).apply { setMargins(dp(4), 0, dp(4), 0) })
        }
        return row
    }

    private fun section(title: String) = label(title, 10f, secondary, true).apply {
        letterSpacing = 0.14f
        setPadding(dp(3), dp(15), 0, dp(7))
    }

    private fun buildNotificationShade(root: LinearLayout) {
        root.addView(heading("Notification Center", "Clear") {
            GlassNotificationListener.items.clear()
            show("notifications")
        })
        root.addView(label(SimpleDateFormat("EEEE, d MMMM", Locale.getDefault()).format(Date()), 13f, secondary).apply {
            gravity = Gravity.CENTER; setPadding(0, dp(34), 0, dp(4))
        })
        root.addView(label(SimpleDateFormat("H:mm", Locale.getDefault()).format(Date()), 68f, white).apply {
            gravity = Gravity.CENTER; letterSpacing = -0.06f; setPadding(0, 0, 0, dp(16))
        })
        root.addView(section("NOTIFICATIONS"))
        val items = GlassNotificationListener.items
        if (items.isEmpty()) {
            root.addView(label("No Notifications", 14f, white, true).apply {
                gravity = Gravity.CENTER; background = glass(24); setPadding(dp(18), dp(25), dp(18), dp(25))
            })
        } else items.take(25).forEachIndexed { index, item ->
            val card = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                setPadding(dp(14), dp(13), dp(14), dp(13))
                background = glass(22, index == 0)
            }
            card.addView(LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL
                addView(label("●", 12f, 0xFFDCE8FF.toInt()), LinearLayout.LayoutParams(dp(24), -2))
                addView(label(item.first, 13f, white, true), LinearLayout.LayoutParams(0, -2, 1f))
                addView(label("now", 10f, secondary))
            })
            if (item.second.isNotBlank()) card.addView(label(item.second, 12f, 0xFFF0F2F6.toInt()).apply {
                setPadding(dp(24), dp(6), 0, 0)
            })
            card.setOnClickListener { }
            root.addView(card, LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = dp(8) })
        }
        root.addView(label("Swipe down to dismiss this panel", 10f, secondary).apply {
            gravity = Gravity.CENTER; setPadding(0, dp(8), 0, dp(14))
        })
        val buttons = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER }
        listOf("Flashlight" to "☼", "Camera" to "◉").forEach { (name, symbol) ->
            buttons.addView(label("$symbol\n$name", 13f, white, true).apply {
                gravity = Gravity.CENTER; background = glass(22); setPadding(dp(17), dp(13), dp(17), dp(13))
                setOnClickListener {
                    if (name == "Camera") runCatching {
                        startActivity(Intent("android.media.action.IMAGE_CAPTURE").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                    }
                }
            }, LinearLayout.LayoutParams(0, -2, 1f).apply { setMargins(dp(5), 0, dp(5), 0) })
        }
        root.addView(buttons)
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

    private fun closeOverlay() {
        overlay?.let { view ->
            view.animate().alpha(0f).setDuration(130).withEndAction {
                runCatching { wm.removeView(view) }
                if (overlay === view) overlay = null
                stopSelf()
            }.start()
        } ?: stopSelf()
    }

    override fun onDestroy() {
        overlay?.let { runCatching { wm.removeView(it) } }
        overlay = null
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null
}
