package com.mediashare.app

import android.app.*
import android.content.Intent
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.widget.Toast
import com.pedro.common.ConnectChecker
import com.pedro.library.rtmp.RtmpDisplay

class LiveService : Service(), ConnectChecker {
    private var stream: RtmpDisplay? = null
    override fun onBind(intent: Intent?) = null

    @Suppress("DEPRECATION")
    override fun onStartCommand(intent: Intent?, flags: Int, id: Int): Int {
        getSystemService(NotificationManager::class.java)
            .createNotificationChannel(NotificationChannel("live", "Live", NotificationManager.IMPORTANCE_LOW))
        startForeground(2, Notification.Builder(this, "live").setContentTitle("Live berjalan")
            .setSmallIcon(android.R.drawable.presence_video_online).build())
        val url = intent?.getStringExtra("url")
        val data = intent?.getParcelableExtra<Intent>("data")
        if (url == null || data == null || stream != null) return START_NOT_STICKY

        val display = RtmpDisplay(baseContext, true, this)
        display.setIntentResult(intent.getIntExtra("code", 0), data)
        val video = display.prepareVideo(1280, 720, 30, 2500 * 1000, 0, resources.displayMetrics.densityDpi)
        val audio = if (!intent.getBooleanExtra("mic", false) && Build.VERSION.SDK_INT >= 29)
            display.prepareInternalAudio(128 * 1000, 44100, true)
        else display.prepareAudio(128 * 1000, 44100, true)
        stream = display
        if (video && audio) display.startStream(url) else {
            show("HP tidak mendukung pengaturan live ini")
            stopSelf()
        }
        return START_NOT_STICKY
    }

    private fun show(text: String) {
        Handler(Looper.getMainLooper()).post { Toast.makeText(applicationContext, text, Toast.LENGTH_LONG).show() }
    }

    override fun onDestroy() {
        stream?.stopStream()
        stream = null
    }

    override fun onConnectionStarted(url: String) {}
    override fun onConnectionSuccess() = show("Live tersambung")
    override fun onConnectionFailed(reason: String) { show("Gagal: $reason"); stopSelf() }
    override fun onNewBitrate(bitrate: Long) {}
    override fun onDisconnect() = show("Live terputus")
    override fun onAuthError() = show("Stream key ditolak")
    override fun onAuthSuccess() {}
}
