package uz.jarvis.os

import android.accessibilityservice.AccessibilityService
import android.annotation.SuppressLint
import android.app.*
import android.content.*
import android.content.pm.PackageManager
import android.net.Uri
import android.os.*
import android.provider.*
import android.speech.*
import android.speech.tts.TextToSpeech
import android.telephony.SmsManager
import android.view.accessibility.*
import androidx.core.app.NotificationCompat
import org.json.*
import java.net.*
import java.text.SimpleDateFormat
import java.util.*

object JarvisBrain {
    var API_KEY = "BUILD_SECRET_KEY"
    var isUltron = false
    private const val PREFS = "jarvis_permanent_db"

    fun cleanUzWord(word: String): String {
        val w = word.lowercase(Locale.ROOT).trim().replace("‘", "'").replace("’", "'")
        val sufs = listOf("dagilarni","dagilar","sining","larini","lariga","laridan","ning","sini","dagi","dan","ga","ka","qa","ni","da","gi","lar","si","i")
        for (s in sufs) if (w.length > s.length + 2 && w.endsWith(s)) return w.substring(0, w.length - s.length)
        return w
    }

    fun tokenizeUz(t: String): List<String> = Regex("[a-zA-Z0-9'@._-]+").findAll(t).map { cleanUzWord(it.value) }.toList()

