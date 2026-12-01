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
