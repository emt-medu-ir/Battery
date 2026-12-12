package com.example.chargemeter

import android.Manifest
import android.app.Activity
import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.text.InputType
import android.view.Gravity
import android.view.View
import android.widget.*

class MainActivity : Activity() {
    private val h = Handler(Looper.getMainLooper())
    private lateinit var info: TextView
    private val refresh = object : Runnable {
        override fun run() {
            val r = Battery.read(this@MainActivity)
            info.text = "باتری: ${r.level}%\n" +
                    "وضعیت: ${if (r.charging) "در حال شارژ ⚡" else "شارژر وصل نیست"}\n" +
                    "جریان: ${r.mA} mA\n" +
                    "ولتاژ: %.2f V\n".format(r.volts) +
                    "توان: %.1f W".format(r.watts)
            h.postDelayed(this, 1000)
        }
    }

    override fun onCreate(s: Bundle?) {
        super.onCreate(s)
        if (Build.VERSION.SDK_INT >= 33)
            requestPermissions(arrayOf(Manifest.permission.POST_NOTIFICATIONS), 1)
        val p = getSharedPreferences("p", 0)
        val pad = (20 * resources.displayMetrics.density).toInt()
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(pad, pad * 2, pad, pad)
            layoutDirection = View.LAYOUT_DIRECTION_RTL
        }
        info = TextView(this).apply { textSize = 22f; gravity = Gravity.START }
        val target = EditText(this).apply {
            hint = "هشدار در این درصد (۰ = خاموش)"
            inputType = InputType.TYPE_CLASS_NUMBER
            setText(p.getInt("target", 80).toString())
        }
        val minutes = EditText(this).apply {
            hint = "هشدار بعد از چند دقیقه شارژ (۰ = خاموش)"
            inputType = InputType.TYPE_CLASS_NUMBER
            setText(p.getInt("minutes", 0).toString())
        }
        val start = Button(this).apply {
            text = "شروع پایش و هشدار"
            setOnClickListener {
                p.edit()
                    .putInt("target", target.text.toString().toIntOrNull() ?: 0)
                    .putInt("minutes", minutes.text.toString().toIntOrNull() ?: 0)
                    .apply()
                startForegroundService(Intent(this@MainActivity, ChargeService::class.java))
                Toast.makeText(this@MainActivity, "شروع شد", Toast.LENGTH_SHORT).show()
            }
        }
        val stop = Button(this).apply {
            text = "توقف"
            setOnClickListener {
                startService(Intent(this@MainActivity, ChargeService::class.java)
                    .setAction(ChargeService.ACTION_QUIT))
            }
        }
        listOf(info, target, minutes, start, stop).forEach { root.addView(it) }
        setContentView(ScrollView(this).apply { addView(root) })
    }

    override fun onResume() { super.onResume(); h.post(refresh) }
    override fun onPause() { super.onPause(); h.removeCallbacks(refresh) }
}
