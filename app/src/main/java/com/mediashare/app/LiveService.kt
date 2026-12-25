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
    private var since = 0L
    private var speed = 0L
    private var muted = false
    private var mix: MicMix? = null

    companion object {
        var current: LiveService? = null
        var lastMessage = "Belum live"
    }

    fun describe(): String {
        if (since == 0L) return "Menyambungkan..."
        val t = (android.os.SystemClock.elapsedRealtime() - since) / 1000
        return "LIVE %02d:%02d:%02d  |  %d kbps%s".format(t / 3600, t / 60 % 60, t % 60, speed,
            if (muted) "  |  SUARA MATI" else "")
    }

    val isMuted get() = muted

    fun toggleMute() {
        val s = stream ?: return
        muted = !muted
        mix?.muted = muted
        if (muted) s.disableAudio() else s.enableAudio()
    }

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
        val level = intent.getIntExtra("quality", 1)
        val long = listOf(854, 1280, 1920)[level]
        val short = listOf(480, 720, 1080)[level]
        val rate = listOf(1200, 2500, 4500)[level]
        val tall = intent.getBooleanExtra("tall", false)
        val video = display.prepareVideo(if (tall) short else long, if (tall) long else short, 30,
            rate * 1000, 0, resources.displayMetrics.densityDpi)
        if (intent.getBooleanExtra("mic", false) && Build.VERSION.SDK_INT >= 29) {
            mix = MicMix().also { it.start(); display.setCustomAudioEffect(it) }
        }
        val audio = if (Build.VERSION.SDK_INT >= 29) display.prepareInternalAudio(128 * 1000, 44100, true)
        else display.prepareAudio(128 * 1000, 44100, true)
        stream = display
        current = this
        lastMessage = "Menyambungkan..."
        if (video && audio) display.startStream(url) else {
            show("HP tidak mendukung pengaturan live ini")
            stopSelf()
        }
        return START_NOT_STICKY
    }

    private fun show(text: String) {
        lastMessage = text
        Handler(Looper.getMainLooper()).post { Toast.makeText(applicationContext, text, Toast.LENGTH_LONG).show() }
    }

    override fun onDestroy() {
        stream?.stopStream()
        stream = null
        current = null
        mix?.release()
        mix = null
        if (since != 0L) lastMessage = "Live selesai"
    }

    override fun onConnectionStarted(url: String) {}
    override fun onConnectionSuccess() {
        since = android.os.SystemClock.elapsedRealtime()
        show("Live tersambung")
    }
    override fun onConnectionFailed(reason: String) { show("Gagal: $reason"); stopSelf() }
    override fun onNewBitrate(bitrate: Long) { speed = bitrate / 1000 }
    override fun onDisconnect() = show("Live terputus")
    override fun onAuthError() = show("Stream key ditolak")
    override fun onAuthSuccess() {}
}
