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
    private val bg = 0xFF090D18.toInt()
    private val card = 0xCC1B2638.toInt()
    private val accent = 0xFFB8D9FF.toInt()
    private fun dp(v:Int)=(v*resources.displayMetrics.density).toInt()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.statusBarColor = bg
        window.navigationBarColor = bg
        window.decorView.systemUiVisibility = 0
        renderHome()
    }

    private fun text(s:String,size:Float,color:Int=Color.WHITE,bold:Boolean=false):TextView =
        TextView(this).apply { text=s; textSize=size; setTextColor(color); if(bold) typeface=Typeface.DEFAULT_BOLD }

    private fun glass(): android.graphics.drawable.GradientDrawable =
        android.graphics.drawable.GradientDrawable().apply {
            setColor(card); cornerRadius=dp(26).toFloat(); setStroke(dp(1),0x557F9BBE)
        }

    private fun renderHome() {
        val root=LinearLayout(this).apply { orientation=LinearLayout.VERTICAL; setPadding(dp(20),dp(24),dp(20),dp(18)); setBackgroundColor(bg) }
        val scroll=ScrollView(this)
        val body=LinearLayout(this).apply { orientation=LinearLayout.VERTICAL }
        body.addView(text("AM7  /  LIQUID GLASS",22f,Color.WHITE,true))
        body.addView(text("A softer interface for your Android.",13f,0xFF9BAAC1.toInt()).apply{setPadding(0,dp(7),0,dp(22))})
        val hero=LinearLayout(this).apply { orientation=LinearLayout.VERTICAL; setPadding(dp(20),dp(20),dp(20),dp(20)); background=glass() }
        hero.addView(text("LIQUID SYSTEM",11f,accent,true))
        hero.addView(text("Glass, without the weight.",25f,Color.WHITE,true).apply{setPadding(0,dp(10),0,dp(8))})
        hero.addView(text("Quick controls, notifications and a custom shade in one compact overlay.",13f,0xFFC4D0E0.toInt()))
        body.addView(hero,LinearLayout.LayoutParams(-1,-2).apply{bottomMargin=dp(18)})
        body.addView(section("QUICK ACCESS"))
        body.addView(action("Control Center","Open the glass quick settings panel"){ launchOverlay("control") })
        body.addView(action("Notification Center","View the custom notification shade"){ launchOverlay("notifications") })
        body.addView(section("PERSONALIZATION"))
        body.addView(action("Choose shade wallpaper","Pick an image for the notification background"){ 
            val i=Intent(Intent.ACTION_OPEN_DOCUMENT).setType("image/*").addCategory(Intent.CATEGORY_OPENABLE)
            startActivityForResult(i,44)
        })
        body.addView(action("Permissions","Overlay and notification access"){ startActivity(Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION,Uri.parse("package:$packageName"))) })
        body.addView(section("SYSTEM INTEGRATION"))
        body.addView(action("Shizuku · System Control Center","Check the supported integration status"){ 
            val msg="Shizuku can grant privileged access, but disabling the system Control Center requires a ROM-specific supported command. AM7 will not run an unverified command or claim the system shade is disabled."
            android.app.AlertDialog.Builder(this).setTitle("Shizuku integration").setMessage(msg).setPositiveButton("Open Shizuku"){_,_-> runCatching{startActivity(packageManager.getLaunchIntentForPackage("moe.shizuku.privileged.api")!!)} }.setNegativeButton("Close",null).show()
        })
        body.addView(text("Android may keep protected System UI gestures and toggles unavailable to third-party apps. AM7 provides its own overlay; system replacement is device-dependent.",11f,0xFF8290A5.toInt()).apply{setPadding(dp(4),dp(16),dp(4),dp(8))})
        scroll.addView(body); root.addView(scroll,LinearLayout.LayoutParams(-1,0,1f))
        val bottom=TextView(this).apply{text="AM7     •     LIQUID GLASS";gravity=Gravity.CENTER;textSize=11f;setTextColor(0xFF71819A.toInt());setPadding(0,dp(14),0,0)}
        root.addView(bottom); setContentView(root)
    }

    private fun section(s:String)=text(s,10f,0xFF8298B8.toInt(),true).apply{setPadding(dp(4),dp(18),0,dp(9))}
    private fun action(title:String,desc:String,click:()->Unit):View {
        val box=LinearLayout(this).apply{orientation=LinearLayout.VERTICAL;setPadding(dp(17),dp(15),dp(17),dp(15));background=glass();isClickable=true;isFocusable=true;setOnClickListener{click()}}
        box.addView(text(title,15f,Color.WHITE,true));box.addView(text(desc,11f,0xFFAAB8CC.toInt()).apply{setPadding(0,dp(5),0,0)})
        return box.apply{layoutParams=LinearLayout.LayoutParams(-1,-2).apply{bottomMargin=dp(10)}}
    }
    private fun launchOverlay(mode:String) {
        if(!Settings.canDrawOverlays(this)){startActivity(Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION,Uri.parse("package:$packageName")));return}
        startService(Intent(this,GlassOverlayService::class.java).putExtra("mode",mode))
    }
    override fun onActivityResult(requestCode:Int,resultCode:Int,data:Intent?){super.onActivityResult(requestCode,resultCode,data);if(requestCode==44&&resultCode==RESULT_OK&&data?.data!=null){getSharedPreferences("am7",0).edit().putString("wallpaper",data.data.toString()).apply();contentResolver.takePersistableUriPermission(data.data!!,Intent.FLAG_GRANT_READ_URI_PERMISSION);Toast.makeText(this,"Wallpaper saved for the shade",Toast.LENGTH_SHORT).show()}}
}