    fun saveChat(ctx: Context, role: String, text: String) {
        val p = ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val arr = JSONArray(p.getString("chats", "[]"))
        arr.put(JSONObject().put("time", SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.ROOT).format(Date())).put("role", role).put("text", text))
        p.edit().putString("chats", arr.toString()).apply()
    }

    fun getHistory(ctx: Context): JSONArray = JSONArray(ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString("chats", "[]"))

    fun scanAllApps(ctx: Context): Map<String, String> {
        val pm = ctx.packageManager
        val map = mutableMapOf("xabar" to "messaging", "habar" to "messaging", "sms" to "messaging", "telefon" to "dialer", "kamera" to "camera", "galereya" to "gallery", "sozlama" to "settings")
        for (app in pm.getInstalledApplications(PackageManager.GET_META_DATA)) {
            map[pm.getApplicationLabel(app).toString().lowercase(Locale.ROOT)] = app.packageName
            val sh = app.packageName.substringAfterLast(".").lowercase(Locale.ROOT)
            if (sh.length >= 3) map[sh] = app.packageName
        }
        return map
    }

    fun processCommand(ctx: Context, rawText: String, onReply: (String) -> Unit) {
        val tl = rawText.lowercase(Locale.ROOT).trim().replace("‘", "'").replace("’", "'")
        val tokens = tokenizeUz(tl)
        saveChat(ctx, "user", rawText)

        val isOff = tokens.any { it in listOf("o'chir", "ochir", "yop", "to'xtat") }
        val isOn = tokens.any { it in listOf("yoq", "och", "ishga", "ula") }
        if (isOff || isOn) {
            val auto = JarvisAutoControlService.instance
            if (tokens.any { it in listOf("lokatsiya", "gps", "joylashuv") }) { auto?.toggleTile("Joylashuv", "Location"); done(ctx, "Lokatsiya boshqarildi, Janob.", onReply); return }
            if (tokens.any { it in listOf("wifi", "wi-fi", "vayfay") }) { auto?.toggleTile("Wi-Fi", "WLAN"); done(ctx, "Wi-Fi boshqarildi, Janob.", onReply); return }
            if (tokens.any { it in listOf("internet", "mobil", "4g", "5g") }) { auto?.toggleTile("Mobil internet", "Mobile data"); done(ctx, "Mobil internet boshqarildi, Janob.", onReply); return }
        }

        if (tl == "ultron" || tl == "jarvis") { isUltron = (tl == "ultron"); JarvisCoreService.updatePitch(); done(ctx, if (isUltron) "U.L.T.R.O.N. rejimi faol, Janob." else "J.A.R.V.I.S. rejimi faol, Janob.", onReply); return }
        if (tl.startsWith("o'zingga qo'sh:") || tl.startsWith("yangi funksiya:")) {
            val rule = rawText.substringAfter(":").trim()
            val p = ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            val r = JSONArray(p.getString("rules", "[]")).put(rule)
            p.edit().putString("rules", r.toString()).apply()
            done(ctx, "Yangi funksiya abadiy xotiraga qo'shildi, Janob.", onReply); return
        }

        if (tokens.any { it in listOf("xotira", "tarix", "suhbat") } && tokens.any { it in listOf("o'chir", "tozala", "eski", "keraksiz") }) {
            val p = ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            val arr = getHistory(ctx); val nArr = JSONArray()
            val start = if ("eski" in tokens && arr.length() > 20) arr.length() - 20 else 0
            for (i in start until arr.length()) {
                val it = arr.getJSONObject(i)
                if ("keraksiz" in tokens && it.getString("text").lowercase() in listOf("salom", "rahmat", "ok")) continue
                nArr.put(it)
            }
            p.edit().putString("chats", nArr.toString()).apply()
            done(ctx, "Xotira tozalandi, muhimlari saqlandi, Janob.", onReply); return
        }

        if ("budilnik" in tokens) {
            val m = Regex("(\\d{1,2})[:.\\s-](\\d{2})").find(tl)
            if (m != null) {
                val i = Intent(AlarmClock.ACTION_SET_ALARM).apply {
                    putExtra(AlarmClock.EXTRA_HOUR, m.groupValues[1].toInt())
                    putExtra(AlarmClock.EXTRA_MINUTES, m.groupValues[2].toInt())
                    putExtra(AlarmClock.EXTRA_SKIP_UI, true)
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                ctx.startActivity(i)
                done(ctx, "Budilnik o'rnatildi, Janob.", onReply); return
            }
        }
        if (tl.contains("telefon qil") || tl.contains("qo'ng'iroq qil")) {
            val num = findContact(ctx, tokens)
            if (num != null) {
                ctx.startActivity(Intent(Intent.ACTION_CALL, Uri.parse("tel:$num")).apply { addFlags(Intent.FLAG_ACTIVITY_NEW_TASK) })
                done(ctx, "$num raqamiga qo'ng'iroq qilinmoqda, Janob.", onReply); return
            }
        }

        if ("sms" in tokens && tokens.any { it in listOf("yoz", "yubor", "jo'nat") }) {
            val num = findContact(ctx, tokenizeUz(rawText.substringBefore(":")))
            val body = rawText.substringAfter(":", "Salom!").trim()
            if (num != null) {
                SmsManager.getDefault().sendTextMessage(num, null, body, null, null)
                done(ctx, "$num ga SMS yuborildi, Janob.", onReply); return
            }
        }

        if ("telegram" in tokens && tokens.any { it in listOf("och", "top", "kir") }) {
            val q = tl.substringAfter("telegram").replace(Regex("\\b(ni|ning|dan|ga|och|top|kir|kanal\\w*|profil\\w*)\\b"), "").trim().replace("@", "")
            if (q.isNotEmpty()) {
                ctx.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("https://t.me/${"UTF-8"}")).apply { addFlags(Intent.FLAG_ACTIVITY_NEW_TASK) })
                done(ctx, "Telegramdan '$q' ochilmoqda, Janob.", onReply); return
            }
        }

        if ("instagram" in tokens && tokens.any { it in listOf("och", "top", "kir") }) {
            val q = tl.substringAfter("instagram").replace(Regex("\\b(ni|ning|dan|ga|och|top|kir|profil\\w*)\\b"), "").trim().replace("@", "")
            if (q.isNotEmpty()) {
                ctx.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("https://instagram.com/${"UTF-8"}")).apply { addFlags(Intent.FLAG_ACTIVITY_NEW_TASK) })
                done(ctx, "Instagramdan '$q' ochilmoqda, Janob.", onReply); return
            }
        }

        if (tokens.any { it in listOf("och", "kir", "ishga") } || tokens.size <= 2) {
            val apps = scanAllApps(ctx)
            val ign = setOf("och", "ber", "kir", "ishga", "tushir", "ilova", "janob", "jarvis")
            for (w in tokens) {
                if (w in ign || w.length < 3) continue
                val pkg = apps[w] ?: apps.entries.firstOrNull { w in it.key }?.value
                if (pkg != null) {
                    ctx.packageManager.getLaunchIntentForPackage(pkg)?.let {
                        it.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK); ctx.startActivity(it)
                        done(ctx, "${w.replaceFirstChar { c -> c.uppercase() }} ochildi, Janob.", onReply); return
                    }
                }
            }
        }
        askGemini(ctx, rawText, onReply)
    }

    private fun done(ctx: Context, r: String, cb: (String) -> Unit) { saveChat(ctx, "ai", r); cb(r) }

    @SuppressLint("Range")
    private fun findContact(ctx: Context, tokens: List<String>): String? {
        Regex("\\+?\\d{7,15}").find(tokens.joinToString(" "))?.let { return it.value }
        ctx.contentResolver.query(ContactsContract.CommonDataKinds.Phone.CONTENT_URI, null, null, null, null)?.use {
            while (it.moveToNext()) {
                val name = it.getString(it.getColumnIndex(ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME)).lowercase()
                val num = it.getString(it.getColumnIndex(ContactsContract.CommonDataKinds.Phone.NUMBER))
                if (tokens.any { t -> t.length >= 3 && t in name }) return num
            }
        }
        return null
    }

    private fun askGemini(ctx: Context, prompt: String, cb: (String) -> Unit) {
        Thread {
            try {
                val rules = ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString("rules", "")
                val sp = "Sen ${if (isUltron) "U.L.T.R.O.N." else "J.A.R.V.I.S."} sun'iy intellekt tizimisan. 'Janob' deb murojaat qil. Qisqa va aniq o'zbekcha javob ber. Qoidalar: $rules. Savol: $prompt"
                val conn = (URL("https://generativelanguage.googleapis.com/v1beta/interactions").openConnection() as HttpURLConnection).apply {
                    requestMethod = "POST"
                    setRequestProperty("Content-Type", "application/json")
                    setRequestProperty("x-goog-api-key", API_KEY)
                    doOutput = true
                }
                val body = JSONObject().put("model", "gemini-2.5-flash").put("input", sp)
                conn.outputStream.write(body.toString().toByteArray())
                val code = conn.responseCode
                val stream = if (code in 200..299) conn.inputStream else conn.errorStream
                val raw = stream.bufferedReader().readText()
                if (code !in 200..299) { cb("API ($code): $raw"); return@Thread }
                val res = JSONObject(raw)
                val outs = res.optJSONArray("outputs")
                var ans = ""
                if (outs != null && outs.length() > 0) {
                    val last = outs.getJSONObject(outs.length() - 1)
                    ans = last.optString("text", "")
                    if (ans.isEmpty()) {
                        val parts = last.optJSONObject("content")?.optJSONArray("parts")
                        if (parts != null && parts.length() > 0) ans = parts.getJSONObject(0).optString("text", raw)
                    }
                }
                if (ans.isEmpty()) ans = raw
                done(ctx, ans, cb)
            } catch (e: Exception) { cb("Xato: ${e.message}") }
        }.start()
    }
}
class JarvisCoreService : Service(), TextToSpeech.OnInitListener {
    companion object {
        var activeTts: TextToSpeech? = null
        fun updatePitch() { activeTts?.setPitch(if (JarvisBrain.isUltron) 0.72f else 1.0f) }
        fun speakGlobal(ctx: Context, t: String) { activeTts?.speak(t.replace(Regex("[*#>]"), ""), TextToSpeech.QUEUE_FLUSH, null, "J") }
    }
    private var sr: SpeechRecognizer? = null
    private val unlockRx = object : BroadcastReceiver() {
        override fun onReceive(c: Context, i: Intent) {
            if (i.action == Intent.ACTION_USER_PRESENT) {
                speakGlobal(c, "Tizim faol, Janob.")
                Handler(Looper.getMainLooper()).postDelayed({ listen() }, 1200)
            }
        }
    }
    override fun onCreate() {
        super.onCreate()
        activeTts = TextToSpeech(this, this)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) getSystemService(NotificationManager::class.java).createNotificationChannel(NotificationChannel("j_os", "JARVIS OS", NotificationManager.IMPORTANCE_LOW))
        startForeground(1, NotificationCompat.Builder(this, "j_os").setContentTitle("J.A.R.V.I.S. // OS").setContentText("Avtonom yadro faol").setSmallIcon(android.R.drawable.ic_btn_speak_now).build())
        registerReceiver(unlockRx, IntentFilter(Intent.ACTION_USER_PRESENT))
    }
    override fun onInit(s: Int) { if (s == TextToSpeech.SUCCESS) { activeTts?.language = Locale("uz", "UZ"); activeTts?.setSpeechRate(1.15f) } }
    fun listen() {
        Handler(Looper.getMainLooper()).post {
            sr?.destroy(); sr = SpeechRecognizer.createSpeechRecognizer(this)
            val i = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply { putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM); putExtra(RecognizerIntent.EXTRA_LANGUAGE, "uz-UZ") }
            sr?.setRecognitionListener(object : RecognitionListener {
                override fun onResults(b: Bundle?) {
                    val cmd = b?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)?.firstOrNull() ?: return
                    JarvisBrain.processCommand(this@JarvisCoreService, cmd) { r -> speakGlobal(this@JarvisCoreService, r) }
                }
                override fun onReadyForSpeech(p0: Bundle?) {}; override fun onBeginningOfSpeech() {}; override fun onRmsChanged(p0: Float) {}; override fun onBufferReceived(p0: ByteArray?) {}; override fun onEndOfSpeech() {}; override fun onError(p0: Int) {}; override fun onPartialResults(p0: Bundle?) {}; override fun onEvent(p0: Int, p1: Bundle?) {}
            })
            sr?.startListening(i)
        }
    }
    override fun onStartCommand(i: Intent?, f: Int, id: Int): Int {
        if (i?.getBooleanExtra("LISTEN_NOW", false) == true) { speakGlobal(this, "Eshitaman, Janob."); Handler(Looper.getMainLooper()).postDelayed({ listen() }, 1000) }
        return START_STICKY
    }
    override fun onDestroy() { unregisterReceiver(unlockRx); super.onDestroy() }
    override fun onBind(i: Intent?): IBinder? = null
}

class JarvisAutoControlService : AccessibilityService() {
    companion object { var instance: JarvisAutoControlService? = null; var targets: List<String>? = null }
    override fun onServiceConnected() { instance = this }
    fun toggleTile(vararg names: String) { targets = names.toList(); performGlobalAction(GLOBAL_ACTION_QUICK_SETTINGS) }
    override fun onAccessibilityEvent(e: AccessibilityEvent?) {
        val t = targets ?: return; val root = rootInActiveWindow ?: return
        for (kw in t) {
            for (n in root.findAccessibilityNodeInfosByText(kw)) {
                var cur: AccessibilityNodeInfo? = n
                while (cur != null) {
                    if (cur.isClickable) { cur.performAction(AccessibilityNodeInfo.ACTION_CLICK); targets = null; Handler(Looper.getMainLooper()).postDelayed({ performGlobalAction(GLOBAL_ACTION_BACK) }, 400); return }
                    cur = cur.parent
                }
            }
        }
    }
    override fun onInterrupt() {}
}

class JarvisBootReceiver : BroadcastReceiver() {
    override fun onReceive(c: Context, i: Intent) {
        val si = Intent(c, JarvisCoreService::class.java)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) c.startForegroundService(si) else c.startService(si)
    }
}
