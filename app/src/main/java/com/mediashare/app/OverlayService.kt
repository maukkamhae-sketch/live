package com.mediashare.app

import android.app.*
import android.content.Intent
import android.graphics.Color
import android.graphics.PixelFormat
import android.view.*
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.Button
import android.widget.FrameLayout

class OverlayService : Service() {
    private var root: FrameLayout? = null
    private var info: View? = null
    private var censor: View? = null
    private var music: MusicBar? = null
    private var views = listOf<WebView>()
    override fun onBind(intent: Intent?) = null

    override fun onStartCommand(intent: Intent?, flags: Int, id: Int): Int {
        val url = intent?.getStringExtra("url") ?: return START_NOT_STICKY
        getSystemService(NotificationManager::class.java)
            .createNotificationChannel(NotificationChannel("ms", "MediaShare", NotificationManager.IMPORTANCE_LOW))
        startForeground(1, Notification.Builder(this, "ms").setContentTitle("MediaShare aktif")
            .setSmallIcon(android.R.drawable.ic_media_play).build())
        val prefs = getSharedPreferences("ms", MODE_PRIVATE)
        val percent = prefs.getInt("size", 70)
        val full = prefs.getBoolean("full", false)
        val d = resources.displayMetrics.density * percent / 100f
        val locked = full || prefs.getBoolean("lock", false)
        val lp = WindowManager.LayoutParams(if (full) -1 else (320 * d).toInt(), if (full) -1 else (200 * d).toInt(),
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                (if (locked) WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE else 0), PixelFormat.TRANSLUCENT)
        lp.x = if (full) 0 else prefs.getInt("x", 0)
        lp.y = if (full) 0 else prefs.getInt("y", 0)
        if (locked) lp.alpha = 0.8f
        val wm = getSystemService(WindowManager::class.java)
        val view = FrameLayout(this)
        var dx = 0f
        var dy = 0f
        val words = org.json.JSONArray((prefs.getString("bad", "") ?: "").split(",")
            .map { it.trim().lowercase() }.filter { it.isNotEmpty() })
        val filter = """(function(w){function clean(){var t=document.createTreeWalker(document.body,4),n;
            while(n=t.nextNode()){var s=n.nodeValue;w.forEach(function(k){var i;
            while((i=s.toLowerCase().indexOf(k))>-1)s=s.slice(0,i)+'*'.repeat(k.length)+s.slice(i+k.length)});
            if(s!==n.nodeValue)n.nodeValue=s}}clean();
            new MutationObserver(clean).observe(document.body,{childList:true,subtree:true,characterData:true})})($words)"""
        val links = (listOf(url) + listOf("url2", "url3", "url4").map { prefs.getString(it, "") ?: "" }).filter { it.startsWith("https://") }
        views = links.map { link ->
            WebView(this).apply {
                settings.javaScriptEnabled = true
                settings.domStorageEnabled = true
                settings.mediaPlaybackRequiresUserGesture = false
                setBackgroundColor(Color.TRANSPARENT)
                setOnTouchListener { _, e ->
                    if (e.action == MotionEvent.ACTION_DOWN) { dx = e.rawX - lp.x; dy = e.rawY - lp.y }
                    if (e.action == MotionEvent.ACTION_MOVE) {
                        lp.x = (e.rawX - dx).toInt(); lp.y = (e.rawY - dy).toInt()
                        wm.updateViewLayout(view, lp)
                    }
                    if (e.action == MotionEvent.ACTION_UP) prefs.edit().putInt("x", lp.x).putInt("y", lp.y).apply()
                    true
                }
                webViewClient = object : WebViewClient() {
                    override fun onPageFinished(page: WebView, address: String) {
                        page.evaluateJavascript("document.documentElement.style.zoom='${percent / 100f}'", null)
                        page.evaluateJavascript(filter, null)
                    }
                }
                loadUrl(link)
                view.addView(this)
            }
        }
        view.setBackgroundColor(Color.argb(if (locked) 0 else 80, 0, 0, 0))
        wm.addView(view, lp)
        root = view
        music = MusicBar(this).also { it.show() }
        var hidden = false
        val scale = prefs.getInt("bsize", 100) / 100f
        val button = Button(this).apply {
            text = "SENSOR"
            textSize = 14f * scale
            minWidth = 0; minimumWidth = 0; minHeight = 0; minimumHeight = 0
            val pad = (12 * resources.displayMetrics.density * scale).toInt()
            setPadding(pad, pad, pad, pad)
        }
        button.setOnClickListener {
            hidden = !hidden
            views.forEachIndexed { i, page -> page.loadUrl(if (hidden) "about:blank" else links[i]) }
            view.visibility = if (hidden) View.GONE else View.VISIBLE
            button.text = if (hidden) "BUKA" else "SENSOR"
        }
        val bp = WindowManager.LayoutParams(-2, -2, WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE, PixelFormat.TRANSLUCENT)
        bp.gravity = Gravity.TOP or Gravity.START
        bp.x = prefs.getInt("bx", 0)
        bp.y = prefs.getInt("by", 300)
        var sx = 0f
        var sy = 0f
        var moved = false
        button.setOnTouchListener { _, e ->
            if (e.action == MotionEvent.ACTION_DOWN) { sx = e.rawX - bp.x; sy = e.rawY - bp.y; moved = false }
            if (e.action == MotionEvent.ACTION_MOVE) {
                val x = (e.rawX - sx).toInt()
                val y = (e.rawY - sy).toInt()
                if (moved || Math.abs(x - bp.x) + Math.abs(y - bp.y) > 20) {
                    moved = true
                    bp.x = x; bp.y = y
                    wm.updateViewLayout(button, bp)
                }
            }
            if (e.action == MotionEvent.ACTION_UP) {
                if (moved) prefs.edit().putInt("bx", bp.x).putInt("by", bp.y).apply() else button.performClick()
            }
            true
        }
        wm.addView(button, bp)
        censor = button
        info = createInfoBox(this, prefs.getBoolean("lock", false))
        return START_NOT_STICKY
    }

    override fun onDestroy() {
        root?.let { getSystemService(WindowManager::class.java).removeView(it) }
        info?.let { getSystemService(WindowManager::class.java).removeView(it) }
        info = null
        censor?.let { getSystemService(WindowManager::class.java).removeView(it) }
        censor = null
        music?.close()
        music = null
        views.forEach { it.destroy() }
        root = null
    }
}
