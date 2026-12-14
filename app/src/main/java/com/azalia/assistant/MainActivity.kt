package com.azalia.assistant

import android.app.Activity
import android.os.Bundle
import android.content.Intent
import android.speech.RecognizerIntent
import android.speech.tts.TextToSpeech
import android.view.Gravity
import android.widget.*
import android.graphics.Color
import java.util.Locale

class MainActivity : Activity(), TextToSpeech.OnInitListener {
    private lateinit var messages: LinearLayout
    private lateinit var input: EditText
    private lateinit var tts: TextToSpeech
    private val green = Color.rgb(111,153,125)
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        tts = TextToSpeech(this, this)
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(20,24,20,16)
            setBackgroundColor(Color.rgb(247,249,246))
        }
        val title = TextView(this).apply {
            text = "آزالیا 🌿\nدستیار همراه تو"
            textSize = 25f; gravity = Gravity.CENTER; setTextColor(Color.rgb(38,70,53))
            setPadding(8,12,8,20)
        }
        root.addView(title)
        val scroll = ScrollView(this)
        messages = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        scroll.addView(messages)
        root.addView(scroll, LinearLayout.LayoutParams(-1,0,1f))
        val row = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL }
        input = EditText(this).apply { hint = "پیامت رو بنویس..."; textSize = 16f; setSingleLine(false) }
        row.addView(input, LinearLayout.LayoutParams(0,-2,1f))
        row.addView(btn("ارسال") { send() })
        root.addView(row)
        val voiceRow = LinearLayout(this).apply { gravity = Gravity.CENTER }
        voiceRow.addView(btn("🎙 صحبت کن") { listen() })
        voiceRow.addView(btn("جست‌وجو") { startActivity(Intent(Intent.ACTION_VIEW, android.net.Uri.parse("https://www.google.com/search?q=" + input.text.toString()))) })
        root.addView(voiceRow)
        setContentView(root)
        val saved = getPreferences(0).getString("chat","") ?: ""
        if (saved.isNotBlank()) saved.lines().forEach { line -> val p=line.split("|",limit=2); if(p.size==2) bubble(p[1],p[0]=="من",false) }
        if (messages.childCount==0) bubble("سلام! من آزالیا هستم. چطور می‌تونم کمکت کنم؟",false,true)
    }
    private fun btn(label:String, action:()->Unit) = Button(this).apply {
        text=label; isAllCaps=false; setTextColor(Color.WHITE); setBackgroundColor(green); setOnClickListener{action()}
    }
    private fun bubble(text:String, mine:Boolean, save:Boolean) {
        val v=TextView(this).apply {
            this.text=(if(mine) "من: " else "آزالیا: ")+text
            textSize=16f; setTextColor(Color.rgb(38,55,44)); setPadding(14,12,14,12)
            setBackgroundColor(if(mine) Color.rgb(225,238,228) else Color.WHITE)
        }
        val lp=LinearLayout.LayoutParams(-1,-2); lp.setMargins(0,5,0,5); messages.addView(v,lp)
        if(save) { val old=getPreferences(0).getString("chat","") ?: ""; getPreferences(0).edit().putString("chat",(old+ (if(old.isEmpty()) "" else "\n")+(if(mine)"من" else "آزالیا")+"|"+text).takeLast(12000)).apply() }
    }
    private fun send() {
        val s=input.text.toString().trim(); if(s.isEmpty()) return
        bubble(s,true,true); input.setText("")
        val reply="پیامت رو گرفتم. برای پاسخ هوشمند واقعی و امکانات کامل، باید سرویس امن هوش مصنوعی به آزالیا متصل بشه."
        bubble(reply,false,true); tts.speak(reply,TextToSpeech.QUEUE_FLUSH,null,"azalia")
    }
    private fun listen() {
        try {
            val i=Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL,RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                putExtra(RecognizerIntent.EXTRA_LANGUAGE,"fa-IR")
                putExtra(RecognizerIntent.EXTRA_PROMPT,"با آزالیا صحبت کن")
            }
            startActivityForResult(i,41)
        } catch (_:Exception) { Toast.makeText(this,"تشخیص گفتار روی این گوشی در دسترس نیست.",Toast.LENGTH_LONG).show() }
    }
    @Deprecated("Deprecated in Android")
    override fun onActivityResult(requestCode:Int,resultCode:Int,data:Intent?) {
        super.onActivityResult(requestCode,resultCode,data)
        if(requestCode==41 && resultCode==RESULT_OK) {
            val spoken=data?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)?.firstOrNull()
            if(!spoken.isNullOrBlank()) { input.setText(spoken); send() }
        }
    }
    override fun onInit(status:Int) { if(status==TextToSpeech.SUCCESS) tts.language=Locale("fa","IR") }
    override fun onDestroy() { tts.shutdown(); super.onDestroy() }
}