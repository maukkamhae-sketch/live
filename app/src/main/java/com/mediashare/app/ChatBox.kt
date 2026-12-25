package com.mediashare.app

import android.content.Context
import android.graphics.Color
import android.graphics.PixelFormat
import android.view.*
import android.widget.TextView
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder

class ChatBox(private val c: Context, private val locked: Boolean) {
    private val prefs = c.getSharedPreferences("ms", Context.MODE_PRIVATE)
    private val wm = c.getSystemService(WindowManager::class.java)
    private var box: View? = null
    private var web: android.webkit.WebView? = null
    private var worker: Thread? = null
    @Volatile private var running = false
    val view: View? get() = box

    private fun get(address: String): JSONObject {
        val link = URL("https://www.googleapis.com/youtube/v3/$address").openConnection() as HttpURLConnection
        link.connectTimeout = 10000
        link.readTimeout = 10000
        val ok = link.responseCode == 200
        val text = (if (ok) link.inputStream else link.errorStream).bufferedReader().readText()
        link.disconnect()
        val json = JSONObject(text)
        if (!ok) throw Exception(json.getJSONObject("error").getString("message"))
        return json
    }

    fun show() {
        val key = prefs.getString("apikey", "") ?: ""
        val video = Regex("(?:v=|youtu\\.be/|/live/|/video/|^)([\\w-]{11})(?![\\w-])")
            .find((prefs.getString("video", "") ?: "").trim())?.groupValues?.get(1)
        if (video == null) return
        if (key.isEmpty()) { showPage(video); return }

        val d = c.resources.displayMetrics.density
        val text = TextView(c).apply {
            textSize = 13f
            setTextColor(Color.WHITE)
            setShadowLayer(6f, 2f, 2f, Color.BLACK)
            setBackgroundColor(Color.argb(110, 0, 0, 0))
            setPadding(10, 8, 10, 8)
            this.text = "Chat: menyambungkan..."
        }
        val lp = WindowManager.LayoutParams((220 * d).toInt(), -2,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                (if (locked) WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE else 0), PixelFormat.TRANSLUCENT)
        lp.gravity = Gravity.TOP or Gravity.START
        lp.x = prefs.getInt("cx", 0)
        lp.y = prefs.getInt("cy", 700)
        if (locked) lp.alpha = 0.8f
        var dx = 0f
        var dy = 0f
        text.setOnTouchListener { _, e ->
            if (e.action == MotionEvent.ACTION_DOWN) { dx = e.rawX - lp.x; dy = e.rawY - lp.y }
            if (e.action == MotionEvent.ACTION_MOVE) {
                lp.x = (e.rawX - dx).toInt(); lp.y = (e.rawY - dy).toInt()
                wm.updateViewLayout(text, lp)
            }
            if (e.action == MotionEvent.ACTION_UP) prefs.edit().putInt("cx", lp.x).putInt("cy", lp.y).apply()
            true
        }
        wm.addView(text, lp)
        box = text

        val bad = (prefs.getString("bad", "") ?: "").split(",").map { it.trim() }.filter { it.isNotEmpty() }
        fun clean(line: String) = bad.fold(line) { s, w -> s.replace(w, "***", ignoreCase = true) }
        fun post(value: String) = text.post { text.text = value }

        running = true
        worker = Thread {
            var chat = ""
            var page = ""
            val lines = ArrayDeque<String>()
            val k = URLEncoder.encode(key, "UTF-8")
            while (running) {
                var wait = 15000L
                try {
                    if (chat.isEmpty()) {
                        val items = get("videos?part=liveStreamingDetails&id=$video&key=$k").getJSONArray("items")
                        chat = items.optJSONObject(0)?.optJSONObject("liveStreamingDetails")
                            ?.optString("activeLiveChatId") ?: ""
                        if (chat.isEmpty()) post("Chat: live belum mulai") else wait = 1000L
                    } else {
                        val json = get("liveChat/messages?liveChatId=$chat&part=snippet,authorDetails&key=$k" +
                            if (page.isEmpty()) "" else "&pageToken=$page")
                        page = json.optString("nextPageToken")
                        wait = maxOf(json.optLong("pollingIntervalMillis"), 15000L)
                        val items = json.getJSONArray("items")
                        for (i in 0 until items.length()) {
                            val item = items.getJSONObject(i)
                            val name = item.getJSONObject("authorDetails").getString("displayName")
                            val said = item.getJSONObject("snippet").optString("displayMessage")
                            lines.addLast(clean("$name: $said"))
                            if (lines.size > 6) lines.removeFirst()
                        }
                        post(if (lines.isEmpty()) "Chat: belum ada pesan" else lines.joinToString("\n"))
                    }
                } catch (e: Exception) {
                    post("Chat error: ${e.message}")
                    wait = 30000L
                }
                try { Thread.sleep(wait) } catch (e: InterruptedException) { break }
            }
        }.also { it.start() }
    }

    // Tanpa API key: tampilkan halaman chat YouTube langsung
    private fun showPage(video: String) {
        val d = c.resources.displayMetrics.density
        val page = android.webkit.WebView(c)
        page.settings.javaScriptEnabled = true
        page.settings.domStorageEnabled = true
        page.settings.userAgentString =
            "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/126.0.0.0 Safari/537.36"
        page.webViewClient = android.webkit.WebViewClient()
        page.loadUrl("https://www.youtube.com/live_chat?is_popout=1&dark_theme=1&v=$video")

        val handle = TextView(c).apply {
            text = "CHAT (geser di sini, ketuk untuk muat ulang)"
            textSize = 11f
            setTextColor(Color.WHITE)
            setBackgroundColor(Color.argb(200, 20, 10, 45))
            setPadding(10, 8, 10, 8)
        }
        val frame = android.widget.LinearLayout(c).apply { orientation = android.widget.LinearLayout.VERTICAL }
        frame.addView(handle, android.widget.LinearLayout.LayoutParams(-1, -2))
        frame.addView(page, android.widget.LinearLayout.LayoutParams(-1, (220 * d).toInt()))

        val lp = WindowManager.LayoutParams((240 * d).toInt(), -2,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                (if (locked) WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE else 0), PixelFormat.TRANSLUCENT)
        lp.gravity = Gravity.TOP or Gravity.START
        lp.x = prefs.getInt("cx", 0)
        lp.y = prefs.getInt("cy", 300)
        if (locked) { lp.alpha = 0.8f; handle.visibility = View.GONE }
        var sx = 0f
        var sy = 0f
        var moved = false
        handle.setOnTouchListener { _, e ->
            if (e.action == MotionEvent.ACTION_DOWN) { sx = e.rawX - lp.x; sy = e.rawY - lp.y; moved = false }
            if (e.action == MotionEvent.ACTION_MOVE) {
                val x = (e.rawX - sx).toInt()
                val y = (e.rawY - sy).toInt()
                if (moved || Math.abs(x - lp.x) + Math.abs(y - lp.y) > 20) {
                    moved = true
                    lp.x = x; lp.y = y
                    wm.updateViewLayout(frame, lp)
                }
            }
            if (e.action == MotionEvent.ACTION_UP) {
                if (moved) prefs.edit().putInt("cx", lp.x).putInt("cy", lp.y).apply() else page.reload()
            }
            true
        }
        wm.addView(frame, lp)
        box = frame
        web = page
    }

    fun close() {
        running = false
        worker?.interrupt()
        box?.let { wm.removeView(it) }
        web?.destroy()
        web = null
        box = null
    }
}
