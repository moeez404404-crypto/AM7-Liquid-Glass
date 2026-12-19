package com.am7.liquidglass

import android.app.Service
import android.content.Intent
import android.graphics.Color
import android.graphics.PixelFormat
import android.graphics.drawable.GradientDrawable
import android.media.AudioManager
import android.os.Build
import android.os.IBinder
import android.provider.Settings
import android.view.Gravity
import android.view.View
import android.view.WindowManager
import android.widget.*

class GlassOverlayService : Service() {
    private var wm:WindowManager?=null
    private var overlay:View?=null
    private fun dp(v:Int)=(v*resources.displayMetrics.density).toInt()
    private fun glass(color:Int)=GradientDrawable().apply{setColor(color);cornerRadius=dp(28).toFloat();setStroke(dp(1),0x668EAED0)}
    private fun label(s:String,size:Float=14f,color:Int=Color.WHITE)=TextView(this).apply{text=s;textSize=size;setTextColor(color)}
    override fun onCreate(){super.onCreate();wm=getSystemService(WINDOW_SERVICE) as WindowManager}
    override fun onStartCommand(intent:Intent?,flags:Int,startId:Int):Int {
        if(!Settings.canDrawOverlays(this)){stopSelf();return START_NOT_STICKY}
        show(intent?.getStringExtra("mode") ?: "control")
        return START_NOT_STICKY
    }
    private fun show(mode:String){
        overlay?.let{runCatching{wm?.removeView(it)}}; overlay=null
        val scrim=FrameLayout(this).apply {
            setBackgroundColor(0xD9080D18.toInt())
            setOnClickListener{stopSelf()}
        }
        val panel=LinearLayout(this).apply {
            orientation=LinearLayout.VERTICAL
            setPadding(dp(20),dp(22),dp(20),dp(20))
            background=glass(0xF21B293D.toInt())
            elevation=dp(18).toFloat()
            isClickable=true
        }
        val header=LinearLayout(this).apply{orientation=LinearLayout.HORIZONTAL;gravity=Gravity.CENTER_VERTICAL}
        header.addView(label(if(mode=="notifications")"NOTIFICATIONS" else "CONTROL CENTER",17f).apply{typeface=android.graphics.Typeface.DEFAULT_BOLD},LinearLayout.LayoutParams(0,-2,1f))
        header.addView(label("×",30f,0xFFD5E7FA.toInt()).apply{setOnClickListener{stopSelf()}})
        panel.addView(header)
        if(mode=="notifications") buildNotifications(panel) else buildControls(panel)
        val scroll=ScrollView(this).apply{addView(panel)}
        val frameParams=FrameLayout.LayoutParams(-1,-1).apply{setMargins(dp(10),dp(10),dp(10),dp(10))}
        scrim.addView(scroll,frameParams)
        val params=WindowManager.LayoutParams(WindowManager.LayoutParams.MATCH_PARENT,WindowManager.LayoutParams.MATCH_PARENT,WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or WindowManager.LayoutParams.FLAG_DIM_BEHIND,PixelFormat.TRANSLUCENT).apply{
            gravity=Gravity.TOP or Gravity.CENTER_HORIZONTAL
            dimAmount=0.18f
            if(Build.VERSION.SDK_INT>=31){flags=flags or WindowManager.LayoutParams.FLAG_BLUR_BEHIND;setBlurBehindRadius(dp(24))}
        }
        overlay=scrim
        wm?.addView(scrim,params)
    }
    private fun buildControls(root:LinearLayout){
        root.addView(label("Quick settings",12f,0xFFB8CBE2.toInt()).apply{setPadding(0,dp(7),0,dp(18))})
        val names=listOf(listOf("Internet","Bluetooth"),listOf("Do Not Disturb","Airplane mode"),listOf("Flashlight","Auto-rotate"))
        names.forEach{pair->
            val row=LinearLayout(this).apply{orientation=LinearLayout.HORIZONTAL}
            pair.forEach{n->
                val tile=TextView(this).apply{
                    text="◉   $n";textSize=14f;setTextColor(Color.WHITE);gravity=Gravity.CENTER_VERTICAL
                    setPadding(dp(14),dp(21),dp(8),dp(21));background=glass(0xD9384A62.toInt())
                    setOnClickListener{openTile(n)}
                }
                row.addView(tile,LinearLayout.LayoutParams(0,-2,1f).apply{setMargins(dp(4),dp(4),dp(4),dp(4))})
            }
            root.addView(row)
        }
        root.addView(label("DISPLAY",11f,0xFFB8CBE2.toInt()).apply{setPadding(dp(3),dp(24),0,dp(7))})
        root.addView(slider("Brightness",true))
        root.addView(slider("Volume",false))
        root.addView(label("Tap outside the panel or × to close.",11f,0xFFB7C5D8.toInt()).apply{setPadding(dp(4),dp(22),0,dp(8))})
    }
    private fun slider(title:String,brightness:Boolean):LinearLayout{
        val box=LinearLayout(this).apply{orientation=LinearLayout.VERTICAL;setPadding(dp(14),dp(10),dp(14),dp(8));background=glass(0xD92A3A50.toInt())}
        box.addView(label(title,12f,0xFFD8E4F2.toInt()))
        val seek=SeekBar(this).apply{max=100}
        if(brightness){
            val current=runCatching{Settings.System.getInt(contentResolver,Settings.System.SCREEN_BRIGHTNESS)}.getOrDefault(128)
            seek.progress=current*100/255
            seek.setOnSeekBarChangeListener(object:SeekBar.OnSeekBarChangeListener{
                override fun onProgressChanged(b:SeekBar?,v:Int,user:Boolean){if(user&&Settings.System.canWrite(this@GlassOverlayService))runCatching{Settings.System.putInt(contentResolver,Settings.System.SCREEN_BRIGHTNESS,v*255/100)}}
                override fun onStartTrackingTouch(b:SeekBar?){}
                override fun onStopTrackingTouch(b:SeekBar?){}
            })
        }else{
            val audio=getSystemService(AUDIO_SERVICE) as AudioManager
            val max=audio.getStreamMaxVolume(AudioManager.STREAM_MUSIC)
            seek.progress=audio.getStreamVolume(AudioManager.STREAM_MUSIC)*100/max
            seek.setOnSeekBarChangeListener(object:SeekBar.OnSeekBarChangeListener{
                override fun onProgressChanged(b:SeekBar?,v:Int,user:Boolean){if(user)audio.setStreamVolume(AudioManager.STREAM_MUSIC,v*max/100,0)}
                override fun onStartTrackingTouch(b:SeekBar?){}
                override fun onStopTrackingTouch(b:SeekBar?){}
            })
        }
        box.addView(seek)
        if(brightness&&!Settings.System.canWrite(this))box.addView(label("Allow modify system settings to control brightness.",10f,0xFFFFD49A.toInt()))
        return box.apply{layoutParams=LinearLayout.LayoutParams(-1,-2).apply{topMargin=dp(6)}}
    }
    private fun openTile(n:String){
        val action=when(n){
            "Internet"->Settings.Panel.ACTION_INTERNET_CONNECTIVITY
            "Bluetooth"->Settings.ACTION_BLUETOOTH_SETTINGS
            "Flashlight"->Settings.ACTION_SETTINGS
            "Do Not Disturb"->Settings.ACTION_SOUND_SETTINGS
            "Airplane mode"->Settings.ACTION_AIRPLANE_MODE_SETTINGS
            else->Settings.ACTION_DISPLAY_SETTINGS
        }
        runCatching{startActivity(Intent(action).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))}
    }
    private fun buildNotifications(root:LinearLayout){
        root.addView(label("Recent notifications",12f,0xFFB8CBE2.toInt()).apply{setPadding(0,dp(8),0,dp(18))})
        val wallpaper=getSharedPreferences("am7",0).getString("wallpaper",null)
        if(wallpaper!=null)runCatching{
            val image=android.graphics.BitmapFactory.decodeStream(contentResolver.openInputStream(android.net.Uri.parse(wallpaper)))
            val imageView=ImageView(this).apply{setImageBitmap(image);scaleType=ImageView.ScaleType.CENTER_CROP;alpha=0.35f}
            root.addView(imageView,LinearLayout.LayoutParams(-1,dp(110)))
        }
        val list=GlassNotificationListener.items
        if(list.isEmpty())root.addView(label("No recent notifications yet. Enable AM7 notification access in Android Settings.",14f,0xFFD0D9E6.toInt()).apply{setPadding(dp(10),dp(24),dp(10),dp(24))})
        else list.take(20).forEach{item->
            val card=LinearLayout(this).apply{orientation=LinearLayout.VERTICAL;setPadding(dp(15),dp(14),dp(15),dp(14));background=glass(0xE83B4C62.toInt())}
            card.addView(label(item.first,14f).apply{typeface=android.graphics.Typeface.DEFAULT_BOLD})
            card.addView(label(item.second,12f,0xFFE0E8F2.toInt()).apply{setPadding(0,dp(6),0,0)})
            root.addView(card,LinearLayout.LayoutParams(-1,-2).apply{topMargin=dp(5);bottomMargin=dp(5)})
        }
    }
    override fun onDestroy(){super.onDestroy();overlay?.let{runCatching{wm?.removeView(it)}};overlay=null}
    override fun onBind(intent:Intent?):IBinder?=null
}