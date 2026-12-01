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
