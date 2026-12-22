package com.mediashare.app

import android.app.Activity
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.provider.Settings
import android.widget.*

class MainActivity : Activity() {
    override fun onCreate(state: Bundle?) {
        super.onCreate(state)
        val prefs = getSharedPreferences("ms", MODE_PRIVATE)
        val url = EditText(this).apply {
            hint = "https://server-kamu/?key=xxx"
            setText(prefs.getString("url", ""))
        }
        val start = Button(this).apply { text = "Tampilkan overlay" }
        val stop = Button(this).apply { text = "Matikan overlay" }
        val size = RadioGroup(this).apply { orientation = RadioGroup.HORIZONTAL }
        listOf("Kecil" to 60, "Sedang" to 80, "Besar" to 100).forEach { (label, value) ->
            val b = RadioButton(this).apply { text = label; id = value }
            size.addView(b)
        }
        size.check(prefs.getInt("size", 80))
        val lock = CheckBox(this).apply {
            text = "Kunci (sentuhan tembus ke game)"
            isChecked = prefs.getBoolean("lock", false)
        }
        start.setOnClickListener {
            prefs.edit().putInt("size", size.checkedRadioButtonId).putBoolean("lock", lock.isChecked).apply()
            val link = url.text.toString().trim()
            if (!Settings.canDrawOverlays(this)) {
                startActivity(Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:$packageName")))
            } else if (link.startsWith("https://")) {
                prefs.edit().putString("url", link).apply()
                stopService(Intent(this, OverlayService::class.java))
                startForegroundService(Intent(this, OverlayService::class.java).putExtra("url", link))
            } else Toast.makeText(this, "Link harus https://", Toast.LENGTH_SHORT).show()
        }
        stop.setOnClickListener { stopService(Intent(this, OverlayService::class.java)) }
        setContentView(LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(48, 96, 48, 48)
            addView(url); addView(size); addView(lock); addView(start); addView(stop)
        })
    }
}
