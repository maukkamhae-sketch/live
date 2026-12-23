package com.mediashare.app

import android.content.Context
import android.graphics.Color
import android.graphics.PixelFormat
import android.media.MediaPlayer
import android.net.Uri
import android.view.*
import android.widget.*

class MusicBar(private val c: Context) {
    private val prefs = c.getSharedPreferences("ms", Context.MODE_PRIVATE)
    private val songs = (prefs.getString("songs", "") ?: "").split("\n").filter { it.isNotEmpty() }
    private val wm = c.getSystemService(WindowManager::class.java)
    private var player: MediaPlayer? = null
    private var index = 0
    private var failed = 0
    private var bar: LinearLayout? = null
    private lateinit var play: TextView

    private fun start() {
        player?.release()
        player = null
        try {
            player = MediaPlayer().apply {
                setDataSource(c, Uri.parse(songs[index]))
                setOnCompletionListener { next() }
                prepare()
                setVolume(0.5f, 0.5f)
                start()
            }
            failed = 0
            play.text = " ⏸ "
        } catch (e: Exception) {
            Toast.makeText(c, "Lagu gagal diputar", Toast.LENGTH_SHORT).show()
            if (++failed < songs.size) next() else play.text = " ▶ "
        }
    }

    private fun next() {
        index = (index + 1) % songs.size
        Toast.makeText(c, "Lagu ${index + 1} dari ${songs.size}", Toast.LENGTH_SHORT).show()
        start()
    }

    private fun toggle() {
        val p = player
        if (p == null) start()
        else if (p.isPlaying) { p.pause(); play.text = " ▶ " }
        else { p.start(); play.text = " ⏸ " }
    }

    fun show() {
        if (songs.isEmpty()) return
        val row = LinearLayout(c).apply { setBackgroundColor(Color.argb(170, 0, 0, 0)) }
        fun item(value: String) = TextView(c).apply {
            text = value
            textSize = 22f
            setTextColor(Color.WHITE)
            setPadding(16, 10, 16, 10)
            row.addView(this)
        }
        val handle = item("♪")
        play = item(" ▶ ")
        play.setOnClickListener { toggle() }
        item(" ⏭ ").setOnClickListener { next() }

        val lp = WindowManager.LayoutParams(-2, -2, WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE, PixelFormat.TRANSLUCENT)
        lp.gravity = Gravity.TOP or Gravity.START
        lp.x = prefs.getInt("mx", 200)
        lp.y = prefs.getInt("my", 0)
        var dx = 0f
        var dy = 0f
        handle.setOnTouchListener { _, e ->
            if (e.action == MotionEvent.ACTION_DOWN) { dx = e.rawX - lp.x; dy = e.rawY - lp.y }
            if (e.action == MotionEvent.ACTION_MOVE) {
                lp.x = (e.rawX - dx).toInt(); lp.y = (e.rawY - dy).toInt()
                wm.updateViewLayout(row, lp)
            }
            if (e.action == MotionEvent.ACTION_UP) prefs.edit().putInt("mx", lp.x).putInt("my", lp.y).apply()
            true
        }
        wm.addView(row, lp)
        bar = row
    }

    val view: View? get() = bar

    fun close() {
        player?.release()
        player = null
        bar?.let { wm.removeView(it) }
        bar = null
    }
}
