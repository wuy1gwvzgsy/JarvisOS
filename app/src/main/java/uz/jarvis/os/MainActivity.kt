package uz.jarvis.os

import android.Manifest
import android.content.Context
import android.content.Intent
import android.graphics.*
import android.graphics.drawable.GradientDrawable
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.speech.*
import android.view.Gravity
import android.view.View
import android.widget.*
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.core.app.ActivityCompat
import kotlin.math.*

class MainActivity : AppCompatActivity() {
    private lateinit var root: CyberGridLayout
    private lateinit var headerBox: LinearLayout
    private lateinit var titleTv: TextView
    private lateinit var subTitleTv: TextView
    private lateinit var modeBtn: TextView
    private lateinit var volBtn: TextView
    private lateinit var stateBadge: TextView
    private lateinit var chatBox: LinearLayout
    private lateinit var scroll: ScrollView
    private lateinit var inputBox: LinearLayout
    private lateinit var input: EditText
    private lateinit var imgBtn: TextView
    private lateinit var micBtn: TextView
    private lateinit var exeBtn: TextView
    private lateinit var sphereView: FibonacciSphereView
    private var isVolOn = true
    private var sr: SpeechRecognizer? = null

    private val pickImage = registerForActivityResult(ActivityResultContracts.GetContent()) { uri: Uri? ->
        uri?.let {
            addMsg("[ RASM YUKLANDI: ${it.lastPathSegment} ]", true)
            setCoreState("PROCESSING_VISION")
            JarvisBrain.processCommand(this, "Rasm yuklandi, tahlil qil: $it") { reply ->
                runOnUiThread {
                    setCoreState("STANDBY")
                    addMsg("> $reply", false)
                    if (isVolOn) JarvisCoreService.speakGlobal(this, reply)
                }
            }
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        ActivityCompat.requestPermissions(this, arrayOf(
            Manifest.permission.RECORD_AUDIO, Manifest.permission.CALL_PHONE,
            Manifest.permission.SEND_SMS, Manifest.permission.READ_SMS,
            Manifest.permission.READ_CONTACTS, Manifest.permission.READ_CALL_LOG,
            Manifest.permission.ACCESS_FINE_LOCATION
        ), 101)

        val coreIntent = Intent(this, JarvisCoreService::class.java)
        if (intent?.action == Intent.ACTION_ASSIST) coreIntent.putExtra("LISTEN_NOW", true)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) startForegroundService(coreIntent) else startService(coreIntent)

        root = CyberGridLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(28, 42, 28, 28) }
        headerBox = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL; setPadding(24, 18, 20, 18) }
        val titleCol = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; layoutParams = LinearLayout.LayoutParams(0, -2, 1f) }
        titleTv = TextView(this).apply { text = "J.A.R.V.I.S. // OS"; textSize = 15f; typeface = Typeface.MONOSPACE; letterSpacing = 0.15f }
        subTitleTv = TextView(this).apply { text = "NEURAL SPACE [ONLINE]"; textSize = 10f; typeface = Typeface.MONOSPACE; letterSpacing = 0.1f }
        titleCol.addView(titleTv); titleCol.addView(subTitleTv)

        modeBtn = makeHudBtn("[ JARVIS ]") { switchMode() }
        volBtn = makeHudBtn("[ VOL: ON ]") {
            isVolOn = !isVolOn
            volBtn.text = if (isVolOn) "[ VOL: ON ]" else "[ VOL: OFF ]"
        }
        volBtn.setOnLongClickListener { startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)); true }

        headerBox.addView(titleCol); headerBox.addView(modeBtn); headerBox.addView(volBtn)
        root.addView(headerBox)

        sphereView = FibonacciSphereView(this).apply {
            layoutParams = LinearLayout.LayoutParams(440, 440).apply { gravity = Gravity.CENTER_HORIZONTAL; topMargin = 16 }
        }
        root.addView(sphereView)

        stateBadge = TextView(this).apply {
            text = "[  CORE_STATE: STANDBY  ]"; textSize = 11f; typeface = Typeface.MONOSPACE; letterSpacing = 0.12f
            gravity = Gravity.CENTER; setPadding(32, 10, 32, 10)
            layoutParams = LinearLayout.LayoutParams(-2, -2).apply { gravity = Gravity.CENTER_HORIZONTAL; bottomMargin = 16 }
        }
        root.addView(stateBadge)

        scroll = ScrollView(this).apply { layoutParams = LinearLayout.LayoutParams(-1, 0, 1f) }
        chatBox = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        scroll.addView(chatBox); root.addView(scroll)

        val bar = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL; setPadding(12, 12, 12, 12) }
        imgBtn = makeHudBtn("IMG") { pickImage.launch("image/*") }
        micBtn = makeHudBtn("MIC") { startVoiceInput() }
        input = EditText(this).apply {
            hint = "> Buyruq kiriting..."; textSize = 13f; typeface = Typeface.MONOSPACE; background = null
            setPadding(20, 14, 20, 14); layoutParams = LinearLayout.LayoutParams(0, -2, 1f)
        }
        exeBtn = makeHudBtn("EXE") { sendText() }
        bar.addView(imgBtn); bar.addView(micBtn); bar.addView(input); bar.addView(exeBtn)
        inputBox = bar
        root.addView(bar)
        setContentView(root)
        applyTheme()

        val hist = JarvisBrain.getHistory(this)
        if (hist.length() == 0) addMsg("> Sun'iy ong fazosi faollashtirildi, Janob.\n> (Avtonom ruxsat uchun [ VOL: ON ] tugmasini bosib turing)", false)
        else for (i in 0 until hist.length()) { val m = hist.getJSONObject(i); addMsg(m.getString("text"), m.getString("role") == "user") }
    }

    private fun makeHudBtn(label: String, onClick: () -> Unit) = TextView(this).apply {
        text = label; textSize = 10f; typeface = Typeface.MONOSPACE; gravity = Gravity.CENTER; setPadding(18, 16, 18, 16)
        layoutParams = LinearLayout.LayoutParams(-2, -2).apply { setMargins(5, 0, 5, 0) }
        setOnClickListener { onClick() }
    }

    private fun hudBorder(fillHex: String, strokeHex: String) = GradientDrawable().apply {
        setColor(Color.parseColor(fillHex)); setStroke(2, Color.parseColor(strokeHex))
    }

    private fun setCoreState(st: String) = runOnUiThread {
        stateBadge.text = "[  CORE_STATE: $st  ]"
        sphereView.isSpeaking = (st != "STANDBY")
    }

    private fun switchMode() {
        JarvisBrain.isUltron = !JarvisBrain.isUltron
        JarvisCoreService.updatePitch(); applyTheme()
        val msg = if (JarvisBrain.isUltron) "U.L.T.R.O.N. strategik yadrosi faollashtirildi, Janob." else "J.A.R.V.I.S. tizimi tiklandi, Janob."
        addMsg("> $msg", false)
        if (isVolOn) JarvisCoreService.speakGlobal(this, msg)
    }

    private fun applyTheme() {
        val u = JarvisBrain.isUltron
        val bg = if (u) "#0f0204" else "#030a0f"
        val panel = if (u) "#1c0408" else "#06151f"
        val stroke = if (u) "#ff2a4b" else "#00d8ff"
        val textCol = Color.parseColor(stroke)
        root.setGridColor(if (u) "#24060b" else "#081d2b", bg)
        headerBox.background = hudBorder(panel, stroke)
        stateBadge.background = hudBorder(panel, stroke)
        inputBox.background = hudBorder(panel, stroke)
        titleTv.text = if (u) "U.L.T.R.O.N. // OS" else "J.A.R.V.I.S. // OS"
        titleTv.setTextColor(textCol)
        subTitleTv.setTextColor(Color.parseColor(if (u) "#a82036" else "#0088a3"))
        modeBtn.text = if (u) "[ ULTRON ]" else "[ JARVIS ]"
        stateBadge.setTextColor(textCol)
        listOf(modeBtn, volBtn, imgBtn, micBtn, exeBtn).forEach {
            it.setTextColor(textCol); it.background = hudBorder(if (u) "#29060c" else "#091f2e", stroke)
        }
        input.setTextColor(textCol); input.setHintTextColor(Color.parseColor(if (u) "#882233" else "#00667a"))
        sphereView.invalidate()
    }
    private fun startVoiceInput() {
        setCoreState("LISTENING...")
        sr?.destroy(); sr = SpeechRecognizer.createSpeechRecognizer(this)
        val i = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            putExtra(RecognizerIntent.EXTRA_LANGUAGE, "uz-UZ")
        }
        sr?.setRecognitionListener(object : RecognitionListener {
            override fun onResults(b: Bundle?) {
                val cmd = b?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)?.firstOrNull()
                setCoreState("STANDBY")
                if (!cmd.isNullOrEmpty()) { input.setText(cmd); sendText() }
            }
            override fun onError(p0: Int) { setCoreState("STANDBY") }
            override fun onReadyForSpeech(p0: Bundle?) {}; override fun onBeginningOfSpeech() {}; override fun onRmsChanged(p0: Float) {}; override fun onBufferReceived(p0: ByteArray?) {}; override fun onEndOfSpeech() {}; override fun onPartialResults(p0: Bundle?) {}; override fun onEvent(p0: Int, p1: Bundle?) {}
        })
        sr?.startListening(i)
    }

    private fun sendText() {
        val txt = input.text.toString().trim()
        if (txt.isEmpty()) return
        input.setText(""); addMsg(txt, true)
        if (txt.equals("ultron", true) || txt.equals("jarvis", true)) {
            JarvisBrain.isUltron = txt.equals("ultron", true)
            JarvisCoreService.updatePitch(); applyTheme()
        }
        setCoreState("THINKING...")
        JarvisBrain.processCommand(this, txt) { reply ->
            runOnUiThread {
                setCoreState("SPEAKING...")
                addMsg("> $reply", false)
                if (isVolOn) JarvisCoreService.speakGlobal(this, reply)
                sphereView.postDelayed({ setCoreState("STANDBY") }, 2500)
            }
        }
    }

    private fun addMsg(text: String, isUser: Boolean) {
        val u = JarvisBrain.isUltron
        val row = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            layoutParams = LinearLayout.LayoutParams(-2, -2).apply { setMargins(0, 12, 0, 12); gravity = if (isUser) Gravity.END else Gravity.START }
        }
        val bar = View(this).apply { setBackgroundColor(Color.parseColor(if (u) "#ff2a4b" else "#00f3ff")); layoutParams = LinearLayout.LayoutParams(6, -1) }
        val tv = TextView(this).apply {
            this.text = text; textSize = 13f; typeface = Typeface.MONOSPACE
            setTextColor(Color.parseColor(if (u) "#ffd6de" else "#ccfaff"))
            setBackgroundColor(Color.parseColor(if (u) (if (isUser) "#380710" else "#1f0409") else (if (isUser) "#092b3d" else "#071c29")))
            setPadding(26, 20, 26, 20)
        }
        if (!isUser) row.addView(bar); row.addView(tv); if (isUser) row.addView(bar)
        chatBox.addView(row); scroll.post { scroll.fullScroll(ScrollView.FOCUS_DOWN) }
    }
}

