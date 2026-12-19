package com.am7.liquidglass

import android.app.Service
import android.content.Intent
import android.graphics.Color
import android.graphics.PixelFormat
import android.graphics.drawable.GradientDrawable
import android.net.Uri
import android.os.IBinder
import android.provider.Settings
import android.view.Gravity
import android.view.WindowManager
import android.widget.*

class GlassOverlayService : Service() {
    private var wm:WindowManager?=null
    private var panel:android.view.View?=null
    private fun dp(v:Int)=(v*resources.displayMetrics.density).toInt()
    private fun glass(color:Int=0xD91B2739.toInt())=GradientDrawable().apply{setColor(color);cornerRadius=dp(25).toFloat();setStroke(dp(1),0x668EAED0)}
    private fun label(s:String,size:Float=14f,color:Int=Color.WHITE)=TextView(this).apply{text=s;textSize=size;setTextColor(color)}
    override fun onCreate(){super.onCreate();wm=getSystemService(WINDOW_SERVICE) as WindowManager}
    override fun onStartCommand(intent:Intent?,flags:Int,startId:Int):Int { if(!Settings.canDrawOverlays(this)){stopSelf();return START_NOT_STICKY}; show(intent?.getStringExtra("mode") ?: "control"); return START_NOT_STICKY }
    private fun show(mode:String){ panel?.let{runCatching{wm?.removeView(it)}}; panel=null
        val root=LinearLayout(this).apply{orientation=LinearLayout.VERTICAL;setPadding(dp(18),dp(18),dp(18),dp(16));background=glass()}
        val header=LinearLayout(this).apply{orientation=LinearLayout.HORIZONTAL;gravity=Gravity.CENTER_VERTICAL}
        header.addView(label(if(mode=="notifications")"NOTIFICATIONS" else "CONTROL CENTER",16f).apply{typeface=android.graphics.Typeface.DEFAULT_BOLD},LinearLayout.LayoutParams(0,-2,1f))
        header.addView(label("✕",22f,0xFFBBD8F7.toInt()).apply{setPadding(dp(12),0,dp(5),0);setOnClickListener{stopSelf()}})
        root.addView(header)
        if(mode=="notifications") buildNotifications(root) else buildControls(root)
        val scroll=ScrollView(this).apply{addView(root)}
        val params=WindowManager.LayoutParams(dp(350),WindowManager.LayoutParams.WRAP_CONTENT,WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,PixelFormat.TRANSLUCENT).apply{gravity=Gravity.TOP or Gravity.CENTER_HORIZONTAL;y=dp(30)}
        panel=scroll
        wm?.addView(scroll,params)
    }
    private fun buildControls(root:LinearLayout){
        root.addView(label("Quick settings  ·  AM7",11f,0xFFAFC3DC.toInt()).apply{setPadding(0,dp(5),0,dp(15))})
        val tiles=LinearLayout(this).apply{orientation=LinearLayout.VERTICAL}
        val names=listOf(listOf("Internet","Bluetooth"),listOf("Do Not Disturb","Airplane mode"),listOf("Flashlight","Auto-rotate"))
        names.forEach{pair->val row=LinearLayout(this).apply{orientation=LinearLayout.HORIZONTAL};pair.forEach{n->
            val t=TextView(this).apply{text="◉   $n";textSize=13f;setTextColor(Color.WHITE);gravity=Gravity.CENTER_VERTICAL;setPadding(dp(12),dp(17),dp(8),dp(17));background=glass(0xB52C3B52.toInt());setOnClickListener{openTile(n)}}
            row.addView(t,LinearLayout.LayoutParams(0,-2,1f).apply{setMargins(dp(3),dp(3),dp(3),dp(3))})
        };tiles.addView(row)}
        root.addView(tiles)
        root.addView(label("DISPLAY",10f,0xFFAFC3DC.toInt()).apply{setPadding(dp(3),dp(18),0,dp(5))})
        root.addView(slider("Brightness"));root.addView(slider("Volume"))
        root.addView(label("Tap a tile to open its Android system panel where supported.",10f,0xFF9EADC1.toInt()).apply{setPadding(dp(4),dp(12),0,dp(5))})
        val close=label("CLOSE",12f,0xFFBBD8F7.toInt()).apply{gravity=Gravity.CENTER;setPadding(0,dp(18),0,dp(5));setOnClickListener{stopSelf()}}
        root.addView(close)
    }
    private fun slider(title:String):LinearLayout{val box=LinearLayout(this).apply{orientation=LinearLayout.VERTICAL;setPadding(dp(12),dp(7),dp(12),dp(7));background=glass(0x992A3548.toInt())};box.addView(label(title,11f,0xFFCAD8E8.toInt()));box.addView(SeekBar(this).apply{max=100;progress=55;isEnabled=false});return box.apply{layoutParams=LinearLayout.LayoutParams(-1,-2).apply{topMargin=dp(5)}}}
    private fun openTile(n:String){val action=when(n){"Internet"->Settings.Panel.ACTION_INTERNET_CONNECTIVITY;"Bluetooth"->Settings.ACTION_BLUETOOTH_SETTINGS;"Flashlight"->Settings.ACTION_SETTINGS;"Do Not Disturb"->Settings.ACTION_ZEN_MODE_SETTINGS;"Airplane mode"->Settings.ACTION_AIRPLANE_MODE_SETTINGS;else->Settings.ACTION_DISPLAY_SETTINGS};runCatching{startActivity(Intent(action).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))}}
    private fun buildNotifications(root:LinearLayout){
        root.addView(label("Recent notifications",11f,0xFFAFC3DC.toInt()).apply{setPadding(0,dp(6),0,dp(14))})
        val list=GlassNotificationListener.items
        if(list.isEmpty()) root.addView(label("No recent notifications yet. Grant notification access in Android Settings, then incoming notifications will appear here.",13f,0xFFD0D9E6.toInt()).apply{setPadding(dp(8),dp(20),dp(8),dp(20))})
        else list.take(12).forEach{item->
            val c=LinearLayout(this).apply{orientation=LinearLayout.VERTICAL;setPadding(dp(14),dp(12),dp(14),dp(12));background=glass(0xB52B3B50.toInt())}
            c.addView(label(item.first,13f));c.addView(label(item.second,11f,0xFFCFD9E8.toInt()).apply{setPadding(0,dp(5),0,0)})
            root.addView(c,LinearLayout.LayoutParams(-1,-2).apply{topMargin=dp(5);bottomMargin=dp(5)})
        }
        root.addView(label("Notifications are read only. Android controls notification actions and privacy.",10f,0xFF9EADC1.toInt()).apply{setPadding(dp(4),dp(12),0,dp(5))})
    }
    override fun onDestroy(){super.onDestroy();panel?.let{runCatching{wm?.removeView(it)}};panel=null}
    override fun onBind(intent:Intent?):IBinder?=null
}