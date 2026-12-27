package com.azalia.assistant
import android.app.Activity
import android.app.AlertDialog
import android.os.Bundle
import android.content.Intent
import android.net.Uri
import android.speech.RecognizerIntent
import android.speech.tts.TextToSpeech
import android.view.Gravity
import android.widget.*
import android.graphics.Color
import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.util.Locale
import java.util.concurrent.Executors

class MainActivity : Activity(), TextToSpeech.OnInitListener {
 private lateinit var messages: LinearLayout
 private lateinit var input: EditText
 private lateinit var tts: TextToSpeech
 private lateinit var status: TextView
 private val prefs by lazy { getSharedPreferences("azalia", MODE_PRIVATE) }
 private val worker = Executors.newSingleThreadExecutor()
 private val green = Color.rgb(111,153,125)
 private var waiting = false
 private val requestBackupExport = 42
 private val requestBackupImport = 43
 private val maxBackupBytes = 2 * 1024 * 1024
 private val backupMime = "application/json"

 override fun onCreate(savedInstanceState: Bundle?) {
  super.onCreate(savedInstanceState); tts=TextToSpeech(this,this)
  val root=LinearLayout(this).apply { orientation=1; setPadding(16,18,16,12); setBackgroundColor(Color.rgb(247,249,246)) }
  val head=LinearLayout(this).apply { gravity=Gravity.CENTER_VERTICAL }
  head.addView(TextView(this).apply { text="آزالیا 🌿"; textSize=25f; setTextColor(Color.rgb(38,70,53)) },LinearLayout.LayoutParams(0,-2,1f))
  head.addView(btn("تنظیمات"){settings()}); root.addView(head)
  status=TextView(this).apply { text="دستیار همراه تو"; setTextColor(Color.GRAY); setPadding(2,4,2,8) }; root.addView(status)
  val sc=ScrollView(this); messages=LinearLayout(this).apply { orientation=1 }; sc.addView(messages); root.addView(sc,LinearLayout.LayoutParams(-1,0,1f))
  val row=LinearLayout(this).apply { gravity=Gravity.CENTER_VERTICAL }
  input=EditText(this).apply { hint="پیامت رو بنویس…"; textSize=16f; minLines=1; maxLines=4 }
  row.addView(input,LinearLayout.LayoutParams(0,-2,1f)); row.addView(btn("ارسال"){send()}); root.addView(row)
  val tools=LinearLayout(this).apply { gravity=Gravity.CENTER }
  tools.addView(btn("🎙 صحبت"){listen()}); tools.addView(btn("تصویر"){web("https://www.bing.com/images/create")})
  tools.addView(btn("جست‌وجو"){web("https://www.google.com/search?q="+Uri.encode(input.text.toString()))})
  tools.addView(btn("پاک‌کردن"){clearChat()}); root.addView(tools)
  val backupTools=LinearLayout(this).apply { gravity=Gravity.CENTER }
  backupTools.addView(btn("پشتیبان‌گیری"){exportBackup()},LinearLayout.LayoutParams(0,-2,1f))
  backupTools.addView(btn("بازیابی"){importBackup()},LinearLayout.LayoutParams(0,-2,1f))
  root.addView(backupTools)
  setContentView(root); loadHistory()
 }
 private fun btn(s:String, f:()->Unit)=Button(this).apply { text=s; isAllCaps=false; textSize=12f; setTextColor(Color.WHITE); setBackgroundColor(green); setPadding(7,3,7,3); setOnClickListener{f()} }
 private fun web(u:String){ try{startActivity(Intent(Intent.ACTION_VIEW,Uri.parse(u)))}catch(_:Exception){Toast.makeText(this,"مرورگر در دسترس نیست",Toast.LENGTH_SHORT).show()} }
 private fun history():JSONArray=try{JSONArray(prefs.getString("history","[]"))}catch(_:Exception){JSONArray()}
 private fun bubble(s:String,mine:Boolean=false,save:Boolean=true){
  val v=TextView(this).apply{text=(if(mine)"من: " else "آزالیا: ")+s;textSize=16f;setTextColor(Color.rgb(38,55,44));setPadding(14,12,14,12);setBackgroundColor(if(mine)Color.rgb(225,238,228) else Color.WHITE)}
  val lp=LinearLayout.LayoutParams(-1,-2);lp.setMargins(0,5,0,5);messages.addView(v,lp)
  if(save){val a=history();a.put(JSONObject().put("role",if(mine)"user" else "assistant").put("content",s));while(a.length()>80)a.remove(0);prefs.edit().putString("history",a.toString()).apply()}
 }
 private fun renderHistory(a:JSONArray){
  messages.removeAllViews()
  for(i in 0 until a.length()){
   val o=a.optJSONObject(i)?:continue
   bubble(o.optString("content"),o.optString("role")=="user",false)
  }
  if(messages.childCount==0) bubble("سلام! من آزالیا هستم. برای پاسخ هوشمند، سرور امن را در تنظیمات معرفی کن.",false,false)
 }
 private fun loadHistory(){renderHistory(history())}
 private fun send(){
  val s=input.text.toString().trim();if(s.isEmpty()||waiting)return
  input.setText("");bubble(s,true)
  val endpoint=prefs.getString("endpoint","")?.trim().orEmpty()
  if(endpoint.isEmpty()){bubble("پیامت ذخیره شد. برای پاسخ هوشمند واقعی، نشانی سرور HTTPS را در تنظیمات وارد کن.");return}
  waiting=true;status.text="آزالیا داره فکر می‌کنه…"
  worker.execute { try { val answer=ask(endpoint);runOnUiThread{waiting=false;status.text="آماده‌ام 🌿";bubble(answer);if(prefs.getBoolean("speak",true))tts.speak(answer,TextToSpeech.QUEUE_FLUSH,null,"azalia")} }
   catch(_:Exception){runOnUiThread{waiting=false;status.text="اتصال برقرار نشد";bubble("ارتباط با سرور برقرار نشد. نشانی سرور و اینترنت را بررسی کن.")}} }
 }
 // The HTTPS proxy keeps all provider API secrets on the server, not in this APK.
 private fun ask(endpoint:String):String{
  val c=URL(endpoint.trimEnd('/')+"/v1/chat/completions").openConnection() as HttpURLConnection
  try{
   c.requestMethod="POST";c.connectTimeout=20000;c.readTimeout=45000;c.doOutput=true;c.setRequestProperty("Content-Type","application/json; charset=utf-8")
   prefs.getString("token","")?.trim()?.takeIf{it.isNotEmpty()}?.let{c.setRequestProperty("Authorization","Bearer $it")}
   val msgs=JSONArray().put(JSONObject().put("role","system").put("content","تو آزالیا هستی؛ دستیار فارسی‌زبان، صمیمی و دقیق."))
   val h=history();for(i in 0 until h.length()){val m=h.optJSONObject(i)?:continue;msgs.put(JSONObject().put("role",m.optString("role")).put("content",m.optString("content")))}
   val body=JSONObject().put("model",prefs.getString("model","default")).put("messages",msgs)
   c.outputStream.use{it.write(body.toString().toByteArray(Charsets.UTF_8))}
   if(c.responseCode !in 200..299)throw IllegalStateException("Server error")
   val raw=c.inputStream.bufferedReader(Charsets.UTF_8).use{it.readText()}
   return JSONObject(raw).getJSONArray("choices").getJSONObject(0).getJSONObject("message").getString("content").trim()
  }finally{c.disconnect()}
 }
 private fun settings(){
  val box=LinearLayout(this).apply{orientation=1;setPadding(22,6,22,4)}
  val endpoint=EditText(this).apply{hint="https://your-server.example";setText(prefs.getString("endpoint",""));textSize=14f}
  val model=EditText(this).apply{hint="نام مدل روی سرور";setText(prefs.getString("model","default"));textSize=14f}
  val token=EditText(this).apply{hint="توکن دسترسی (اختیاری)";setText(prefs.getString("token",""));textSize=14f;inputType= android.text.InputType.TYPE_CLASS_TEXT or android.text.InputType.TYPE_TEXT_VARIATION_PASSWORD}
  val speak=CheckBox(this).apply{text="خواندن پاسخ با صدای گوشی";isChecked=prefs.getBoolean("speak",true)}
  box.addView(TextView(this).apply{text="نشانی سرور امن HTTPS";setTextColor(Color.DKGRAY)});box.addView(endpoint)
  box.addView(TextView(this).apply{text="نام مدل";setTextColor(Color.DKGRAY)});box.addView(model)
  box.addView(TextView(this).apply{text="توکن دسترسی سرور (در صورت فعال‌سازی)";setTextColor(Color.DKGRAY)});box.addView(token);box.addView(speak)
  AlertDialog.Builder(this).setTitle("تنظیمات آزالیا").setView(box).setPositiveButton("ذخیره"){_,_->prefs.edit().putString("endpoint",endpoint.text.toString().trim()).putString("model",model.text.toString().trim().ifBlank{"default"}).putString("token",token.text.toString().trim()).putBoolean("speak",speak.isChecked).apply();Toast.makeText(this,"ذخیره شد",Toast.LENGTH_SHORT).show()}.setNegativeButton("انصراف",null).show()
 }

