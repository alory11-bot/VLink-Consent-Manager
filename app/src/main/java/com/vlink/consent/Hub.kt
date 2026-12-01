package com.vlink.consent

import android.content.Context
import fi.iki.elonen.NanoHTTPD
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.net.Inet4Address
import java.net.NetworkInterface
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.LinkedBlockingQueue
import java.util.concurrent.TimeUnit

class HubService : android.app.Service() {
    companion object {
        @Volatile var server: HubServer? = null
        fun start(c: Context) {
            androidx.core.content.ContextCompat.startForegroundService(c, android.content.Intent(c, HubService::class.java))
        }
    }

    override fun onBind(i: android.content.Intent?) = null

    override fun onCreate() {
        super.onCreate()
        EventLog.channel(this)
        startForeground(3103, Fg.build(this, "VLink", "مستر آماده"))
        server = HubServer(this).also { runCatching { it.start(5000, true) } }
    }

    override fun onDestroy() {
        runCatching { server?.stop() }
        server = null
        super.onDestroy()
    }
}

class HubServer(private val ctx: Context) : NanoHTTPD(8765) {
    private val store = SecureStore(ctx)
    private val queue = ConcurrentHashMap<String, LinkedBlockingQueue<String>>()

    fun push(deviceId: String, cmd: JSONObject) {
        queue.getOrPut(deviceId) { LinkedBlockingQueue() }.offer(cmd.toString())
    }

    fun devices(): List<JSONObject> = runCatching {
        val arr = JSONArray(store.get("devices") ?: "[]")
        (0 until arr.length()).map { arr.getJSONObject(it) }
    }.getOrDefault(emptyList())

    private fun saveDevice(id: String, name: String, token: String) {
        val arr = JSONArray(store.get("devices") ?: "[]")
        arr.put(JSONObject().put("id", id).put("name", name).put("token", token))
        store.put("devices", arr.toString())
    }

    private fun byToken(token: String?): String? =
        devices().firstOrNull { it.optString("token") == token }?.optString("id")

    private fun body(s: IHTTPSession): String {
        val n = s.headers["content-length"]?.toIntOrNull() ?: 0
        val b = ByteArray(n)
        var off = 0
        while (off < n) {
            val r = s.inputStream.read(b, off, n - off)
            if (r <= 0) break
            off += r
        }
        return String(b)
    }

    override fun serve(s: IHTTPSession): Response = try {
        when {
            s.uri == "/pair" && s.method == Method.POST -> pair(body(s))
            s.uri == "/event" && s.method == Method.POST -> {
                val dev = byToken(s.headers["x-token"]) ?: return denied()
                val j = JSONObject(body(s))
                EventLog.add(ctx, j.getString("kind"), j.optJSONObject("payload") ?: JSONObject())
                ok("{}")
            }
            s.uri == "/media" && s.method == Method.POST -> {
                val dev = byToken(s.headers["x-token"]) ?: return denied()
                val mime = s.headers["x-mime"] ?: "application/octet-stream"
                val dir = File(ctx.filesDir, "media").apply { mkdirs() }
                val f = File(dir, System.currentTimeMillis().toString() + "." + mime.substringAfter('/', "bin"))
                f.outputStream().use { s.inputStream.copyTo(it) }
                EventLog.add(ctx, if (mime.startsWith("video")) "video" else if (mime.startsWith("audio")) "audio" else "photo",
                    JSONObject().put("path", f.absolutePath).put("from", dev))
                ok("{}")
            }
            s.uri == "/cmd" && s.method == Method.GET -> {
                val dev = byToken(s.headers["x-token"]) ?: return denied()
                val wait = s.parameters["wait"]?.firstOrNull()?.toLongOrNull() ?: 25
                val c = queue.getOrPut(dev) { LinkedBlockingQueue() }.poll(wait, TimeUnit.SECONDS)
                    ?: return newFixedLengthResponse(Response.Status.NO_CONTENT, "text/plain", "")
                ok(c)
            }
            else -> newFixedLengthResponse(Response.Status.NOT_FOUND, "text/plain", "no")
        }
    } catch (e: Exception) {
        newFixedLengthResponse(Response.Status.INTERNAL_ERROR, "text/plain", e.message)
    }

    private fun pair(json: String): Response {
        val j = JSONObject(json)
        val code = j.optString("code")
        val saved = store.get("code") ?: ""
        val at = store.get("code_at")?.toLongOrNull() ?: 0L
        val valid = saved.isNotBlank() && saved == code &&
            System.currentTimeMillis() - at in 0L..300_000L
        if (!valid) return denied()

        val id = System.currentTimeMillis().toString(36)
        val token = java.util.UUID.randomUUID().toString().replace("-", "")
        saveDevice(id, j.optString("name", "device"), token)
        store.remove("code")
        return ok(JSONObject().put("deviceId", id).put("token", token).toString())
    }

    private fun ok(t: String) =
        newFixedLengthResponse(Response.Status.OK, "application/json", t)

    private fun denied() = newFixedLengthResponse(Response.Status.UNAUTHORIZED, "text/plain", "auth")

    companion object {
        fun lanIp(): String? = runCatching {
            NetworkInterface.getNetworkInterfaces().toList()
                .flatMap { it.inetAddresses.toList() }
                .firstOrNull { !it.isLoopbackAddress && it is Inet4Address }
                ?.hostAddress
        }.getOrNull()
    }
}
