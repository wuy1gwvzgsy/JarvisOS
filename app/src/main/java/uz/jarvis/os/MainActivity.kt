package uz.jarvis.os

import android.Manifest
import android.content.Intent
import android.graphics.Color
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.view.Gravity
import android.widget.*
import androidx.appcompat.app.AppCompatActivity
import androidx.core.app.ActivityCompat

class MainActivity : AppCompatActivity() {
    private lateinit var chatBox: LinearLayout
    private lateinit var scroll: ScrollView
    private lateinit var input: EditText

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val perms = arrayOf(
            Manifest.permission.RECORD_AUDIO, Manifest.permission.CALL_PHONE,
            Manifest.permission.SEND_SMS, Manifest.permission.READ_SMS,
            Manifest.permission.READ_CONTACTS, Manifest.permission.READ_CALL_LOG,
            Manifest.permission.ACCESS_FINE_LOCATION
        )
        ActivityCompat.requestPermissions(this, perms, 101)

        val coreIntent = Intent(this, JarvisCoreService::class.java)
        if (intent?.action == Intent.ACTION_ASSIST) coreIntent.putExtra("LISTEN_NOW", true)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) startForegroundService(coreIntent) else startService(coreIntent)

        val root = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setBackgroundColor(Color.parseColor("#030a0f")); setPadding(24, 36, 24, 24) }
        val header = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        val title = TextView(this).apply { text = "J.A.R.V.I.S. // OS"; setTextColor(Color.parseColor("#00f3ff")); textSize = 18f; layoutParams = LinearLayout.LayoutParams(0, -2, 1f) }
        val accBtn = Button(this).apply { text = "[ RUXSAT ]"; setTextColor(Color.parseColor("#00f3ff")); setBackgroundColor(Color.parseColor("#002535")); setOnClickListener { startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)) } }
        header.addView(title); header.addView(accBtn); root.addView(header)

        scroll = ScrollView(this).apply { layoutParams = LinearLayout.LayoutParams(-1, 0, 1f) }
        chatBox = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        scroll.addView(chatBox); root.addView(scroll)

        val bar = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        input = EditText(this).apply { hint = "> Buyruq kiriting..."; setHintTextColor(Color.parseColor("#007788")); setTextColor(Color.parseColor("#00f3ff")); setBackgroundColor(Color.parseColor("#001824")); layoutParams = LinearLayout.LayoutParams(0, -2, 1f) }
        val exeBtn = Button(this).apply { text = "EXE"; setTextColor(Color.parseColor("#00f3ff")); setBackgroundColor(Color.parseColor("#003045")); setOnClickListener { sendText() } }
        bar.addView(input); bar.addView(exeBtn); root.addView(bar)
        setContentView(root)

        val hist = JarvisBrain.getHistory(this)
        if (hist.length() == 0) addMsg("> Tizim yadrosi faollashtirildi, Janob. [ RUXSAT ] tugmasini bosing.", false)
        else for (i in 0 until hist.length()) { val m = hist.getJSONObject(i); addMsg(m.getString("text"), m.getString("role") == "user") }
    }

    private fun sendText() {
        val txt = input.text.toString().trim()
        if (txt.isEmpty()) return
        input.setText(""); addMsg(txt, true)
        JarvisBrain.processCommand(this, txt) { reply -> runOnUiThread { addMsg("> $reply", false); JarvisCoreService.speakGlobal(this, reply) } }
    }

    private fun addMsg(text: String, isUser: Boolean) {
        val tv = TextView(this).apply {
            this.text = text; setTextColor(Color.parseColor("#00f3ff")); setBackgroundColor(Color.parseColor(if (isUser) "#00384d" else "#001a26")); setPadding(24, 18, 24, 18)
            layoutParams = LinearLayout.LayoutParams(-2, -2).apply { setMargins(0, 10, 0, 10); gravity = if (isUser) Gravity.END else Gravity.START }
        }
        chatBox.addView(tv); scroll.post { scroll.fullScroll(ScrollView.FOCUS_DOWN) }
    }
}
