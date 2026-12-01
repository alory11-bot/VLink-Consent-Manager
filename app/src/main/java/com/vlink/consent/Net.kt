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
