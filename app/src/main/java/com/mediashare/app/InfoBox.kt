package com.mediashare.app

import android.content.Context
import android.graphics.Color
import android.graphics.PixelFormat
import android.view.*
import android.widget.*

fun createInfoBox(c: Context, locked: Boolean): View? {
    val prefs = c.getSharedPreferences("ms", Context.MODE_PRIVATE)
    val showQr = prefs.getBoolean("qr", true)
    val showScore = prefs.getBoolean("score", true)
    val note = prefs.getString("note", "") ?: ""
    if (!showQr && !showScore && note.isEmpty()) return null

    val wm = c.getSystemService(WindowManager::class.java)
    val s = prefs.getInt("isize", 100) / 100f
    val d = c.resources.displayMetrics.density
    val q = d * prefs.getInt("qsize", 100) / 100f
    val box = LinearLayout(c).apply {
        orientation = LinearLayout.VERTICAL
        setBackgroundColor(Color.argb(150, 0, 0, 0))
        setPadding(8, 8, 8, 8)
    }
    fun text(value: String) = TextView(c).apply {
        text = value
        textSize = 14f * s
        setTextColor(Color.WHITE)
        setShadowLayer(6f, 2f, 2f, Color.BLACK)
        box.addView(this)
    }
    if (showQr) box.addView(ImageView(c).apply { setImageResource(R.drawable.qr); adjustViewBounds = true },
        LinearLayout.LayoutParams((130 * q).toInt(), -2))
    if (note.isNotEmpty()) text(note).maxWidth = (130 * d * s).toInt()
    if (showScore) listOf("win" to "WIN", "lose" to "LOSE").forEach { (key, name) ->
        val t = text("$name : ${prefs.getInt(key, 0)}")
        t.textSize = 20f * s
        t.setOnClickListener {
            val n = prefs.getInt(key, 0) + 1
            prefs.edit().putInt(key, n).apply()
            t.text = "$name : $n"
        }
    }

    val lp = WindowManager.LayoutParams(-2, -2, WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
        WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
            (if (locked) WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE else 0), PixelFormat.TRANSLUCENT)
    lp.gravity = Gravity.TOP or Gravity.START
    lp.x = prefs.getInt("ix", 0)
    lp.y = prefs.getInt("iy", 100)
    if (locked) lp.alpha = 0.8f
    var dx = 0f
    var dy = 0f
    box.setOnTouchListener { _, e ->
        if (e.action == MotionEvent.ACTION_DOWN) { dx = e.rawX - lp.x; dy = e.rawY - lp.y }
        if (e.action == MotionEvent.ACTION_MOVE) {
            lp.x = (e.rawX - dx).toInt(); lp.y = (e.rawY - dy).toInt()
            wm.updateViewLayout(box, lp)
        }
        if (e.action == MotionEvent.ACTION_UP) prefs.edit().putInt("ix", lp.x).putInt("iy", lp.y).apply()
        true
    }
    wm.addView(box, lp)
    return box
}
