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
    private lateinit var quality: Spinner
    private lateinit var tall: CheckBox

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
        val quality = Spinner(this).apply {
            adapter = ArrayAdapter(context, android.R.layout.simple_spinner_dropdown_item,
                listOf("Hemat 480p", "Normal 720p", "Tajam 1080p"))
            setSelection(prefs.getInt("quality", 1))
        }
        this.quality = quality
        val tall = CheckBox(this).apply { text = "Layar tegak (portrait)"; isChecked = prefs.getBoolean("tall", false) }
        this.tall = tall
        val status = TextView(this).apply { textSize = 18f; setPadding(0, 24, 0, 24) }
        val mute = Button(this).apply {
            text = "Bisukan / bunyikan suara"
            setOnClickListener { LiveService.current?.toggleMute() }
        }
        val studio = Button(this).apply {
            text = "Buka YouTube Studio (judul, chat, privasi)"
            setOnClickListener {
                startActivity(Intent(Intent.ACTION_VIEW, android.net.Uri.parse("https://studio.youtube.com")))
            }
        }
        val timer = android.os.Handler(mainLooper)
        timer.post(object : Runnable {
            override fun run() {
                if (isDestroyed) return
                val live = LiveService.current
                status.text = live?.describe() ?: LiveService.lastMessage
                timer.postDelayed(this, 1000)
            }
        })
        val apiKey = EditText(this).apply {
            hint = "YouTube API key (untuk chat)"
            inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_PASSWORD
            setText(prefs.getString("apikey", ""))
        }
        val video = EditText(this).apply {
            hint = "Link video live (untuk chat)"
            setSingleLine()
            setText(prefs.getString("video", ""))
        }
        val saveChat = Button(this).apply {
            text = "Simpan chat"
            setOnClickListener {
                prefs.edit().putString("apikey", apiKey.text.toString().trim())
                    .putString("video", video.text.toString().trim()).apply()
                Toast.makeText(context, "Tersimpan, tampilkan ulang overlay", Toast.LENGTH_SHORT).show()
            }
        }
        val start = Button(this).apply { text = "Mulai live"; setOnClickListener { ask() } }
        val stop = Button(this).apply {
            text = "Stop live"
            setOnClickListener { stopService(Intent(context, LiveService::class.java)) }
        }
        setContentView(ScrollView(this).apply { addView(LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(48, 96, 48, 48)
            addView(status); addView(server); addView(key); addView(quality); addView(tall); addView(mic); addView(start); addView(mute); addView(stop); addView(studio); addView(apiKey); addView(video); addView(saveChat)
        }) })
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
        getSharedPreferences("ms", MODE_PRIVATE).edit().putString("rtmp", base).putString("streamkey", secret)
            .putInt("quality", quality.selectedItemPosition).putBoolean("tall", tall.isChecked).apply()
        startForegroundService(Intent(this, LiveService::class.java)
            .putExtra("url", "$base/$secret").putExtra("code", result).putExtra("data", data)
            .putExtra("mic", mic.isChecked)
            .putExtra("quality", quality.selectedItemPosition).putExtra("tall", tall.isChecked))
    }
}
