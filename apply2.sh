#!/usr/bin/env bash
set -e
B=app/src/main/java/com/vlink/consent

cat > "$B/Hub.kt" <<'EOF'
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
EOF

cat > "$B/Net.kt" <<'EOF'
package com.vlink.consent

import android.content.Context
import java.net.HttpURLConnection
import java.net.URL

class Net(ctx: Context) {
    private val store = SecureStore(ctx)

    var host: String
        get() = store.get("host") ?: ""
        set(v) { store.put("host", v) }

    var token: String
        get() = store.get("token") ?: ""
        set(v) { store.put("token", v) }

    var deviceId: String
        get() = store.get("device_id") ?: ""
        set(v) { store.put("device_id", v) }

    val key: ByteArray
        get() {
            val saved = store.get("link_key") ?: ""
            if (saved.isNotBlank()) return Crypto.unb64(saved)
            val k = Crypto.newKey()
            store.put("link_key", Crypto.b64(k))
            return k
        }

    fun post(path: String, body: ByteArray, mime: String): Boolean = runCatching {
        val c = URL("http://" + host + ":8765/" + path).openConnection() as HttpURLConnection
        c.requestMethod = "POST"
        c.connectTimeout = 6000
        c.readTimeout = 25000
        c.doOutput = true
        c.setRequestProperty("x-token", token)
        c.setRequestProperty("x-mime", mime)
        c.outputStream.use { it.write(body) }
        val ok = c.responseCode in 200..299
        c.disconnect()
        ok
    }.getOrDefault(false)

    fun get(path: String, timeoutMs: Int): String? = runCatching {
        val c = URL("http://" + host + ":8765/" + path).openConnection() as HttpURLConnection
        c.connectTimeout = 6000
        c.readTimeout = timeoutMs
        c.setRequestProperty("x-token", token)
        if (c.responseCode != 200) { c.disconnect(); return null }
        val t = c.inputStream.bufferedReader().readText()
        c.disconnect()
        t
    }.getOrNull()

    fun pair(code: String): Boolean = runCatching {
        val c = URL("http://" + host + ":8765/pair").openConnection() as HttpURLConnection
        c.requestMethod = "POST"
        c.connectTimeout = 6000
        c.readTimeout = 15000
        c.doOutput = true
        c.outputStream.use { it.write(org.json.JSONObject().put("code", code)
            .put("name", android.os.Build.MODEL).toString().toByteArray()) }
        if (c.responseCode != 200) { c.disconnect(); return false }
        val j = org.json.JSONObject(c.inputStream.bufferedReader().readText())
        c.disconnect()
        deviceId = j.getString("deviceId")
        token = j.getString("token")
        true
    }.getOrDefault(false)
}
EOF

cat > "$B/Outbox.kt" <<'EOF'
package com.vlink.consent

import android.content.Context
import org.json.JSONObject
import java.io.File

class Outbox(private val ctx: Context) {
    private val dir = File(ctx.filesDir, "outbox").apply { mkdirs() }
    private val net = Net(ctx)

    fun put(kind: String, payload: JSONObject, media: File? = null, mime: String? = null) {
        val env = JSONObject().put("kind", kind).put("payload", payload)
        if (media != null && media.exists()) env.put("media", media.absolutePath).put("mime", mime)
        File(dir, System.currentTimeMillis().toString() + "_" + kind + ".bin")
            .writeBytes(Crypto.seal(net.key, env.toString().toByteArray()))
        flush()
    }

    fun flush() {
        if (net.host.isBlank() || net.token.isBlank()) return
        Thread {
            for (f in (dir.listFiles()?.sortedBy { it.name } ?: emptyList())) {
                val env = Crypto.open(net.key, f.readBytes())
                    ?.let { runCatching { JSONObject(String(it)) }.getOrNull() }
                if (env == null) { f.delete(); continue }

                val media = env.optString("media").ifBlank { null }
                val ok = if (media != null) {
                    val mf = File(media)
                    if (!mf.exists()) { f.delete(); continue }
                    net.post("media", mf.readBytes(), env.optString("mime", "application/octet-stream"))
                        .also { if (it) mf.delete() }
                } else {
                    net.post("event", JSONObject().put("kind", env.getString("kind"))
                        .put("payload", env.getJSONObject("payload")).toString().toByteArray(),
                        "application/json")
                }
                if (ok) f.delete() else break
            }
        }.start()
    }
}
EOF

cat > "$B/LinkService.kt" <<'EOF'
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
EOF

# وابستگی
if ! grep -q nanohttpd app/build.gradle.kts; then
  sed -i '/testImplementation("junit:junit:4.13.2")/i\    implementation("org.nanohttpd:nanohttpd:2.3.1")' app/build.gradle.kts
fi

# سرویس هاب در مانیفست
if ! grep -q "HubService" app/src/main/AndroidManifest.xml; then
  sed -i 's|<service android:name=".LinkService"|<service android:name=".HubService" android:exported="false" android:foregroundServiceType="dataSync"/>\n        <service android:name=".LinkService"|' app/src/main/AndroidManifest.xml
fi

echo done