class CyberGridLayout(ctx: Context) : LinearLayout(ctx) {
    private val gridPaint = Paint().apply { strokeWidth = 1.5f }
    fun setGridColor(gridHex: String, bg: String) { gridPaint.color = Color.parseColor(gridHex); setBackgroundColor(Color.parseColor(bg)); invalidate() }
    override fun dispatchDraw(canvas: Canvas) {
        var x = 0f; while (x < width) { canvas.drawLine(x, 0f, x, height.toFloat(), gridPaint); x += 56f }
        var y = 0f; while (y < height) { canvas.drawLine(0f, y, width.toFloat(), y, gridPaint); y += 56f }
        super.dispatchDraw(canvas)
    }
}

class FibonacciSphereView(ctx: Context) : View(ctx) {
    private val dotPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val linePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { strokeWidth = 1.2f }
    private var rotY = 0f
    private val rotX = 0.3f
    var isSpeaking = false
    private val px = FloatArray(120); private val py = FloatArray(120); private val pz = FloatArray(120)

    init {
        val phi = PI * (3.0 - sqrt(5.0))
        for (i in 0 until 120) {
            val y = 1.0 - (i / 119.0) * 2.0
            val r = sqrt(1.0 - y * y)
            val theta = phi * i
            px[i] = (cos(theta) * r).toFloat(); py[i] = y.toFloat(); pz[i] = (sin(theta) * r).toFloat()
        }
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val cx = width / 2f; val cy = height / 2f
        val pulse = if (isSpeaking) (1.0f + 0.08f * sin(rotY * 6f)) else 1.0f
        val radius = min(cx, cy) * 0.82f * pulse
        val baseCol = if (JarvisBrain.isUltron) Color.rgb(255, 42, 75) else Color.rgb(0, 243, 255)
        val sx = FloatArray(120); val sy = FloatArray(120); val sz = FloatArray(120)
        val cosY = cos(rotY); val sinY = sin(rotY); val cosX = cos(rotX); val sinX = sin(rotX)

        for (i in 0 until 120) {
            val x1 = px[i] * cosY - pz[i] * sinY
            val z1 = px[i] * sinY + pz[i] * cosY
            val y2 = py[i] * cosX - z1 * sinX
            val z2 = z1 * cosX + py[i] * sinX
            val sc = 2.4f / (2.4f - z2)
            sx[i] = cx + x1 * radius * sc; sy[i] = cy + y2 * radius * sc; sz[i] = z2
        }

        for (i in 0 until 120) {
            for (j in i + 1 until 120) {
                val dx = sx[i] - sx[j]; val dy = sy[i] - sy[j]
                val d2 = dx * dx + dy * dy
                if (d2 < 2600f) {
                    val a = ((1f - d2 / 2600f) * (if (sz[i] > 0) 130 else 45)).toInt().coerceIn(10, 160)
                    linePaint.color = Color.argb(a, Color.red(baseCol), Color.green(baseCol), Color.blue(baseCol))
                    canvas.drawLine(sx[i], sy[i], sx[j], sy[j], linePaint)
                }
            }
        }
        for (i in 0 until 120) {
            dotPaint.color = Color.argb(if (sz[i] > 0) 245 else 85, Color.red(baseCol), Color.green(baseCol), Color.blue(baseCol))
            canvas.drawCircle(sx[i], sy[i], if (sz[i] > 0) 4.2f else 2.4f, dotPaint)
        }
        rotY += if (isSpeaking) 0.035f else 0.012f
        postInvalidateDelayed(25)
    }
}