 // Export only chat history and non-secret preferences. The server token is deliberately excluded.
 private fun exportBackup(){
  AlertDialog.Builder(this)
   .setTitle("حفاظت از حریم خصوصی")
   .setMessage("فایل پشتیبان شامل متن گفتگوهاست و رمزگذاری نمی‌شود. آن را فقط در محل امن ذخیره کن و برای دیگران نفرست. توکن سرور داخل فایل قرار نمی‌گیرد.")
   .setPositiveButton("ادامه"){_,_->createBackupDocument()}
   .setNegativeButton("لغو",null).show()
 }
 private fun createBackupDocument(){
  val data=JSONObject()
   .put("app","azalia-android")
   .put("schemaVersion",1)
   .put("createdAt",System.currentTimeMillis())
   .put("history",history())
   .put("settings",JSONObject()
    .put("endpoint",prefs.getString("endpoint","") ?: "")
    .put("model",prefs.getString("model","default") ?: "default")
    .put("speak",prefs.getBoolean("speak",true)))
  val intent=Intent(Intent.ACTION_CREATE_DOCUMENT).apply{
   addCategory(Intent.CATEGORY_OPENABLE);type=backupMime
   putExtra(Intent.EXTRA_TITLE,"azalia-backup-${System.currentTimeMillis()}.json")
  }
  try{startActivityForResult(intent,requestBackupExport)}catch(e:Exception){Toast.makeText(this,"انتخاب محل ذخیره در دسترس نیست: ${e.message}",Toast.LENGTH_LONG).show();return}
  pendingExportJson=data.toString(2)
 }
 private var pendingExportJson:String?=null
 private fun writeBackup(uri:Uri){
  val json=pendingExportJson ?: return
  try{
   contentResolver.openOutputStream(uri,"w")?.use{out->out.write(json.toByteArray(Charsets.UTF_8));out.flush()}
    ?: throw IllegalStateException("فایل برای نوشتن باز نشد")
   Toast.makeText(this,"نسخهٔ پشتیبان ذخیره شد. توکن سرور داخل فایل نیست.",Toast.LENGTH_LONG).show()
  }catch(e:Exception){Toast.makeText(this,"ذخیرهٔ نسخهٔ پشتیبان ناموفق بود: ${e.message}",Toast.LENGTH_LONG).show()}
  finally{pendingExportJson=null}
 }
 private fun importBackup(){
  AlertDialog.Builder(this)
   .setTitle("بازیابی نسخهٔ پشتیبان")
   .setMessage("فایل JSON پشتیبان آزالیا را انتخاب کن. پیش از جایگزینی، فایل اعتبارسنجی می‌شود؛ توکن سرور از فایل بازیابی نمی‌شود.")
   .setPositiveButton("انتخاب فایل"){_,_->
    val intent=Intent(Intent.ACTION_OPEN_DOCUMENT).apply{
     addCategory(Intent.CATEGORY_OPENABLE);type=backupMime
     addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    }
    try{startActivityForResult(intent,requestBackupImport)}catch(e:Exception){Toast.makeText(this,"انتخاب فایل در دسترس نیست: ${e.message}",Toast.LENGTH_LONG).show()}
   }.setNegativeButton("انصراف",null).show()
 }
 private data class ParsedBackup(val history:JSONArray,val endpoint:String,val model:String,val speak:Boolean)
 private fun parseBackup(uri:Uri):ParsedBackup{
  val bytes=contentResolver.openInputStream(uri)?.use{stream->
   val output=java.io.ByteArrayOutputStream();val buffer=ByteArray(8192);var total=0
   while(true){val n=stream.read(buffer);if(n<0)break;total+=n;if(total>maxBackupBytes)throw IllegalArgumentException("حجم فایل بیش از 2 مگابایت است");output.write(buffer,0,n)}
   output.toByteArray()
  } ?: throw IllegalArgumentException("فایل قابل خواندن نیست")
  val root=JSONObject(String(bytes,Charsets.UTF_8))
  require(root.optString("app")=="azalia-android"){"این فایل، پشتیبان آزالیا نیست"}
  require(root.optInt("schemaVersion",-1)==1){"نسخهٔ فایل پشتیبان پشتیبانی نمی‌شود"}
  val source=root.optJSONArray("history") ?: throw IllegalArgumentException("بخش تاریخچه در فایل وجود ندارد")
  require(source.length()<=80){"فایل بیش از 80 پیام دارد و با نسخهٔ فعلی سازگار نیست"}
  val clean=JSONArray()
  for(i in 0 until source.length()){
   val item=source.optJSONObject(i) ?: throw IllegalArgumentException("ساختار پیام شماره ${i+1} معتبر نیست")
   val role=item.optString("role")
   require(role=="user"||role=="assistant"){"نقش پیام شماره ${i+1} معتبر نیست"}
   val text=item.optString("content","")
   require(text.length<=12000){"متن پیام شماره ${i+1} بیش از حد مجاز است"}
   clean.put(JSONObject().put("role",role).put("content",text))
  }
  val settings=root.optJSONObject("settings") ?: JSONObject()
  val endpoint=settings.optString("endpoint","").trim()
  require(endpoint.isEmpty() || (endpoint.startsWith("https://") && endpoint.length<=2048)){"نشانی سرور باید HTTPS معتبر باشد"}
  val model=settings.optString("model","default").take(120)
  val speak=if(settings.has("speak"))settings.optBoolean("speak",true) else true
  return ParsedBackup(clean,endpoint,model,speak)
 }
 private fun confirmRestore(parsed:ParsedBackup){
  AlertDialog.Builder(this)
   .setTitle("تأیید بازیابی")
   .setMessage("${parsed.history.length()} پیام از فایل پیدا شد. تاریخچه و تنظیمات غیرمحرمانهٔ فعلی جایگزین می‌شوند. توکن فعلی سرور حفظ خواهد شد. ادامه می‌دهی؟")
   .setPositiveButton("بازیابی"){_,_->applyBackup(parsed)}
   .setNegativeButton("لغو",null).show()
 }
 private fun applyBackup(data:ParsedBackup){
  val oldHistory=prefs.getString("history","[]") ?: "[]"
  val oldEndpoint=prefs.getString("endpoint","") ?: ""
  val oldModel=prefs.getString("model","default") ?: "default"
  val oldSpeak=prefs.getBoolean("speak",true)
  val ok=prefs.edit()
   .putString("history",data.history.toString())
   .putString("endpoint",data.endpoint)
   .putString("model",data.model)
   .putBoolean("speak",data.speak)
   .commit()
  if(!ok){
   prefs.edit().putString("history",oldHistory).putString("endpoint",oldEndpoint).putString("model",oldModel).putBoolean("speak",oldSpeak).commit()
   Toast.makeText(this,"ذخیرهٔ بازیابی ناموفق بود؛ اطلاعات قبلی حفظ شد.",Toast.LENGTH_LONG).show()
   return
  }
  renderHistory(data.history)
  Toast.makeText(this,"بازیابی انجام شد. توکن سرور تغییر نکرد.",Toast.LENGTH_LONG).show()
 }
 private fun clearChat(){AlertDialog.Builder(this).setMessage("همه پیام‌ها پاک شوند؟ بهتر است قبل از پاک‌کردن، نسخهٔ پشتیبان بگیری.").setPositiveButton("پاک شود"){_,_->prefs.edit().remove("history").apply();messages.removeAllViews();bubble("گفت‌وگوی تازه شروع شد.")}.setNegativeButton("لغو",null).show()}
 private fun listen(){try{val i=Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply{putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL,RecognizerIntent.LANGUAGE_MODEL_FREE_FORM);putExtra(RecognizerIntent.EXTRA_LANGUAGE,"fa-IR");putExtra(RecognizerIntent.EXTRA_PROMPT,"با آزالیا صحبت کن")};startActivityForResult(i,41)}catch(_:Exception){Toast.makeText(this,"تشخیص گفتار در دسترس نیست",Toast.LENGTH_LONG).show()}}
 @Deprecated("Deprecated in Android")
 override fun onActivityResult(req:Int,res:Int,data:Intent?){
  super.onActivityResult(req,res,data)
  if(res!=RESULT_OK||data?.data==null){if(req==requestBackupExport)pendingExportJson=null;return}
  when(req){
   41->{val s=data.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)?.firstOrNull();if(!s.isNullOrBlank()){input.setText(s);send()}}
   requestBackupExport->writeBackup(data.data!!)
   requestBackupImport->{try{confirmRestore(parseBackup(data.data!!))}catch(e:Exception){Toast.makeText(this,"فایل پشتیبان رد شد: ${e.message ?: "ساختار نامعتبر"}",Toast.LENGTH_LONG).show()}}
  }
 }
 override fun onInit(code:Int){if(code==TextToSpeech.SUCCESS){val r=tts.setLanguage(Locale("fa","IR"));if(r==TextToSpeech.LANG_MISSING_DATA||r==TextToSpeech.LANG_NOT_SUPPORTED)status.text="صدای فارسی روی گوشی نصب نیست"}}
 override fun onDestroy(){worker.shutdownNow();tts.shutdown();super.onDestroy()}
}
