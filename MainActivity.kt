package com.jarvis.assistant

import android.Manifest
import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.*
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {

    private lateinit var voice: VoiceEngine
    private val brain by lazy { CommandBrain(this) }

    private val micPermission =
        registerForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
            if (granted) {
                if (wakeWordPending) { wakeWordPending = false; WakeWordService.start(this) }
                else voice.listen()
            }
        }
    @Volatile private var wakeWordPending = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent { JarvisUI() }
    }

    @Composable
    private fun JarvisUI() {
        val context = LocalContext.current
        val scope = rememberCoroutineScope()
        val messages = remember { mutableStateListOf<Pair<String, String>>() } // "you"/"jarvis"
        var orbState by remember { mutableStateOf("Tap the core to talk") }
        var pulse by remember { mutableStateOf(false) }
        var listening by remember { mutableStateOf(false) }
        var input by remember { mutableStateOf("") }
        var wakeRequested by remember { mutableStateOf(false) }
        val listState = rememberLazyListState()

        fun respond(text: String) {
            messages.add("You" to text)
            scope.launch {
                val r = brain.handle(text)
                messages.add("JARVIS" to r.reply)
                voice.speak(r.reply)
                r.action?.invoke()
                listState.animateScrollToItem(messages.size - 1)
            }
        }

        voice = remember {
            VoiceEngine(context,
                onHeard = { said -> pulse = false; listening = false; respond(said) },
                onState = { st -> orbState = st; pulse = st == "Listening…" || st == "🎤 …" })
        }

        fun toggleMic() {
            if (listening) { listening = false; orbState = "Tap the core to talk" }
            else {
                listening = true
                if (androidx.core.content.ContextCompat.checkSelfPermission(
                        context, Manifest.permission.RECORD_AUDIO)
                    == android.content.pm.PackageManager.PERMISSION_GRANTED) voice.listen()
                else micPermission.launch(Manifest.permission.RECORD_AUDIO)
            }
        }

        Surface(color = Color(0xFF05070D)) {
            Column(Modifier.fillMaxSize().systemBarsPadding()) {

                /* Header */
                Row(Modifier.fillMaxWidth().padding(16.dp, 12.dp),
                    verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.size(9.dp).background(Color(0xFF22E58C), CircleShape))
                    Spacer(Modifier.width(10.dp))
                    Column {
                        Text("JARVIS", color = Color(0xFF00E5FF),
                            fontWeight = FontWeight.Bold, letterSpacing = 4.sp.value / 10,
                            fontSize = 17.sp)
                        Text(if (JarvisAccessibilityService.isRunning)
                                "full control · screen access ON"
                             else "tap ⚙ to enable screen control",
                            color = Color(0xFF6B7A99), fontSize = 10.sp)
                    }
                    Spacer(Modifier.weight(1f))
                    TextButton(onClick = {
                        val ctx = context
                        if (WakeWordService.isRunning) {
                            WakeWordService.stop(ctx)
                            orbState = "Wake word OFF"
                        } else {
                            if (androidx.core.content.ContextCompat.checkSelfPermission(
                                    context, Manifest.permission.RECORD_AUDIO)
                                == android.content.pm.PackageManager.PERMISSION_GRANTED)
                                WakeWordService.start(ctx)
                            else {
                                wakeWordPending = true
                                micPermission.launch(Manifest.permission.RECORD_AUDIO)
                            }
                        }
                    }) {
                        Text(if (WakeWordService.isRunning) "⏻" else "🔊",
                            color = Color(0xFF00E5FF), fontSize = 18.sp)
                    }
                    TextButton(onClick = {
                        startActivity(Intent(android.provider.Settings
                            .ACTION_ACCESSIBILITY_SETTINGS))
                    }) { Text("⚙", color = Color(0xFF00E5FF)) }
                }

                /* Chat */
                LaunchedEffect(Unit) {
                    while (true) {
                        if (WakeWordService.isRunning && WakeWordService.status != orbState) {
                            orbState = WakeWordService.status
                        }
                        kotlinx.coroutines.delay(700)
                    }
                }
                LazyColumn(Modifier.weight(1f).padding(horizontal = 12.dp), listState) {
                    if (messages.isEmpty()) {
                        item {
                            Text("Good day, sir. JARVIS online.\n\nTry:\n• \"open Spotify\"\n• \"call 9876543210\"\n• \"read my screen\"\n• \"tap Send\"\n• \"scroll down\"\n• \"play lofi\"\n• \"flashlight\"",
                                color = Color(0xFF6B7A99), fontSize = 14.sp,
                                modifier = Modifier.padding(vertical = 30.dp))
                        }
                    }
                    items(messages) { (who, text) ->
                        Box(Modifier.fillMaxWidth().padding(vertical = 4.dp)) {
                            Text(text,
                                color = if (who == "You") Color(0xFFBFDBFE) else Color(0xFFDFEAFF),
                                fontSize = 15.sp,
                                modifier = Modifier
                                    .align(if (who == "You") Alignment.CenterEnd else Alignment.CenterStart)
                                    .background(
                                        if (who == "You") Color(0xFF14315A) else Color(0xFF101827),
                                        RoundedCornerShape(16.dp)
                                    )
                                    .padding(12.dp, 10.dp)
                                    .widthIn(max = 320.dp))
                        }
                    }
                }

                /* Orb */
                Column(Modifier.fillMaxWidth().padding(vertical = 8.dp),
                    horizontalAlignment = Alignment.CenterHorizontally) {
                    val inf = rememberInfiniteTransition()
                    val scale by inf.animateFloat(
                        if (pulse) 1.18f else 1f, if (pulse) 1.18f else 1f,
                        animationSpec = infiniteRepeatable(tween(600), RepeatMode.Reverse))
                    Box(Modifier.size(110.dp).scale(scale).clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null) { toggleMic() },
                        contentAlignment = Alignment.Center) {
                        Box(Modifier.size(110.dp).background(
                            Brush.radialGradient(listOf(
                                Color(0x3300E5FF), Color.Transparent)), CircleShape))
                        Box(Modifier.size(38.dp).background(
                            Brush.radialGradient(listOf(Color(0xFF9FF6FF), Color(0xFF00A8CC))),
                            CircleShape))
                    }
                    Text(orbState, color = Color(0xFF6B7A99), fontSize = 12.sp,
                        modifier = Modifier.padding(top = 6.dp))
                }

                /* Input bar */
                Row(Modifier.fillMaxWidth().padding(12.dp, 6.dp),
                    verticalAlignment = Alignment.CenterVertically) {
                    Text("🎙", fontSize = 22.sp,
                        modifier = Modifier
                            .size(46.dp).background(
                                if (listening) Color(0xFF00E5FF) else Color(0xFF101827),
                                CircleShape)
                            .clickable { toggleMic() }
                            .wrapContentSize(Alignment.Center))
                    Spacer(Modifier.width(8.dp))
                    OutlinedTextField(
                        value = input, onValueChange = { input = it },
                        placeholder = { Text("Type a command…", color = Color(0xFF6B7A99)) },
                        modifier = Modifier.weight(1f),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = Color(0x3300E5FF),
                            unfocusedBorderColor = Color(0xFF1C2740),
                            focusedTextColor = Color(0xFFDFEAFF),
                            unfocusedTextColor = Color(0xFFDFEAFF)),
                        shape = RoundedCornerShape(22.dp))
                    Spacer(Modifier.width(8.dp))
                    Box(Modifier.size(46.dp).background(Color(0xFF00E5FF), CircleShape)
                        .clickable {
                            if (input.isNotBlank()) { respond(input.trim()); input = "" }
                        },
                        contentAlignment = Alignment.Center) {
                        Text("↑", color = Color(0xFF00202B), fontSize = 20.sp,
                            fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }

    override fun onDestroy() { voice.shutdown(); super.onDestroy() }
}
