package com.vlink.consent

import android.app.Service
import android.content.Context
import android.content.Intent
import android.os.IBinder
import org.json.JSONObject

class LinkService : Service() {
    companion object {
        @Volatile var running = false
        fun start(c: Context) {
            androidx.core.content.ContextCompat.startForegroundService(c, Intent(c, LinkService::class.java))
        }
    }

    private var alive = true

    override fun onBind(i: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        running = true
        EventLog.channel(this)
        startForeground(3100, Fg.build(this, "VLink", "متصل"))
        Thread { loop() }.start()
    }

    private fun loop() {
        val net = Net(this)
        val out = Outbox(this)
        while (alive) {
            if (net.host.isBlank() || net.token.isBlank()) { Thread.sleep(4000); continue }
            val raw = net.get("cmd?wait=25", 35000)
            if (raw.isNullOrBlank()) { Thread.sleep(1200); continue }
            runCatching {
                val j = JSONObject(raw)
                Cmd.run(this, j.optString("action"), j.optJSONObject("args") ?: JSONObject())
            }
        }
    }

    override fun onDestroy() { alive = false; running = false; super.onDestroy() }
}
