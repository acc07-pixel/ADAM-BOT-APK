package com.scalp

import android.app.Activity
import android.os.*
import android.view.WindowManager
import android.widget.TextView
import okhttp3.*
import org.json.*
import java.util.concurrent.TimeUnit

class MainActivity : Activity() {
    private val client = OkHttpClient.Builder().pingInterval(15, TimeUnit.SECONDS).build()
    private val ui = Handler(Looper.getMainLooper())
    private val engine = Engine()
    private lateinit var text: TextView
    private var socket: WebSocket? = null

    override fun onCreate(b: Bundle?) {
        super.onCreate(b)
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        text = TextView(this).apply { textSize = 20f; setPadding(48, 96, 48, 48); text = "جاري الاتصال..." }
        setContentView(text)
    }

    override fun onStart() { super.onStart(); connect() }
    override fun onStop() { socket?.cancel(); socket = null; ui.removeCallbacksAndMessages(null); super.onStop() }

    private fun connect() {
        val req = Request.Builder().url("wss://stream.binance.com:9443/ws/btcusdt@depth10@100ms").build()
        socket = client.newWebSocket(req, object : WebSocketListener() {
            override fun onMessage(ws: WebSocket, msg: String) {
                ui.post {
                    if (ws !== socket) return@post
                    try {
                        val j = JSONObject(msg)
                        text.text = "تداول ورقي BTC/USDT\n\n" + engine.onBook(
                            levels(j.getJSONArray("bids")), levels(j.getJSONArray("asks")), SystemClock.elapsedRealtime())
                    } catch (e: JSONException) { text.text = "خطأ في البيانات: ${e.message}" }
                }
            }
            override fun onFailure(ws: WebSocket, t: Throwable, r: Response?) = retry(ws, t.message)
            override fun onClosing(ws: WebSocket, code: Int, reason: String) { ws.close(1000, null); retry(ws, reason) }
        })
    }

    private fun retry(ws: WebSocket, why: String?) {
        ui.post {
            if (ws !== socket) return@post
            socket = null
            text.text = "انقطع الاتصال: $why\nإعادة المحاولة..."
            ui.postDelayed({ connect() }, 3000)
        }
    }

    private fun levels(a: JSONArray) = List(a.length()) {
        val l = a.getJSONArray(it); l.getString(0).toDouble() to l.getString(1).toDouble()
    }
}
