package com.mediashare.app

import android.Manifest
import android.app.Activity
import android.content.Intent
import android.content.pm.PackageManager
import android.media.projection.MediaProjectionManager
import android.os.Bundle
import android.text.InputType
import android.widget.*

class LiveActivity : Activity() {
    private lateinit var server: EditText
    private lateinit var key: EditText
    private lateinit var mic: CheckBox

    override fun onCreate(state: Bundle?) {
        super.onCreate(state)
        val prefs = getSharedPreferences("ms", MODE_PRIVATE)
        server = EditText(this).apply { setText(prefs.getString("rtmp", "rtmp://a.rtmp.youtube.com/live2")) }
        key = EditText(this).apply {
            hint = "Stream key"
            inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_PASSWORD
            setText(prefs.getString("streamkey", ""))
        }
        mic = CheckBox(this).apply { text = "Pakai mikrofon (mati = suara game)" }
        val start = Button(this).apply { text = "Mulai live"; setOnClickListener { ask() } }
        val stop = Button(this).apply {
            text = "Stop live"
            setOnClickListener { stopService(Intent(context, LiveService::class.java)) }
        }
        setContentView(LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(48, 96, 48, 48)
            addView(server); addView(key); addView(mic); addView(start); addView(stop)
        })
    }

    private fun ask() {
        if (key.text.isBlank()) {
            Toast.makeText(this, "Isi stream key dulu", Toast.LENGTH_SHORT).show()
        } else if (checkSelfPermission(Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) {
            requestPermissions(arrayOf(Manifest.permission.RECORD_AUDIO), 1)
        } else {
            val manager = getSystemService(MediaProjectionManager::class.java)
            startActivityForResult(manager.createScreenCaptureIntent(), 2)
        }
    }

    override fun onActivityResult(code: Int, result: Int, data: Intent?) {
        super.onActivityResult(code, result, data)
        if (code != 2 || result != RESULT_OK || data == null) return
        val base = server.text.toString().trim().trimEnd('/')
        val secret = key.text.toString().trim()
        getSharedPreferences("ms", MODE_PRIVATE).edit().putString("rtmp", base).putString("streamkey", secret).apply()
        startForegroundService(Intent(this, LiveService::class.java)
            .putExtra("url", "$base/$secret").putExtra("code", result).putExtra("data", data)
            .putExtra("mic", mic.isChecked))
    }
}
