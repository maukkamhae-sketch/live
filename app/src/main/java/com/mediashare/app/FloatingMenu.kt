package com.mediashare.app

import android.content.Context
import android.graphics.Color
import android.graphics.PixelFormat
import android.view.*
import android.widget.*

fun createMenu(c: Context, groups: List<Pair<String, List<View>>>): View {
    val prefs = c.getSharedPreferences("ms", Context.MODE_PRIVATE)
    val wm = c.getSystemService(WindowManager::class.java)
    val size = (44 * c.resources.displayMetrics.density).toInt()
    val menu = LinearLayout(c).apply { orientation = LinearLayout.VERTICAL }
    val logo = ImageView(c).apply { setImageResource(R.drawable.icon_bg) }
    val panel = LinearLayout(c).apply {
        orientation = LinearLayout.VERTICAL
        setBackgroundColor(Color.argb(220, 20, 10, 45))
        visibility = View.GONE
    }
    menu.addView(logo, LinearLayout.LayoutParams(size, size))
    menu.addView(panel, LinearLayout.LayoutParams(-2, -2))

    val boxes = groups.filter { it.second.isNotEmpty() }.map { (name, views) ->
        CheckBox(c).apply {
            text = name
            setTextColor(Color.WHITE)
            isChecked = true
            setOnCheckedChangeListener { _, on ->
                views.forEach { it.visibility = if (on) View.VISIBLE else View.GONE }
            }
        }
    }
    val all = Button(c).apply { text = "Sembunyikan semua" }
    all.setOnClickListener {
        val show = boxes.none { it.isChecked }
        boxes.forEach { it.isChecked = show }
        all.text = if (show) "Sembunyikan semua" else "Tampilkan semua"
    }
    boxes.forEach { panel.addView(it) }
    panel.addView(all)
    val pause = Button(c).apply { text = "Jeda live" }
    pause.setOnClickListener {
        val live = LiveService.current
        if (live == null) {
            Toast.makeText(c, "Tidak sedang live", Toast.LENGTH_SHORT).show()
        } else {
            val wasMuted = live.isMuted
            if (!wasMuted) live.toggleMute()
            panel.visibility = View.GONE
            val cover = LinearLayout(c).apply {
                orientation = LinearLayout.VERTICAL
                gravity = Gravity.CENTER
                setBackgroundColor(Color.rgb(20, 10, 45))
            }
            cover.addView(TextView(c).apply {
                text = "Sebentar ya, live dijeda"
                textSize = 24f
                setTextColor(Color.WHITE)
                gravity = Gravity.CENTER
                setPadding(32, 32, 32, 32)
            })
            cover.addView(Button(c).apply {
                text = "Lanjutkan"
                setOnClickListener {
                    wm.removeView(cover)
                    if (!wasMuted && live.isMuted) live.toggleMute()
                }
            }, LinearLayout.LayoutParams(-2, -2))
            wm.addView(cover, WindowManager.LayoutParams(-1, -1,
                WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE, PixelFormat.OPAQUE))
        }
    }
    panel.addView(pause)
    val end = Button(c).apply { text = "End live YouTube" }
    end.setOnClickListener {
        if (LiveService.current == null) {
            Toast.makeText(c, "Tidak sedang live", Toast.LENGTH_SHORT).show()
        } else if (end.text.toString() == "Ketuk lagi untuk akhiri") {
            c.stopService(android.content.Intent(c, LiveService::class.java))
            end.text = "End live YouTube"
        } else {
            end.text = "Ketuk lagi untuk akhiri"
            end.postDelayed({ end.text = "End live YouTube" }, 3000)
        }
    }
    panel.addView(end)

    val lp = WindowManager.LayoutParams(-2, -2, WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
        WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE, PixelFormat.TRANSLUCENT)
    lp.gravity = Gravity.TOP or Gravity.START
    lp.x = prefs.getInt("lx", 0)
    lp.y = prefs.getInt("ly", 500)
    var sx = 0f
    var sy = 0f
    var moved = false
    logo.setOnTouchListener { _, e ->
        if (e.action == MotionEvent.ACTION_DOWN) { sx = e.rawX - lp.x; sy = e.rawY - lp.y; moved = false }
        if (e.action == MotionEvent.ACTION_MOVE) {
            val x = (e.rawX - sx).toInt()
            val y = (e.rawY - sy).toInt()
            if (moved || Math.abs(x - lp.x) + Math.abs(y - lp.y) > 20) {
                moved = true
                lp.x = x; lp.y = y
                wm.updateViewLayout(menu, lp)
            }
        }
        if (e.action == MotionEvent.ACTION_UP) {
            if (moved) prefs.edit().putInt("lx", lp.x).putInt("ly", lp.y).apply()
            else panel.visibility = if (panel.visibility == View.GONE) View.VISIBLE else View.GONE
        }
        true
    }
    wm.addView(menu, lp)
    return menu
}
