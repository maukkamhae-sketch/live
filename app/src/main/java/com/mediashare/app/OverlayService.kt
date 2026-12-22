package com.mediashare.app

import android.app.*
import android.content.Intent
import android.graphics.Color
import android.graphics.PixelFormat
import android.view.*
import android.webkit.WebView

class OverlayService : Service() {
    private var web: WebView? = null
    override fun onBind(intent: Intent?) = null

    override fun onStartCommand(intent: Intent?, flags: Int, id: Int): Int {
        val url = intent?.getStringExtra("url") ?: return START_NOT_STICKY
        getSystemService(NotificationManager::class.java)
            .createNotificationChannel(NotificationChannel("ms", "MediaShare", NotificationManager.IMPORTANCE_LOW))
        startForeground(1, Notification.Builder(this, "ms").setContentTitle("MediaShare aktif")
            .setSmallIcon(android.R.drawable.ic_media_play).build())
        val d = resources.displayMetrics.density
        val lp = WindowManager.LayoutParams((320 * d).toInt(), (200 * d).toInt(),
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE, PixelFormat.TRANSLUCENT)
        val wm = getSystemService(WindowManager::class.java)
        val view = WebView(this)
        view.settings.javaScriptEnabled = true; view.settings.domStorageEnabled = true
        view.settings.mediaPlaybackRequiresUserGesture = false
        view.setBackgroundColor(Color.argb(80, 0, 0, 0))
        var dx = 0f
        var dy = 0f
        view.setOnTouchListener { _, e ->
            if (e.action == MotionEvent.ACTION_DOWN) { dx = e.rawX - lp.x; dy = e.rawY - lp.y }
            if (e.action == MotionEvent.ACTION_MOVE) {
                lp.x = (e.rawX - dx).toInt(); lp.y = (e.rawY - dy).toInt()
                wm.updateViewLayout(view, lp)
            }
            true
        }
        view.loadUrl(url)
        wm.addView(view, lp)
        web = view
        return START_NOT_STICKY
    }

    override fun onDestroy() {
        web?.let { getSystemService(WindowManager::class.java).removeView(it); it.destroy() }
        web = null
    }
}
