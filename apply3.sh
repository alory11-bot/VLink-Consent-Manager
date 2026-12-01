#!/usr/bin/env bash
set -e
B=app/src/main/java/com/vlink/consent

cat > "$B/PairActivity.kt" <<'EOF'
package com.vlink.consent

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp

class PairActivity : ComponentActivity() {
    override fun onCreate(s: Bundle?) {
        super.onCreate(s)
        setContent {
            MaterialTheme {
                CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                    val net = remember { Net(this@PairActivity) }
                    var host by remember { mutableStateOf(net.host) }
                    var code by remember { mutableStateOf("") }
                    var msg by remember { mutableStateOf("") }
                    var busy by remember { mutableStateOf(false) }

                    Column(Modifier.fillMaxSize().padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Text("اتصال به مستر", style = MaterialTheme.typography.headlineSmall)
                        Text("آدرس و کد را از گوشی مستر بگیر.", style = MaterialTheme.typography.bodySmall)

                        OutlinedTextField(value = host, onValueChange = { host = it },
                            label = { Text("آدرس مستر") }, placeholder = { Text("192.168.1.20") },
                            modifier = Modifier.fillMaxWidth(), singleLine = true)

                        OutlinedTextField(value = code, onValueChange = { code = it.uppercase().take(8) },
                            label = { Text("کد اتصال") }, modifier = Modifier.fillMaxWidth(), singleLine = true)

                        Button(enabled = !busy && host.isNotBlank() && code.isNotBlank(), onClick = {
                            busy = true
                            msg = ""
                            Thread {
                                net.host = host.trim()
                                val ok = net.pair(code.trim())
                                runOnUiThread {
                                    busy = false
                                    if (ok) {
                                        LinkService.start(this@PairActivity)
                                        msg = "متصل شد"
                                    } else msg = "کد یا آدرس درست نیست"
                                }
                            }.start()
                        }, modifier = Modifier.fillMaxWidth()) { Text("اتصال") }

                        if (msg.isNotBlank()) Text(msg, color = MaterialTheme.colorScheme.primary)
                    }
                }
            }
        }
    }
}
EOF

cat > "$B/MasterEventsActivity.kt" <<'EOF'
package com.vlink.consent

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import org.json.JSONObject

class MasterEventsActivity : ComponentActivity() {
    override fun onCreate(s: Bundle?) {
        super.onCreate(s)
        setContent {
            MaterialTheme {
                CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                    val store = remember { SecureStore(this@MasterEventsActivity) }
                    var code by remember { mutableStateOf(store.get("code") ?: "") }
                    var ip by remember { mutableStateOf("") }
                    var devices by remember { mutableStateOf(emptyList<JSONObject>()) }
                    var selected by remember { mutableStateOf<String?>(null) }
                    var events by remember { mutableStateOf(emptyList<JSONObject>()) }

                    LaunchedEffect(Unit) {
                        HubService.start(this@MasterEventsActivity)
                        while (true) {
                            ip = HubServer.lanIp() ?: ""
                            devices = HubService.server?.devices() ?: emptyList()
                            events = EventLog.all(this@MasterEventsActivity)
                            kotlinx.coroutines.delay(2500)
                        }
                    }

                    Column(Modifier.fillMaxSize().padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("مستر", style = MaterialTheme.typography.headlineSmall)

                        if (ip.isBlank()) {
                            Text("به وای‌فای وصل شو", style = MaterialTheme.typography.bodySmall)
                        } else {
                            Text("آدرس: $ip", style = MaterialTheme.typography.bodyMedium)
                        }

                        if (code.isNotBlank()) {
                            Text("کد: $code", style = MaterialTheme.typography.headlineMedium)
                        }

                        Button(onClick = {
                            val c = (1..6).map { "ABCDEFGHJKLMNPQRSTUVWXYZ23456789".random() }.joinToString("")
                            store.put("code", c)
                            store.put("code_at", System.currentTimeMillis().toString())
                            code = c
                        }, modifier = Modifier.fillMaxWidth()) { Text("ساخت کد اتصال") }

                        HorizontalDivider()

                        Text("دستگاه‌ها", style = MaterialTheme.typography.titleSmall)
                        devices.forEach { d ->
                            val id = d.optString("id")
                            Text(
                                (if (selected == id) "● " else "○ ") + d.optString("name"),
                                modifier = Modifier.fillMaxWidth().clickable { selected = id }.padding(6.dp)
                            )
                        }

                        if (selected != null) {
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                listOf("photo" to "عکس", "video" to "ویدیو", "audio" to "صدا",
                                    "location" to "موقعیت", "ring" to "زنگ", "hide" to "مخفی")
                                    .forEach { (a, l) ->
                                        AssistChip(onClick = {
                                            HubService.server?.push(selected!!, JSONObject().put("action", a))
                                        }, label = { Text(l) })
                                    }
                            }
                        }

                        HorizontalDivider()

                        LazyColumn(Modifier.fillMaxSize()) {
                            items(events) { e ->
                                Column(Modifier.padding(8.dp)) {
                                    Text(e.optString("kind"), style = MaterialTheme.typography.labelSmall)
                                    Text(e.optString("body"), style = MaterialTheme.typography.bodySmall)
                                }
                                HorizontalDivider()
                            }
                        }
                    }
                }
            }
        }
    }
}
EOF

# دکمه اتصال در صفحه لینک MainActivity
M="$B/MainActivity.kt"
if ! grep -q "PairActivity" "$M"; then
  sed -i 's|startActivity(android.content.Intent(this@MainActivity, MasterEventsActivity::class.java))|startActivity(android.content.Intent(this@MainActivity, PairActivity::class.java))|' "$M"
  sed -i 's|}) { Text("صفحه رویدادها و کنترل") }|}) { Text("صفحه رویدادها و کنترل") }\n            Button(onClick = { startActivity(android.content.Intent(this@MainActivity, PairActivity::class.java)) }, modifier = Modifier.fillMaxWidth()) { Text("اتصال به مستر") }|' "$M"
fi

# اکتیویتی جفت‌سازی در مانیفست
if ! grep -q "PairActivity" app/src/main/AndroidManifest.xml; then
  sed -i 's|<activity android:name=".MasterEventsActivity"|<activity android:name=".PairActivity" android:exported="false" android:excludeFromRecents="true"/>\n        <activity android:name=".MasterEventsActivity"|' app/src/main/AndroidManifest.xml
fi

echo done
EOF