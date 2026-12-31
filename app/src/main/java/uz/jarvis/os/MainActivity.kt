package uz.jarvis.os

import android.Manifest
import android.content.Context
import android.content.Intent
import android.graphics.*
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.view.Gravity
import android.view.View
import android.widget.*
import androidx.appcompat.app.AppCompatActivity
import androidx.core.app.ActivityCompat
import kotlin.math.*

class MainActivity : AppCompatActivity() {
    private lateinit var root: LinearLayout
    private lateinit var titleTv: TextView
    private lateinit var modeBtn: Button
    private lateinit var accBtn: Button
    private lateinit var chatBox: LinearLayout
    private lateinit var scroll: ScrollView
    private lateinit var input: EditText
    private lateinit var brainView: NeuralBrainView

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

        root = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(24, 36, 24, 24) }
        val header = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL }
        titleTv = TextView(this).apply { text = "J.A.R.V.I.S. // OS"; textSize = 16f; layoutParams = LinearLayout.LayoutParams(0, -2, 1f) }
        modeBtn = Button(this).apply { text = "[ JARVIS ]"; textSize = 11f; setOnClickListener { switchMode() } }
        accBtn = Button(this).apply { text = "[ RUXSAT ]"; textSize = 11f; setOnClickListener { startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)) } }
        header.addView(titleTv); header.addView(modeBtn); header.addView(accBtn); root.addView(header)

        brainView = NeuralBrainView(this).apply { layoutParams = LinearLayout.LayoutParams(250, 250).apply { gravity = Gravity.CENTER_HORIZONTAL } }
        root.addView(brainView)

        scroll = ScrollView(this).apply { layoutParams = LinearLayout.LayoutParams(-1, 0, 1f) }
        chatBox = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        scroll.addView(chatBox); root.addView(scroll)

        val bar = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        input = EditText(this).apply { hint = "> Buyruq kiriting..."; layoutParams = LinearLayout.LayoutParams(0, -2, 1f) }
        val exeBtn = Button(this).apply { text = "EXE"; setOnClickListener { sendText() } }
        bar.addView(input); bar.addView(exeBtn); root.addView(bar)
        setContentView(root)

        applyTheme()
        val hist = JarvisBrain.getHistory(this)
        if (hist.length() == 0) addMsg("> Tizim yadrosi faollashtirildi, Janob.", false)
        else for (i in 0 until hist.length()) { val m = hist.getJSONObject(i); addMsg(m.getString("text"), m.getString("role") == "user") }
    }

    private fun switchMode() {
        JarvisBrain.isUltron = !JarvisBrain.isUltron
        JarvisCoreService.updatePitch()
        applyTheme()
        val msg = if (JarvisBrain.isUltron) "U.L.T.R.O.N. rejimi faollashtirildi, Janob." else "J.A.R.V.I.S. rejimi tiklandi, Janob."
        addMsg("> $msg", false)
        JarvisCoreService.speakGlobal(this, msg)
    }

    private fun applyTheme() {
        val u = JarvisBrain.isUltron
        val bg = Color.parseColor(if (u) "#120205" else "#030a0f")
        val fg = Color.parseColor(if (u) "#ff2a4b" else "#00f3ff")
        val btnBg = Color.parseColor(if (u) "#2b050c" else "#002535")
        root.setBackgroundColor(bg)
        titleTv.text = if (u) "U.L.T.R.O.N. // OS" else "J.A.R.V.I.S. // OS"
        titleTv.setTextColor(fg)
        modeBtn.text = if (u) "[ ULTRON ]" else "[ JARVIS ]"
        modeBtn.setTextColor(fg); modeBtn.setBackgroundColor(btnBg)
        accBtn.setTextColor(fg); accBtn.setBackgroundColor(btnBg)
        input.setTextColor(fg); input.setHintTextColor(fg); input.setBackgroundColor(btnBg)
        brainView.invalidate()
    }

    private fun sendText() {
        val txt = input.text.toString().trim()
        if (txt.isEmpty()) return
        input.setText(""); addMsg(txt, true)
        if (txt.equals("ultron", true) || txt.equals("jarvis", true)) {
            JarvisBrain.isUltron = txt.equals("ultron", true)
            JarvisCoreService.updatePitch()
            applyTheme()
        }
        JarvisBrain.processCommand(this, txt) { reply ->
            runOnUiThread { addMsg("> $reply", false); JarvisCoreService.speakGlobal(this, reply) }
        }
    }

    private fun addMsg(text: String, isUser: Boolean) {
        val u = JarvisBrain.isUltron
        val tv = TextView(this).apply {
            this.text = text
            setTextColor(Color.parseColor(if (u) "#ffccd5" else "#00f3ff"))
            setBackgroundColor(Color.parseColor(if (u) (if (isUser) "#450814" else "#24040a") else (if (isUser) "#00384d" else "#001a26")))
            setPadding(24, 18, 24, 18)
            layoutParams = LinearLayout.LayoutParams(-2, -2).apply { setMargins(0, 10, 0, 10); gravity = if (isUser) Gravity.END else Gravity.START }
        }
        chatBox.addView(tv); scroll.post { scroll.fullScroll(ScrollView.FOCUS_DOWN) }
    }
}

class NeuralBrainView(ctx: Context) : View(ctx) {
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    private var angle = 0f
    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val cx = width / 2f; val cy = height / 2f; val r = min(cx, cy) * 0.72f
        val u = JarvisBrain.isUltron
        paint.color = Color.parseColor(if (u) "#ff1e42" else "#00f3ff")
        paint.style = Paint.Style.STROKE; paint.strokeWidth = 3f
        canvas.drawCircle(cx, cy, r, paint)
        paint.style = Paint.Style.FILL
        for (i in 0 until 24) {
            val a = angle + i * (PI.toFloat() * 2f / 24f)
            val x = cx + cos(a) * r * 0.85f
            val y = cy + sin(a * 1.5f) * r * 0.85f
            canvas.drawCircle(x, y, 5f, paint)
            canvas.drawLine(cx, cy, x, y, paint)
        }
        angle += 0.04f
        postInvalidateDelayed(30)
    }
}
