package com.vlink.consent

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.ui.graphics.Brush
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import org.json.JSONArray
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private val Ink = Color(0xFFF2F7FF)
private val Muted = Color(0xFFB7C8DF)
private val Brand = Color(0xFF2864D8)
private val Canvas = Color(0xFF0B1428)
private val GlassLine = Color(0x35FFFFFF)
private val Mint = Color(0xFF174E4A)
private val Amber = Color(0xFF62491F)
private val Navy = Color(0xFF10243A)
private val Line = Color(0x45FFFFFF)

class MainActivity : ComponentActivity() {
    private lateinit var store: SecureStore

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        store = SecureStore(this)
        setContent {
            val colors = darkColorScheme(
                primary = Color(0xFF83B7FF),
                onPrimary = Color(0xFF0B1B31),
                background = Canvas,
                surface = Color(0xFF172943),
                onSurface = Color(0xFFF2F7FF),
                secondary = Color(0xFF75E0C2),
                outline = Color(0xFF526B8C)
            )
            MaterialTheme(colorScheme = colors) {
                CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                    VLinkScreen()
                }
            }
        }
    }

    private fun readEvents(): List<AuditEvent> = runCatching {
        val array = JSONArray(store.get("audit") ?: "[]")
        (0 until array.length()).map { i ->
            val item = array.getJSONObject(i)
            AuditEvent(item.getLong("at"), item.getString("action"), item.getString("detail"))
        }.takeLast(30).reversed()
    }.getOrDefault(emptyList())

    private fun addEvent(action: String, detail: String) {
        val all = readEvents().reversed().toMutableList()
        all += AuditEvent(System.currentTimeMillis(), action, detail)
        val json = JSONArray()
        all.takeLast(30).forEach { event ->
            json.put(JSONObject().put("at", event.at).put("action", event.action).put("detail", event.detail))
        }
        store.put("audit", json.toString())
    }

    @Composable
    private fun VLinkScreen() {
        var role by remember { mutableStateOf(store.get("role") ?: "") }
        var code by remember { mutableStateOf("") }
        var invite by remember { mutableStateOf(store.get("invite") ?: "") }
        var inviteAt by remember { mutableLongStateOf(store.get("invite_at")?.toLongOrNull() ?: 0L) }
        var companion by remember { mutableStateOf(store.get("companion") ?: "") }
        var consent by remember { mutableStateOf(store.get("consent") == "yes") }
        var events by remember { mutableStateOf(readEvents()) }
        var showConsent by remember { mutableStateOf(false) }
        var showRolePicker by remember { mutableStateOf(role.isBlank()) }
        var label by remember { mutableStateOf("") }
        var message by remember { mutableStateOf("") }
        var selectedPage by remember { mutableStateOf("home") }
        var relayField by remember { mutableStateOf(Net(this@MainActivity).relay) }
        var tokenField by remember { mutableStateOf(Net(this@MainActivity).token) }
        val clipboard = LocalClipboardManager.current

        fun log(action: String, detail: String) {
            addEvent(action, detail)
            events = readEvents()
        }

        val isInviteValid = invite.isNotBlank() &&
            PairingCode.isValidForWindow(invite, inviteAt, System.currentTimeMillis())

        Surface(Modifier.fillMaxSize(), color = Canvas) {
            Box(Modifier.fillMaxSize().background(Brush.linearGradient(listOf(Color(0xFF0A1428), Color(0xFF142B4B), Color(0xFF17213C))))) {
            Column(
                Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 18.dp, vertical = 18.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Box(
                        Modifier.size(52.dp).clip(RoundedCornerShape(17.dp)).background(Brush.linearGradient(listOf(Color(0xFF66DCC6), Color(0xFF538CFF)))),
                        contentAlignment = Alignment.Center
                    ) { Text("V", color = Color.White, fontWeight = FontWeight.Black, style = MaterialTheme.typography.headlineMedium) }
                    Column(Modifier.weight(1f)) {
                        Text("VLink", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.ExtraBold, color = Color.White)
                        Text("DEVICE TRUST & CONTROL  Ã¢â‚¬Â¢  Ã™â€¦Ã˜Â¯Ã›Å’Ã˜Â±Ã›Å’Ã˜Âª Ã˜Â§Ã™â€¦Ã™â€  Ã˜Â¯Ã˜Â³Ã˜ÂªÃšÂ¯Ã˜Â§Ã™â€¡", style = MaterialTheme.typography.labelSmall, color = Color(0xFFB9C9E0))
                    }
                    StatusPill(if (consent) "Ã˜Â±Ã˜Â¶Ã˜Â§Ã›Å’Ã˜Âª Ã™ÂÃ˜Â¹Ã˜Â§Ã™â€ž" else "Ã˜Â¨Ã˜Â¯Ã™Ë†Ã™â€  Ã˜Â§Ã˜ÂªÃ˜ÂµÃ˜Â§Ã™â€ž", if (consent) Mint else Amber)
                }

                Card(
                    shape = RoundedCornerShape(26.dp),
                    colors = CardDefaults.cardColors(containerColor = Color.Transparent),
                    elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
                    modifier = Modifier.fillMaxWidth().background(
                        Brush.linearGradient(listOf(Color(0xFF27527A), Color(0xFF17324F), Color(0xFF1A2944))),
                        RoundedCornerShape(26.dp)
                    ).border(1.dp, Color(0x44FFFFFF), RoundedCornerShape(26.dp))
                ) {
                    Column(Modifier.fillMaxWidth().padding(20.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text(if (role == "controller") "Ã™â€¦Ã˜Â±ÃšÂ©Ã˜Â² ÃšÂ©Ã™â€ Ã˜ÂªÃ˜Â±Ã™â€ž Ã™â€¦Ã˜Â³Ã˜ÂªÃ˜Â±" else if (role == "companion") "Ã™Â¾Ã™â€ Ã™â€ž Ã™â€¡Ã™â€¦Ã˜Â±Ã˜Â§Ã™â€¡ Ã˜Â§Ã˜Â³Ã™â€žÃ›Å’Ã™Ë†" else "Ã™â€¦Ã˜Â¯Ã›Å’Ã˜Â±Ã›Å’Ã˜Âª Ã˜Â§Ã˜Â±Ã˜ÂªÃ˜Â¨Ã˜Â§Ã˜Â· Ã˜Â¯Ã˜Â³Ã˜ÂªÃšÂ¯Ã˜Â§Ã™â€¡Ã¢â‚¬Å’Ã™â€¡Ã˜Â§", color = Color.White, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.headlineSmall)
                        Text(
                            if (role == "controller") "Ã˜Â¯Ã˜Â¹Ã™Ë†Ã˜Âª Ã™Ë† Ã™â€¦Ã˜Â¯Ã›Å’Ã˜Â±Ã›Å’Ã˜Âª Ã˜Â¯Ã˜Â³Ã˜ÂªÃšÂ¯Ã˜Â§Ã™â€¡Ã¢â‚¬Å’Ã™â€¡Ã˜Â§Ã›Å’ Ã™â€¡Ã™â€¦Ã˜Â±Ã˜Â§Ã™â€¡ Ã˜Â¯Ã˜Â± Ã›Å’ÃšÂ© Ã™ÂÃ˜Â¶Ã˜Â§Ã›Å’ Ã˜Â§Ã™â€¦Ã™â€  Ã™Ë† Ã˜Â´Ã™ÂÃ˜Â§Ã™Â." else if (role == "companion") "Ã™Ë†Ã˜Â¶Ã˜Â¹Ã›Å’Ã˜Âª Ã™â€¦Ã˜Â´Ã˜Â§Ã˜Â±ÃšÂ©Ã˜Âª Ã™Ë† Ã˜Â±Ã˜Â¶Ã˜Â§Ã›Å’Ã˜Âª Ã˜Â¯Ã˜Â³Ã˜ÂªÃšÂ¯Ã˜Â§Ã™â€¡ Ã˜Â¯Ã˜Â± Ã˜Â§Ã˜Â®Ã˜ÂªÃ›Å’Ã˜Â§Ã˜Â± Ã˜ÂµÃ˜Â§Ã˜Â­Ã˜Â¨ Ã˜Â¢Ã™â€  Ã˜Â¨Ã˜Â§Ã™â€šÃ›Å’ Ã™â€¦Ã›Å’Ã¢â‚¬Å’Ã™â€¦Ã˜Â§Ã™â€ Ã˜Â¯." else "Ã˜Â§Ã˜ÂªÃ˜ÂµÃ˜Â§Ã™â€ž Ã˜Â§Ã™â€¦Ã™â€ Ã˜Å’ ÃšÂ©Ã™â€ Ã˜ÂªÃ˜Â±Ã™â€ž Ã˜Â´Ã™ÂÃ˜Â§Ã™Â Ã™Ë† Ã˜Â§Ã˜Â®Ã˜ÂªÃ›Å’Ã˜Â§Ã˜Â± Ã™â€¡Ã™â€¦Ã›Å’Ã˜Â´ÃšÂ¯Ã›Å’ Ã˜ÂµÃ˜Â§Ã˜Â­Ã˜Â¨ Ã˜Â¯Ã˜Â³Ã˜ÂªÃšÂ¯Ã˜Â§Ã™â€¡.",
                            color = Color(0xFFD8E2F0), style = MaterialTheme.typography.bodyMedium
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            MetricChip("Ã›Â³Ã›Â°", "Ã˜Â±Ã™Ë†Ã›Å’Ã˜Â¯Ã˜Â§Ã˜Â¯ Ã˜Â§Ã˜Â®Ã›Å’Ã˜Â±")
                            MetricChip("Ã›Âµ Ã˜Â¯Ã™â€šÃ›Å’Ã™â€šÃ™â€¡", "Ã˜Â§Ã˜Â¹Ã˜ÂªÃ˜Â¨Ã˜Â§Ã˜Â± Ã˜Â¯Ã˜Â¹Ã™Ë†Ã˜Âª")
                        }
                    }
                }

                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    PageChip("Ã˜Â®Ã˜Â§Ã™â€ Ã™â€¡", selectedPage == "home", Modifier.weight(1f)) { selectedPage = "home" }
                    PageChip("Ã˜Â§Ã˜ÂªÃ˜ÂµÃ˜Â§Ã™â€ž", selectedPage == "link", Modifier.weight(1f)) { selectedPage = "link" }
                    PageChip("Ã˜Â±Ã™Ë†Ã›Å’Ã˜Â¯Ã˜Â§Ã˜Â¯Ã™â€¡Ã˜Â§", selectedPage == "events", Modifier.weight(1f)) { selectedPage = "events" }
                    PageChip("Ã˜Â¯Ã˜Â±Ã˜Â¨Ã˜Â§Ã˜Â±Ã™â€¡", selectedPage == "about", Modifier.weight(1f)) { selectedPage = "about" }
                }

                when (selectedPage) {
                    "home" -> {
                        GlassPanel {
                            Row(Modifier.fillMaxWidth().padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                    Text(if (role == "controller") "Ã˜Â­Ã˜Â§Ã™â€žÃ˜Âª Ã™â€¦Ã˜Â³Ã˜ÂªÃ˜Â±" else "Ã˜Â­Ã˜Â§Ã™â€žÃ˜Âª Ã˜Â§Ã˜Â³Ã™â€žÃ›Å’Ã™Ë†", color = Color.White, fontWeight = FontWeight.Bold)
                                    Text(if (role == "controller") "Ã™â€¦Ã˜Â¯Ã›Å’Ã˜Â±Ã›Å’Ã˜Âª Ã˜Â¯Ã˜Â¹Ã™Ë†Ã˜ÂªÃ¢â‚¬Å’Ã™â€¡Ã˜Â§ Ã™Ë† Ã˜Â¯Ã˜Â³Ã˜ÂªÃšÂ¯Ã˜Â§Ã™â€¡Ã¢â‚¬Å’Ã™â€¡Ã˜Â§Ã›Å’ Ã™â€¡Ã™â€¦Ã˜Â±Ã˜Â§Ã™â€¡" else "Ã™Â¾Ã›Å’Ã™Ë†Ã˜Â³Ã˜ÂªÃ™â€  Ã˜Â¢ÃšÂ¯Ã˜Â§Ã™â€¡Ã˜Â§Ã™â€ Ã™â€¡ Ã˜Â¨Ã™â€¡ Ã›Å’ÃšÂ© ÃšÂ©Ã™â€ Ã˜ÂªÃ˜Â±Ã™â€žÃ¢â‚¬Å’ÃšÂ©Ã™â€ Ã™â€ Ã˜Â¯Ã™â€¡", color = Color(0xFFB9C9E0), style = MaterialTheme.typography.bodySmall)
                                }
                                OutlinedButton(onClick = { showRolePicker = true }, shape = RoundedCornerShape(14.dp)) { Text("Ã˜ÂªÃ˜ÂºÃ›Å’Ã›Å’Ã˜Â± Ã™â€ Ã™â€šÃ˜Â´") }
                            }
                        }

                        if (role == "controller") {
                            SectionTitle("Ã˜Â¯Ã˜Â¹Ã™Ë†Ã˜ÂªÃ¢â‚¬Å’Ã™â€ Ã˜Â§Ã™â€¦Ã™â€¡ Ã›Å’ÃšÂ©Ã¢â‚¬Å’Ã˜Â¨Ã˜Â§Ã˜Â±Ã™â€¦Ã˜ÂµÃ˜Â±Ã™Â", "ÃšÂ©Ã˜Â¯ Ã™â€¦Ã˜Â­Ã™â€žÃ›Å’ Ã˜Â¨Ã˜Â§ Ã˜Â§Ã˜Â¹Ã˜ÂªÃ˜Â¨Ã˜Â§Ã˜Â± Ã™Â¾Ã™â€ Ã˜Â¬ Ã˜Â¯Ã™â€šÃ›Å’Ã™â€šÃ™â€¡Ã¢â‚¬Å’Ã˜Â§Ã›Å’")
                            Card(shape = RoundedCornerShape(20.dp), border = androidx.compose.foundation.BorderStroke(1.dp, Line), elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)) {
                                Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                                    Text("Ã˜Â¨Ã˜Â±Ã˜Â§Ã›Å’ Ã˜Â´Ã˜Â±Ã™Ë†Ã˜Â¹ Ã™ÂÃ˜Â±Ã˜Â§Ã›Å’Ã™â€ Ã˜Â¯ Ã˜Â¢Ã˜Â²Ã™â€¦Ã˜Â§Ã›Å’Ã˜Â´Ã›Å’Ã˜Å’ Ã›Å’ÃšÂ© ÃšÂ©Ã˜Â¯ Ã˜Â¯Ã˜Â¹Ã™Ë†Ã˜Âª Ã˜ÂªÃ™Ë†Ã™â€žÃ›Å’Ã˜Â¯ ÃšÂ©Ã™â€ Ã›Å’Ã˜Â¯.", color = Muted)
                                    if (invite.isNotBlank()) {
                                        Box(
                                            Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp))
                                                .background(if (isInviteValid) Color(0xFF174E4A) else Color(0xFF62491F)).border(1.dp, Color(0x44FFFFFF), RoundedCornerShape(16.dp)).padding(16.dp),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                                Text(invite, style = MaterialTheme.typography.headlineLarge, fontWeight = FontWeight.ExtraBold, color = Ink)
                                                Text(if (isInviteValid) "ÃšÂ©Ã˜Â¯ Ã™â€¦Ã˜Â¹Ã˜ÂªÃ˜Â¨Ã˜Â± Ã˜Â§Ã˜Â³Ã˜Âª" else "ÃšÂ©Ã˜Â¯ Ã™â€¦Ã™â€ Ã™â€šÃ˜Â¶Ã›Å’ Ã˜Â´Ã˜Â¯Ã™â€¡ Ã˜Â§Ã˜Â³Ã˜Âª", color = Muted, style = MaterialTheme.typography.labelMedium)
                                            }
                                        }
                                        OutlinedButton(
                                            onClick = { clipboard.setText(AnnotatedString(invite)); message = "ÃšÂ©Ã˜Â¯ Ã˜Â¯Ã˜Â± ÃšÂ©Ã™â€žÃ›Å’Ã™Â¾Ã¢â‚¬Å’Ã˜Â¨Ã™Ë†Ã˜Â±Ã˜Â¯ ÃšÂ©Ã™Â¾Ã›Å’ Ã˜Â´Ã˜Â¯." },
                                            modifier = Modifier.fillMaxWidth()
                                        ) { Text("ÃšÂ©Ã™Â¾Ã›Å’ ÃšÂ©Ã˜Â¯ Ã˜Â¯Ã˜Â¹Ã™Ë†Ã˜Âª") }
                                        if (message.isNotBlank()) Text(message, color = MaterialTheme.colorScheme.primary, style = MaterialTheme.typography.bodySmall)
                                    }
                                    Button(
                                        onClick = {
                                            invite = PairingCode.create()
                                            inviteAt = System.currentTimeMillis()
                                            store.put("invite", invite)
                                            store.put("invite_at", inviteAt.toString())
                                            message = ""
                                            log("INVITE_CREATED", "ÃšÂ©Ã˜Â¯ Ã˜Â¯Ã˜Â¹Ã™Ë†Ã˜Âª Ã™â€¦Ã˜Â­Ã™â€žÃ›Å’ Ã˜Â³Ã˜Â§Ã˜Â®Ã˜ÂªÃ™â€¡ Ã˜Â´Ã˜Â¯")
                                        },
                                        modifier = Modifier.fillMaxWidth()
                                    ) { Text(if (invite.isBlank()) "Ã˜Â³Ã˜Â§Ã˜Â®Ã˜Âª ÃšÂ©Ã˜Â¯ Ã˜Â¯Ã˜Â¹Ã™Ë†Ã˜Âª" else "Ã˜Â³Ã˜Â§Ã˜Â®Ã˜Âª ÃšÂ©Ã˜Â¯ Ã˜Â¬Ã˜Â¯Ã›Å’Ã˜Â¯") }
                                    Text("Ã˜Â§Ã›Å’Ã™â€  ÃšÂ©Ã˜Â¯ Ã˜Â¯Ã˜Â± Ã™â€ Ã˜Â³Ã˜Â®Ã™â€¡ Ã™ÂÃ˜Â¹Ã™â€žÃ›Å’ Ã™ÂÃ™â€šÃ˜Â· Ã˜Â±Ã™Ë†Ã›Å’ Ã™â€¡Ã™â€¦Ã›Å’Ã™â€  Ã™â€ Ã˜ÂµÃ˜Â¨ Ã˜Â°Ã˜Â®Ã›Å’Ã˜Â±Ã™â€¡ Ã™â€¦Ã›Å’Ã¢â‚¬Å’Ã˜Â´Ã™Ë†Ã˜Â¯ Ã™Ë† Ã˜Â¨Ã™â€¡ ÃšÂ¯Ã™Ë†Ã˜Â´Ã›Å’ Ã˜Â¯Ã›Å’ÃšÂ¯Ã˜Â±Ã›Å’ Ã˜Â§Ã˜Â±Ã˜Â³Ã˜Â§Ã™â€ž Ã™â€ Ã™â€¦Ã›Å’Ã¢â‚¬Å’Ã˜Â´Ã™Ë†Ã˜Â¯.", color = Muted, style = MaterialTheme.typography.bodySmall)
                                }
                            }

                            SectionTitle("Ã˜Â«Ã˜Â¨Ã˜Âª Ã˜Â±Ã˜Â¶Ã˜Â§Ã›Å’Ã˜Âª", "Ã˜Â«Ã˜Â¨Ã˜Âª Ã™â€ Ã˜Â§Ã™â€¦ Ã˜Â¯Ã˜Â³Ã˜ÂªÃšÂ¯Ã˜Â§Ã™â€¡ Ã™Ë† Ã˜ÂªÃ˜Â£Ã›Å’Ã›Å’Ã˜Â¯ Ã˜ÂµÃ˜Â±Ã›Å’Ã˜Â­")
                            Card(shape = RoundedCornerShape(20.dp), border = androidx.compose.foundation.BorderStroke(1.dp, Line), elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)) {
                                Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                    OutlinedTextField(
                                        value = label, onValueChange = { label = it },
                                        label = { Text("Ã™â€ Ã˜Â§Ã™â€¦ Ã™â€šÃ˜Â§Ã˜Â¨Ã™â€ž Ã˜Â´Ã™â€ Ã˜Â§Ã˜Â³Ã˜Â§Ã›Å’Ã›Å’ Ã˜Â¯Ã˜Â³Ã˜ÂªÃšÂ¯Ã˜Â§Ã™â€¡") },
                                        placeholder = { Text("Ã™â€¦Ã˜Â«Ã™â€žÃ˜Â§Ã™â€¹ ÃšÂ¯Ã™Ë†Ã˜Â´Ã›Å’ Ã˜Â´Ã˜Â®Ã˜ÂµÃ›Å’") },
                                        modifier = Modifier.fillMaxWidth(), singleLine = true,
                                        shape = RoundedCornerShape(14.dp)
                                    )
                                    Button(onClick = { showConsent = true }, enabled = label.isNotBlank(), modifier = Modifier.fillMaxWidth()) {
                                        Text("Ã™â€¦Ã˜Â±Ã™Ë†Ã˜Â± Ã™Ë† Ã˜Â«Ã˜Â¨Ã˜Âª Ã˜Â±Ã˜Â¶Ã˜Â§Ã›Å’Ã˜Âª")
                                    }
                                }
                            }
                        } else if (role == "companion") {
                            SectionTitle("Ã˜Â§Ã˜Â¹Ã˜ÂªÃ˜Â¨Ã˜Â§Ã˜Â±Ã˜Â³Ã™â€ Ã˜Â¬Ã›Å’ ÃšÂ©Ã˜Â¯ Ã˜Â¯Ã˜Â¹Ã™Ë†Ã˜Âª", "ÃšÂ©Ã˜Â¯ Ã˜Â±Ã˜Â§ Ã˜Â§Ã˜Â² ÃšÂ©Ã™â€ Ã˜ÂªÃ˜Â±Ã™â€žÃ¢â‚¬Å’ÃšÂ©Ã™â€ Ã™â€ Ã˜Â¯Ã™â€¡ Ã˜Â¯Ã˜Â±Ã›Å’Ã˜Â§Ã™ÂÃ˜Âª ÃšÂ©Ã™â€ Ã›Å’Ã˜Â¯")
                            Card(shape = RoundedCornerShape(20.dp), border = androidx.compose.foundation.BorderStroke(1.dp, Line), elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)) {
                                Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                    OutlinedTextField(
                                        value = code, onValueChange = { code = it.uppercase().filter { c -> c.isLetterOrDigit() }.take(12); message = "" },
                                        label = { Text("ÃšÂ©Ã˜Â¯ Ã˜Â¯Ã˜Â¹Ã™Ë†Ã˜Âª") }, modifier = Modifier.fillMaxWidth(), singleLine = true,
                                        shape = RoundedCornerShape(14.dp)
                                    )
                                    Button(onClick = {
                                        val issued = store.get("invite") ?: ""
                                        val issuedAt = store.get("invite_at")?.toLongOrNull() ?: 0L
                                        val valid = PairingCode.isValidForWindow(code.trim(), issuedAt, System.currentTimeMillis()) &&
                                            code.trim() == issued
                                        message = if (valid) {
                                            store.remove("invite"); store.remove("invite_at")
                                            invite = ""; inviteAt = 0L
                                            log("CODE_VALIDATED", "ÃšÂ©Ã˜Â¯ Ã˜Â¯Ã˜Â¹Ã™Ë†Ã˜Âª Ã™â€¦Ã˜Â­Ã™â€žÃ›Å’ Ã™â€¦Ã˜ÂµÃ˜Â±Ã™Â Ã˜Â´Ã˜Â¯")
                                            "ÃšÂ©Ã˜Â¯ Ã™â€¦Ã˜Â­Ã™â€žÃ›Å’ Ã™â€¦Ã˜Â¹Ã˜ÂªÃ˜Â¨Ã˜Â± Ã˜Â¨Ã™Ë†Ã˜Â¯Ã˜â€º Ã˜Â§Ã˜Â±Ã˜ÂªÃ˜Â¨Ã˜Â§Ã˜Â· Ã˜Â¨Ã›Å’Ã™â€  Ã˜Â¯Ã™Ë† Ã˜Â¯Ã˜Â³Ã˜ÂªÃšÂ¯Ã˜Â§Ã™â€¡ Ã™â€¡Ã™â€ Ã™Ë†Ã˜Â² Ã™ÂÃ˜Â¹Ã˜Â§Ã™â€ž Ã™â€ Ã›Å’Ã˜Â³Ã˜Âª."
                                        } else "ÃšÂ©Ã˜Â¯ Ã™â€ Ã˜Â§Ã™â€¦Ã˜Â¹Ã˜ÂªÃ˜Â¨Ã˜Â±Ã˜Å’ Ã™â€¦Ã™â€ Ã™â€šÃ˜Â¶Ã›Å’ Ã›Å’Ã˜Â§ Ã˜Â¯Ã˜Â± Ã˜Â§Ã›Å’Ã™â€  ÃšÂ¯Ã™Ë†Ã˜Â´Ã›Å’ Ã˜ÂµÃ˜Â§Ã˜Â¯Ã˜Â± Ã™â€ Ã˜Â´Ã˜Â¯Ã™â€¡ Ã˜Â§Ã˜Â³Ã˜Âª."
                                    }, enabled = code.isNotBlank(), modifier = Modifier.fillMaxWidth()) { Text("Ã˜Â¨Ã˜Â±Ã˜Â±Ã˜Â³Ã›Å’ ÃšÂ©Ã˜Â¯") }
                                    if (message.isNotBlank()) Text(message, color = MaterialTheme.colorScheme.primary, style = MaterialTheme.typography.bodySmall)
                                    Text("Ã˜Â§Ã˜Â¹Ã˜ÂªÃ˜Â¨Ã˜Â§Ã˜Â±Ã˜Â³Ã™â€ Ã˜Â¬Ã›Å’ Ã™ÂÃ˜Â¹Ã™â€žÃ›Å’ Ã™â€¦Ã˜Â­Ã™â€žÃ›Å’ Ã˜Â§Ã˜Â³Ã˜ÂªÃ˜â€º Ã˜Â¨Ã˜Â±Ã˜Â§Ã›Å’ Ã˜Â¬Ã™ÂÃ˜ÂªÃ¢â‚¬Å’Ã˜Â³Ã˜Â§Ã˜Â²Ã›Å’ Ã™Ë†Ã˜Â§Ã™â€šÃ˜Â¹Ã›Å’ Ã˜Â¨Ã˜Â§Ã›Å’Ã˜Â¯ Ã˜ÂªÃ˜Â¨Ã˜Â§Ã˜Â¯Ã™â€ž Ã˜Â§Ã™â€¦Ã™â€  Ã˜Â¨Ã›Å’Ã™â€  Ã˜Â¯Ã™Ë† Ã˜Â¯Ã˜Â³Ã˜ÂªÃšÂ¯Ã˜Â§Ã™â€¡ Ã™Â¾Ã›Å’Ã˜Â§Ã˜Â¯Ã™â€¡Ã¢â‚¬Å’Ã˜Â³Ã˜Â§Ã˜Â²Ã›Å’ Ã˜Â´Ã™Ë†Ã˜Â¯.", color = Muted, style = MaterialTheme.typography.bodySmall)
                                }
                            }
                        } else {
                            InfoCard("Ã˜Â¨Ã˜Â±Ã˜Â§Ã›Å’ Ã˜Â´Ã˜Â±Ã™Ë†Ã˜Â¹", "Ã›Å’ÃšÂ©Ã›Å’ Ã˜Â§Ã˜Â² Ã˜Â¯Ã™Ë† Ã™â€ Ã™â€šÃ˜Â´ Ã˜Â±Ã˜Â§ Ã˜Â§Ã™â€ Ã˜ÂªÃ˜Â®Ã˜Â§Ã˜Â¨ ÃšÂ©Ã™â€ Ã›Å’Ã˜Â¯. Ã˜Â§Ã™â€¦ÃšÂ©Ã˜Â§Ã™â€ Ã˜Â§Ã˜Âª Ã˜Â¨Ã˜Â¹Ã˜Â¯Ã›Å’ Ã˜Â¨Ã˜Â± Ã˜Â§Ã˜Â³Ã˜Â§Ã˜Â³ Ã™â€ Ã™â€šÃ˜Â´ Ã˜Â§Ã™â€ Ã˜ÂªÃ˜Â®Ã˜Â§Ã˜Â¨Ã›Å’ Ã™â€ Ã™â€¦Ã˜Â§Ã›Å’Ã˜Â´ Ã˜Â¯Ã˜Â§Ã˜Â¯Ã™â€¡ Ã™â€¦Ã›Å’Ã¢â‚¬Å’Ã˜Â´Ã™Ë†Ã™â€ Ã˜Â¯.")
                        }

                        if (consent) {
                            SectionTitle("Ã™Ë†Ã˜Â¶Ã˜Â¹Ã›Å’Ã˜Âª Ã˜Â±Ã˜Â¶Ã˜Â§Ã›Å’Ã˜Âª", "Ã™â€šÃ˜Â§Ã˜Â¨Ã™â€ž Ã™â€¦Ã˜Â´Ã˜Â§Ã™â€¡Ã˜Â¯Ã™â€¡ Ã™Ë† Ã™â€šÃ˜Â§Ã˜Â¨Ã™â€ž Ã™â€žÃ˜ÂºÃ™Ë†")
                            Card(shape = RoundedCornerShape(20.dp), colors = CardDefaults.cardColors(containerColor = Color(0xFF174E4A)), border = androidx.compose.foundation.BorderStroke(1.dp, Color(0x6675E0C2)), elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)) {
                                Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Text("Ã˜Â±Ã˜Â¶Ã˜Â§Ã›Å’Ã˜Âª Ã˜Â«Ã˜Â¨Ã˜Âª Ã˜Â´Ã˜Â¯Ã™â€¡ Ã˜Â§Ã˜Â³Ã˜Âª", fontWeight = FontWeight.Bold, color = Color(0xFF9BF0D7))
                                    Text("Ã˜Â¯Ã˜Â³Ã˜ÂªÃšÂ¯Ã˜Â§Ã™â€¡: $companion", color = Ink)
                                    Text("Ã˜Â§Ã›Å’Ã™â€  Ã˜Â«Ã˜Â¨Ã˜ÂªÃ˜Å’ Ã™â€¦Ã˜Â­Ã™â€žÃ›Å’ Ã˜Â§Ã˜Â³Ã˜Âª Ã™Ë† Ã˜Â¨Ã™â€¡ Ã™â€¦Ã˜Â¹Ã™â€ Ã›Å’ Ã˜Â§Ã˜ÂªÃ˜ÂµÃ˜Â§Ã™â€ž Ã˜Â´Ã˜Â¨ÃšÂ©Ã™â€¡Ã¢â‚¬Å’Ã˜Â§Ã›Å’ Ã™â€ Ã›Å’Ã˜Â³Ã˜Âª.", color = Muted, style = MaterialTheme.typography.bodySmall)
                                    OutlinedButton(onClick = {
                                        consent = false; companion = ""
                                        store.remove("consent"); store.remove("companion")
                                        log("CONSENT_REVOKED", "Ã˜Â±Ã˜Â¶Ã˜Â§Ã›Å’Ã˜Âª Ã™â€¦Ã˜Â­Ã™â€žÃ›Å’ Ã™â€žÃ˜ÂºÃ™Ë† Ã˜Â´Ã˜Â¯")
                                    }, modifier = Modifier.fillMaxWidth()) { Text("Ã™â€žÃ˜ÂºÃ™Ë† Ã˜Â±Ã˜Â¶Ã˜Â§Ã›Å’Ã˜Âª") }
                                }
                            }
                        }
                    }
