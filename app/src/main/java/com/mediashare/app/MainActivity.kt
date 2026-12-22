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
        val url2 = EditText(this).apply {
            hint = "Link overlay kedua (boleh kosong)"
            setText(prefs.getString("url2", ""))
        }
        val more = listOf("url3" to "Link overlay ketiga (boleh kosong)", "url4" to "Link overlay keempat (boleh kosong)")
            .map { (key, label) -> key to EditText(this).apply {
                hint = label
                setSingleLine()
                setText(prefs.getString(key, ""))
            } }
        url.setSingleLine()
        url2.setSingleLine()
        val note = EditText(this).apply {
            hint = "Teks sendiri (boleh kosong)"
            setText(prefs.getString("note", ""))
        }
        val qr = CheckBox(this).apply { text = "Tampilkan QR"; isChecked = prefs.getBoolean("qr", true) }
        val score = CheckBox(this).apply { text = "Tampilkan Win/Lose"; isChecked = prefs.getBoolean("score", true) }
        val reset = Button(this).apply {
            text = "Reset Win/Lose"
            setOnClickListener {
                prefs.edit().putInt("win", 0).putInt("lose", 0).apply()
                Toast.makeText(context, "Skor direset, tampilkan ulang overlay", Toast.LENGTH_SHORT).show()
            }
        }
        val start = Button(this).apply { text = "Tampilkan overlay" }
        val stop = Button(this).apply { text = "Matikan overlay" }
        val label = TextView(this)
        val size = SeekBar(this).apply {
            min = 30
            max = 150
            progress = prefs.getInt("size", 70)
        }
        label.text = "Ukuran: ${size.progress}%"
        size.setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
            override fun onProgressChanged(bar: SeekBar, value: Int, fromUser: Boolean) { label.text = "Ukuran: $value%" }
            override fun onStartTrackingTouch(bar: SeekBar) {}
            override fun onStopTrackingTouch(bar: SeekBar) {}
        })
        val full = CheckBox(this).apply {
            text = "Selayar penuh"
            isChecked = prefs.getBoolean("full", false)
        }
        val lock = CheckBox(this).apply {
            text = "Kunci (sentuhan tembus ke game)"
            isChecked = prefs.getBoolean("lock", false)
        }
        start.setOnClickListener {
            prefs.edit().putString("note", note.text.toString().trim())
                    .putBoolean("qr", qr.isChecked).putBoolean("score", score.isChecked).apply()
                prefs.edit().putInt("size", size.progress).putBoolean("full", full.isChecked).putBoolean("lock", lock.isChecked).apply()
            val link = url.text.toString().trim()
            if (!Settings.canDrawOverlays(this)) {
                startActivity(Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:$packageName")))
            } else if (link.startsWith("https://")) {
                val link2 = url2.text.toString().trim()
                prefs.edit().putString("url2", link2).apply()
                more.forEach { (key, box) -> prefs.edit().putString(key, box.text.toString().trim()).apply() }
                prefs.edit().putString("url", link).apply()
                stopService(Intent(this, OverlayService::class.java))
                startForegroundService(Intent(this, OverlayService::class.java).putExtra("url", link))
            } else Toast.makeText(this, "Link harus https://", Toast.LENGTH_SHORT).show()
        }
        stop.setOnClickListener { stopService(Intent(this, OverlayService::class.java)) }
        setContentView(ScrollView(this).apply { addView(LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(48, 96, 48, 48)
            addView(url); addView(url2); more.forEach { addView(it.second) }; addView(label); addView(size); addView(full); addView(lock); addView(note); addView(qr); addView(score); addView(reset); addView(start); addView(stop)
        }) })
    }
}