"link" -> {
    SectionTitle("Ã˜Â§Ã˜ÂªÃ˜ÂµÃ˜Â§Ã™â€ž Ã˜Â¨Ã™â€¡ Ã˜Â±Ã™â€žÃ™â€¡", "Ã˜Â¢Ã˜Â¯Ã˜Â±Ã˜Â³ Ã˜Â³Ã˜Â±Ã™Ë†Ã˜Â± Ã™Ë† Ã˜ÂªÃ™Ë†ÃšÂ©Ã™â€  Ã˜Â¯Ã˜Â³Ã˜ÂªÃšÂ¯Ã˜Â§Ã™â€¡")
    Card(shape = RoundedCornerShape(20.dp), border = androidx.compose.foundation.BorderStroke(1.dp, Line)) {
        Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            OutlinedTextField(value = relayField, onValueChange = { relayField = it },
                label = { Text("Ã˜Â¢Ã˜Â¯Ã˜Â±Ã˜Â³ Ã˜Â±Ã™â€žÃ™â€¡") }, modifier = Modifier.fillMaxWidth(), singleLine = true)
            OutlinedTextField(value = tokenField, onValueChange = { tokenField = it },
                label = { Text("Ã˜ÂªÃ™Ë†ÃšÂ©Ã™â€  Ã˜Â¯Ã˜Â³Ã˜ÂªÃšÂ¯Ã˜Â§Ã™â€¡") }, modifier = Modifier.fillMaxWidth(), singleLine = true)
            Button(onClick = {
                val n = Net(this@MainActivity)
                n.relay = relayField.trim()
                n.token = tokenField.trim()
                LinkService.start(this@MainActivity)
                log("LINK", "Ã˜Â§Ã˜ÂªÃ˜ÂµÃ˜Â§Ã™â€ž Ã™ÂÃ˜Â¹Ã˜Â§Ã™â€ž Ã˜Â´Ã˜Â¯")
            }, modifier = Modifier.fillMaxWidth()) { Text("Ã™ÂÃ˜Â¹Ã˜Â§Ã™â€ž ÃšÂ©Ã˜Â±Ã˜Â¯Ã™â€  Ã˜Â§Ã˜ÂªÃ˜ÂµÃ˜Â§Ã™â€ž") }
            OutlinedButton(onClick = {
                startActivity(android.content.Intent(this@MainActivity, MasterEventsActivity::class.java))
            }, modifier = Modifier.fillMaxWidth()) { Text("Ã˜ÂµÃ™ÂÃ˜Â­Ã™â€¡ Ã˜Â±Ã™Ë†Ã›Å’Ã˜Â¯Ã˜Â§Ã˜Â¯Ã™â€¡Ã˜Â§ Ã™Ë† ÃšÂ©Ã™â€ Ã˜ÂªÃ˜Â±Ã™â€ž") }
            Button(onClick = { startActivity(android.content.Intent(this@MainActivity, PairActivity::class.java)) }, modifier = Modifier.fillMaxWidth()) { Text("اتصال به مستر") }
        }
    }
}
                    "events" -> {
                        SectionTitle("ÃšÂ¯Ã˜Â²Ã˜Â§Ã˜Â±Ã˜Â´ Ã˜Â±Ã™Ë†Ã›Å’Ã˜Â¯Ã˜Â§Ã˜Â¯Ã™â€¡Ã˜Â§", "Ã˜Â¢Ã˜Â®Ã˜Â±Ã›Å’Ã™â€  Ã›Â³Ã›Â° Ã˜Â±Ã™Ë†Ã›Å’Ã˜Â¯Ã˜Â§Ã˜Â¯ Ã™â€¦Ã˜Â­Ã™â€žÃ›Å’")
                        Card(shape = RoundedCornerShape(20.dp), border = androidx.compose.foundation.BorderStroke(1.dp, Line), elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)) {
                            Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                if (events.isEmpty()) Text("Ã™â€¡Ã™â€ Ã™Ë†Ã˜Â² Ã˜Â±Ã™Ë†Ã›Å’Ã˜Â¯Ã˜Â§Ã˜Â¯Ã›Å’ Ã˜Â«Ã˜Â¨Ã˜Âª Ã™â€ Ã˜Â´Ã˜Â¯Ã™â€¡ Ã˜Â§Ã˜Â³Ã˜Âª.", color = Muted)
                                events.forEach { event ->
                                    Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                        Text(event.action, color = Ink, fontWeight = FontWeight.SemiBold)
                                        Text(event.detail, color = Muted, style = MaterialTheme.typography.bodySmall)
                                        Text(time(event.at), color = Muted, style = MaterialTheme.typography.labelSmall)
                                    }
                                    HorizontalDivider(color = Color(0xFFE8EDF4))
                                }
                            }
                        }
                    }
                    else -> {
                        SectionTitle("Ã˜Â¯Ã˜Â±Ã˜Â¨Ã˜Â§Ã˜Â±Ã™â€¡ VLink", "Ã™â€ Ã˜Â³Ã˜Â®Ã™â€¡ Ã˜Â¢Ã˜Â²Ã™â€¦Ã˜Â§Ã›Å’Ã˜Â´Ã›Å’ Ã™â€¦Ã˜Â¯Ã›Å’Ã˜Â±Ã›Å’Ã˜Âª Ã˜Â±Ã˜Â¶Ã˜Â§Ã›Å’Ã˜Âª")
                        InfoCard("Ã˜Â°Ã˜Â®Ã›Å’Ã˜Â±Ã™â€¡Ã¢â‚¬Å’Ã˜Â³Ã˜Â§Ã˜Â²Ã›Å’ Ã˜Â§Ã™â€¦Ã™â€ ", "Ã˜Â¯Ã˜Â§Ã˜Â¯Ã™â€¡Ã¢â‚¬Å’Ã™â€¡Ã˜Â§Ã›Å’ Ã™â€¦Ã˜Â­Ã™â€žÃ›Å’ Ã˜Â¨Ã˜Â§ AES-GCM Ã˜Â±Ã™â€¦Ã˜Â²Ã™â€ ÃšÂ¯Ã˜Â§Ã˜Â±Ã›Å’ Ã™â€¦Ã›Å’Ã¢â‚¬Å’Ã˜Â´Ã™Ë†Ã™â€ Ã˜Â¯ Ã™Ë† ÃšÂ©Ã™â€žÃ›Å’Ã˜Â¯ Ã˜Â¯Ã˜Â± Android Keystore Ã™â€ ÃšÂ¯Ã™â€¡Ã˜Â¯Ã˜Â§Ã˜Â±Ã›Å’ Ã™â€¦Ã›Å’Ã¢â‚¬Å’Ã˜Â´Ã™Ë†Ã˜Â¯.")
                        InfoCard("Ã˜Â­Ã˜Â¯Ã™Ë†Ã˜Â¯ Ã™â€ Ã˜Â³Ã˜Â®Ã™â€¡ Ã™ÂÃ˜Â¹Ã™â€žÃ›Å’", "Ã˜Â§Ã›Å’Ã™â€  Ã™â€ Ã˜Â³Ã˜Â®Ã™â€¡ Ã˜Â±Ã˜Â§Ã˜Â¨Ã˜Â· Ã™Ë† ÃšÂ¯Ã˜Â±Ã˜Â¯Ã˜Â´Ã¢â‚¬Å’ÃšÂ©Ã˜Â§Ã˜Â± Ã˜Â±Ã˜Â¶Ã˜Â§Ã›Å’Ã˜Âª Ã™â€¦Ã˜Â­Ã™â€žÃ›Å’ Ã˜Â±Ã˜Â§ Ã˜Â§Ã˜Â±Ã˜Â§Ã˜Â¦Ã™â€¡ Ã™â€¦Ã›Å’Ã¢â‚¬Å’ÃšÂ©Ã™â€ Ã˜Â¯. Ã˜Â³Ã˜Â±Ã™Ë†Ã˜Â±Ã˜Å’ Ã˜Â¬Ã™ÂÃ˜ÂªÃ¢â‚¬Å’Ã˜Â³Ã˜Â§Ã˜Â²Ã›Å’ Ã™Ë†Ã˜Â§Ã™â€šÃ˜Â¹Ã›Å’Ã˜Å’ TLS Ã˜Â¨Ã›Å’Ã™â€  Ã˜Â¯Ã˜Â³Ã˜ÂªÃšÂ¯Ã˜Â§Ã™â€¡Ã¢â‚¬Å’Ã™â€¡Ã˜Â§ Ã™Ë† Ã˜ÂªÃ˜Â¨Ã˜Â§Ã˜Â¯Ã™â€ž Ã˜Â¯Ã˜Â§Ã˜Â¯Ã™â€¡ Ã˜Â¯Ã˜Â± Ã˜Â¢Ã™â€  Ã™ÂÃ˜Â¹Ã˜Â§Ã™â€ž Ã™â€ Ã›Å’Ã˜Â³Ã˜Âª.")
                        InfoCard("Ã˜Â­Ã˜Â±Ã›Å’Ã™â€¦ Ã˜Â®Ã˜ÂµÃ™Ë†Ã˜ÂµÃ›Å’", "Ã™â€¦Ã˜Â¬Ã™Ë†Ã˜Â² Ã˜Â¯Ã™Ë†Ã˜Â±Ã˜Â¨Ã›Å’Ã™â€ Ã˜Å’ Ã™â€¦Ã›Å’ÃšÂ©Ã˜Â±Ã™Ë†Ã™ÂÃ™Ë†Ã™â€ Ã˜Å’ Ã™Â¾Ã›Å’Ã˜Â§Ã™â€¦ÃšÂ©Ã˜Å’ Ã˜ÂªÃ™â€¦Ã˜Â§Ã˜Â³Ã˜Å’ Ã˜Â§Ã˜Â¹Ã™â€žÃ˜Â§Ã™â€ Ã˜Å’ Ã™â€¦ÃšÂ©Ã˜Â§Ã™â€  Ã›Å’Ã˜Â§ Accessibility Ã˜Â¯Ã˜Â±Ã˜Â®Ã™Ë†Ã˜Â§Ã˜Â³Ã˜Âª Ã™â€ Ã™â€¦Ã›Å’Ã¢â‚¬Å’Ã˜Â´Ã™Ë†Ã˜Â¯. Ã™â€¡Ã›Å’Ãšâ€  Ã™ÂÃ˜Â±Ã™â€¦Ã˜Â§Ã™â€  Ã˜Â±Ã˜Â§Ã™â€¡Ã¢â‚¬Å’Ã˜Â¯Ã™Ë†Ã˜Â± Ã›Å’Ã˜Â§ Ã™Â¾Ã˜Â§Ã›Å’Ã˜Â´ Ã™Â¾Ã™â€ Ã™â€¡Ã˜Â§Ã™â€ Ã›Å’ Ã˜Â§Ã˜Â¬Ã˜Â±Ã˜Â§ Ã™â€ Ã™â€¦Ã›Å’Ã¢â‚¬Å’Ã˜Â´Ã™Ë†Ã˜Â¯.")
                    }
                }

                Text(
                    "VLink Ã¢â‚¬Â¢ Ã™â€ Ã˜Â³Ã˜Â®Ã™â€¡ Ã˜Â¢Ã˜Â²Ã™â€¦Ã˜Â§Ã›Å’Ã˜Â´Ã›Å’ Ã™â€¦Ã˜Â­Ã™â€žÃ›Å’ Ã¢â‚¬Â¢ Ã˜Â§Ã˜Â·Ã™â€žÃ˜Â§Ã˜Â¹Ã˜Â§Ã˜Âª Ã˜Â§Ã›Å’Ã™â€  Ã™â€ Ã˜Â³Ã˜Â®Ã™â€¡ Ã˜Â¨Ã™â€¡ Ã˜Â¯Ã˜Â³Ã˜ÂªÃšÂ¯Ã˜Â§Ã™â€¡ Ã˜Â¯Ã›Å’ÃšÂ¯Ã˜Â±Ã›Å’ Ã˜Â§Ã˜Â±Ã˜Â³Ã˜Â§Ã™â€ž Ã™â€ Ã™â€¦Ã›Å’Ã¢â‚¬Å’Ã˜Â´Ã™Ë†Ã˜Â¯.",
                    Modifier.fillMaxWidth().padding(vertical = 8.dp),
                    color = Muted, style = MaterialTheme.typography.labelSmall, textAlign = TextAlign.Center
                )
            }
            }
        }

        if (showRolePicker) {
            Dialog(onDismissRequest = { if (role.isNotBlank()) showRolePicker = false }, properties = DialogProperties(usePlatformDefaultWidth = false)) {
                Column(
                    Modifier.fillMaxWidth().padding(horizontal = 22.dp).clip(RoundedCornerShape(30.dp))
                        .background(Brush.linearGradient(listOf(Color(0xF21D3557), Color(0xF2142038))))
                        .border(1.dp, Color(0x55FFFFFF), RoundedCornerShape(30.dp)).padding(22.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    Text("Ã˜Â¨Ã™â€¡ VLink Ã˜Â®Ã™Ë†Ã˜Â´ Ã˜Â¢Ã™â€¦Ã˜Â¯Ã›Å’Ã˜Â¯", color = Color.White, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.ExtraBold)
                    Text("Ã™â€ Ã™â€šÃ˜Â´ Ã˜Â§Ã›Å’Ã™â€  Ã˜Â¯Ã˜Â³Ã˜ÂªÃšÂ¯Ã˜Â§Ã™â€¡ Ã˜Â±Ã˜Â§ Ã˜Â§Ã™â€ Ã˜ÂªÃ˜Â®Ã˜Â§Ã˜Â¨ ÃšÂ©Ã™â€ Ã›Å’Ã˜Â¯ Ã˜ÂªÃ˜Â§ Ã™â€¦Ã˜Â­Ã›Å’Ã˜Â· Ã™â€¦Ã˜ÂªÃ™â€ Ã˜Â§Ã˜Â³Ã˜Â¨ Ã˜Â¨Ã˜Â§ Ã˜Â¢Ã™â€  Ã™â€ Ã™â€¦Ã˜Â§Ã›Å’Ã˜Â´ Ã˜Â¯Ã˜Â§Ã˜Â¯Ã™â€¡ Ã˜Â´Ã™Ë†Ã˜Â¯.", color = Color(0xFFD0DDF0), style = MaterialTheme.typography.bodyMedium)
                    RoleGlassCard("Ã™â€¦Ã˜Â³Ã˜ÂªÃ˜Â±", "Ã™â€¦Ã˜Â¯Ã›Å’Ã˜Â±Ã›Å’Ã˜Âª Ã˜Â¯Ã˜Â¹Ã™Ë†Ã˜ÂªÃ¢â‚¬Å’Ã™â€¡Ã˜Â§ Ã™Ë† Ã˜Â¯Ã˜Â³Ã˜ÂªÃšÂ¯Ã˜Â§Ã™â€¡Ã¢â‚¬Å’Ã™â€¡Ã˜Â§Ã›Å’ Ã™â€¡Ã™â€¦Ã˜Â±Ã˜Â§Ã™â€¡", "Ã¢Å“Â¦", Color(0xFF75E0C2)) {
                        role = "controller"; store.put("role", role); log("ROLE", "Ã™â€ Ã™â€šÃ˜Â´ Ã™â€¦Ã˜Â³Ã˜ÂªÃ˜Â± Ã˜Â§Ã™â€ Ã˜ÂªÃ˜Â®Ã˜Â§Ã˜Â¨ Ã˜Â´Ã˜Â¯"); showRolePicker = false
                    }
                    RoleGlassCard("Ã˜Â§Ã˜Â³Ã™â€žÃ›Å’Ã™Ë†", "Ã™Â¾Ã›Å’Ã™Ë†Ã˜Â³Ã˜ÂªÃ™â€  Ã˜Â¨Ã˜Â§ Ã˜Â±Ã˜Â¶Ã˜Â§Ã›Å’Ã˜Âª Ã˜ÂµÃ˜Â§Ã˜Â­Ã˜Â¨ Ã˜Â¯Ã˜Â³Ã˜ÂªÃšÂ¯Ã˜Â§Ã™â€¡ Ã™Ë† ÃšÂ©Ã™â€ Ã˜ÂªÃ˜Â±Ã™â€ž Ã˜Â´Ã™ÂÃ˜Â§Ã™Â", "Ã¢â€”â€¡", Color(0xFF8DB7FF)) {
                        role = "companion"; store.put("role", role); log("ROLE", "Ã™â€ Ã™â€šÃ˜Â´ Ã˜Â§Ã˜Â³Ã™â€žÃ›Å’Ã™Ë† Ã˜Â§Ã™â€ Ã˜ÂªÃ˜Â®Ã˜Â§Ã˜Â¨ Ã˜Â´Ã˜Â¯"); showRolePicker = false
                    }
                    if (role.isNotBlank()) TextButton(onClick = { showRolePicker = false }, modifier = Modifier.align(Alignment.End)) { Text("Ã˜Â§Ã™â€ Ã˜ÂµÃ˜Â±Ã˜Â§Ã™Â", color = Color.White) }
                }
            }
        }

        if (showConsent) {
            AlertDialog(
                onDismissRequest = { showConsent = false },
                title = { Text("Ã˜ÂªÃ˜Â£Ã›Å’Ã›Å’Ã˜Â¯ Ã˜Â¢ÃšÂ¯Ã˜Â§Ã™â€¡Ã˜Â§Ã™â€ Ã™â€¡ Ã˜Â±Ã˜Â¶Ã˜Â§Ã›Å’Ã˜Âª") },
                text = { Text("Ã˜Â¢Ã›Å’Ã˜Â§ Ã˜Â«Ã˜Â¨Ã˜Âª Ã™â€¦Ã›Å’Ã¢â‚¬Å’ÃšÂ©Ã™â€ Ã›Å’Ã˜Â¯ ÃšÂ©Ã™â€¡ Ã˜ÂµÃ˜Â§Ã˜Â­Ã˜Â¨ Ã˜Â¯Ã˜Â³Ã˜ÂªÃšÂ¯Ã˜Â§Ã™â€¡ Ã‚Â«$labelÃ‚Â» Ã˜Â¨Ã˜Â§ Ã˜Â¢ÃšÂ¯Ã˜Â§Ã™â€¡Ã›Å’ Ã™Ë† Ã˜Â§Ã˜Â®Ã˜ÂªÃ›Å’Ã˜Â§Ã˜Â± Ã˜Â®Ã™Ë†Ã˜Â¯ Ã˜Â¯Ã˜Â± Ã˜Â§Ã›Å’Ã™â€  Ã™ÂÃ˜Â±Ã˜Â§Ã›Å’Ã™â€ Ã˜Â¯ Ã˜Â¢Ã˜Â²Ã™â€¦Ã˜Â§Ã›Å’Ã˜Â´Ã›Å’ Ã™â€¦Ã˜Â­Ã™â€žÃ›Å’ Ã™â€¦Ã˜Â´Ã˜Â§Ã˜Â±ÃšÂ©Ã˜Âª Ã™â€¦Ã›Å’Ã¢â‚¬Å’ÃšÂ©Ã™â€ Ã˜Â¯Ã˜Å¸ Ã˜Â§Ã›Å’Ã™â€  Ã˜Â±Ã˜Â¶Ã˜Â§Ã›Å’Ã˜Âª Ã˜Â¯Ã˜Â± Ã™â€¡Ã˜Â± Ã˜Â²Ã™â€¦Ã˜Â§Ã™â€  Ã™â€šÃ˜Â§Ã˜Â¨Ã™â€ž Ã™â€žÃ˜ÂºÃ™Ë† Ã˜Â§Ã˜Â³Ã˜Âª. Ã™â€¡Ã›Å’Ãšâ€  Ã˜Â¯Ã˜Â§Ã˜Â¯Ã™â€¡Ã¢â‚¬Å’Ã˜Â§Ã›Å’ Ã˜Â§Ã˜Â² Ã˜Â¯Ã˜Â³Ã˜ÂªÃšÂ¯Ã˜Â§Ã™â€¡ Ã˜Â¯Ã›Å’ÃšÂ¯Ã˜Â± Ã˜Â¬Ã™â€¦Ã˜Â¹Ã¢â‚¬Å’Ã˜Â¢Ã™Ë†Ã˜Â±Ã›Å’ Ã™â€ Ã™â€¦Ã›Å’Ã¢â‚¬Å’Ã˜Â´Ã™Ë†Ã˜Â¯.") },
                confirmButton = {
                    TextButton(onClick = {
                        companion = label.trim()
                        consent = true
                        store.put("companion", companion)
                        store.put("consent", "yes")
                        store.put("consent_at", System.currentTimeMillis().toString())
                        log("CONSENT_GRANTED", "Ã˜Â±Ã˜Â¶Ã˜Â§Ã›Å’Ã˜Âª Ã™â€¦Ã˜Â­Ã™â€žÃ›Å’ Ã˜Â¨Ã˜Â±Ã˜Â§Ã›Å’ $companion Ã˜Â«Ã˜Â¨Ã˜Âª Ã˜Â´Ã˜Â¯")
                        showConsent = false
                    }) { Text("Ã˜ÂªÃ˜Â£Ã›Å’Ã›Å’Ã˜Â¯ Ã™Ë† Ã˜Â«Ã˜Â¨Ã˜Âª") }
                },
                dismissButton = { TextButton(onClick = { showConsent = false }) { Text("Ã˜Â¨Ã˜Â§Ã˜Â²ÃšÂ¯Ã˜Â´Ã˜Âª") } }
            )
        }
    }

    @Composable
    private fun GlassPanel(content: @Composable ColumnScope.() -> Unit) {
        Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(24.dp))
            .background(Brush.linearGradient(listOf(Color(0x2EFFFFFF), Color(0x12FFFFFF))))
            .border(1.dp, GlassLine, RoundedCornerShape(24.dp)), content = content)
    }

    @Composable
    private fun RoleGlassCard(title: String, subtitle: String, symbol: String, accent: Color, onClick: () -> Unit) {
        Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(22.dp)).background(Color(0x24FFFFFF))
            .border(1.dp, Color(0x44FFFFFF), RoundedCornerShape(22.dp)).clickable(onClick = onClick).padding(17.dp),
            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
            Box(Modifier.size(52.dp).clip(RoundedCornerShape(17.dp)).background(accent.copy(alpha = 0.18f)), contentAlignment = Alignment.Center) {
                Text(symbol, color = accent, style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
            }
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(title, color = Color.White, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleLarge)
                Text(subtitle, color = Color(0xFFD0DDF0), style = MaterialTheme.typography.bodySmall)
            }
            Text("Ã¢â‚¬Â¹", color = accent, style = MaterialTheme.typography.headlineMedium)
        }
    }

    @Composable
    private fun SectionTitle(title: String, subtitle: String) {
        Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(9.dp)) {
                Box(Modifier.width(4.dp).height(30.dp).clip(CircleShape).background(Brand))
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = Color.White)
                    Text(subtitle, style = MaterialTheme.typography.bodySmall, color = Color(0xFFB9C9E0))
                }
            }
        }
    }

    @Composable
    private fun InfoCard(title: String, body: String) {
        Card(shape = RoundedCornerShape(20.dp), border = androidx.compose.foundation.BorderStroke(1.dp, Line), elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)) {
            Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(title, fontWeight = FontWeight.Bold, color = Ink)
                Text(body, color = Muted, style = MaterialTheme.typography.bodyMedium)
            }
        }
    }

    @Composable
    private fun StatusPill(text: String, color: Color) {
        Text(text, Modifier.clip(CircleShape).background(color).padding(horizontal = 12.dp, vertical = 7.dp),
            color = Color(0xFFEAF3FF), style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
    }

    @Composable
    private fun MetricChip(value: String, label: String) {
        Column(Modifier.clip(RoundedCornerShape(13.dp)).background(Color(0xFF203954)).padding(horizontal = 13.dp, vertical = 9.dp)) {
            Text(value, color = Color.White, fontWeight = FontWeight.Bold)
            Text(label, color = Color(0xFFD8E2F0), style = MaterialTheme.typography.labelSmall)
        }
    }

    @Composable
    private fun PageChip(text: String, selected: Boolean, modifier: Modifier, onClick: () -> Unit) {
        if (selected) Button(onClick = onClick, modifier = modifier.height(46.dp), shape = RoundedCornerShape(14.dp), contentPadding = PaddingValues(vertical = 9.dp)) { Text(text, fontWeight = FontWeight.SemiBold) }
        else OutlinedButton(onClick = onClick, modifier = modifier.height(46.dp), shape = RoundedCornerShape(14.dp), contentPadding = PaddingValues(vertical = 9.dp)) { Text(text) }
    }

    @Composable
    private fun RoleButton(text: String, selected: Boolean, modifier: Modifier, onClick: () -> Unit) {
        if (selected) Button(onClick = onClick, modifier = modifier.height(48.dp), shape = RoundedCornerShape(14.dp)) { Text(text, fontWeight = FontWeight.SemiBold) }
        else OutlinedButton(onClick = onClick, modifier = modifier.height(48.dp), shape = RoundedCornerShape(14.dp)) { Text(text) }
    }

    private fun time(millis: Long): String =
        SimpleDateFormat("yyyy/MM/dd HH:mm", Locale("fa")).format(Date(millis))
}
