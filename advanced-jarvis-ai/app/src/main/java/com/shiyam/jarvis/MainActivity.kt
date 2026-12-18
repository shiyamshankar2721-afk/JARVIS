package com.shiyam.jarvis

import android.Manifest
import android.content.*
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.speech.tts.TextToSpeech
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Send
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import kotlinx.coroutines.launch
import java.util.Locale

private val Cyan = Color(0xFF27D7FF)
private val Deep = Color(0xFF030B18)
private val Panel = Color(0xFF0A1B30)

class MainActivity : ComponentActivity(), TextToSpeech.OnInitListener {
    private var tts: TextToSpeech? = null
    private var recognizer: SpeechRecognizer? = null
    private var speechCallback: ((String) -> Unit)? = null
    private val receiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            when (intent?.action) {
                WakeWordService.ACTION_WAKE -> startSpeechCapture { /* handled by Compose through shared callback */ speechCallback?.invoke(it) }
                WakeWordService.ACTION_ERROR -> { }
            }
        }
    }
    private val permissionLauncher = registerForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { }
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        tts = TextToSpeech(this, this)
        val filter = IntentFilter().apply { addAction(WakeWordService.ACTION_WAKE); addAction(WakeWordService.ACTION_ERROR) }
        if (Build.VERSION.SDK_INT >= 33) registerReceiver(receiver, filter, RECEIVER_NOT_EXPORTED) else @Suppress("DEPRECATION") registerReceiver(receiver, filter)
        setContent { JarvisScreen(
            onSpeak = { speak(it) },
            onListen = { callback -> speechCallback = callback; startSpeechCapture(callback) },
            onWakeStart = { startWakeWord() },
            onWakeStop = { stopService(Intent(this, WakeWordService::class.java)) }
        ) }
    }
    private fun requiredPermissions(): Array<String> = buildList {
        add(Manifest.permission.RECORD_AUDIO)
        if (Build.VERSION.SDK_INT >= 33) add(Manifest.permission.POST_NOTIFICATIONS)
    }.toTypedArray()
    private fun hasMic() = ContextCompat.checkSelfPermission(this, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED
    private fun startWakeWord() {
        if (!hasMic()) { permissionLauncher.launch(requiredPermissions()); return }
        ContextCompat.startForegroundService(this, Intent(this, WakeWordService::class.java))
    }
    private fun startSpeechCapture(callback: (String) -> Unit) {
        if (!hasMic()) { permissionLauncher.launch(requiredPermissions()); return }
        if (!SpeechRecognizer.isRecognitionAvailable(this)) return
        recognizer?.destroy()
        recognizer = SpeechRecognizer.createSpeechRecognizer(this)
        recognizer?.setRecognitionListener(object : RecognitionListener {
            override fun onResults(results: Bundle?) {
                val text = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)?.firstOrNull().orEmpty()
                if (text.isNotBlank()) callback(text)
            }
            override fun onError(error: Int) { }
            override fun onReadyForSpeech(params: Bundle?) { }
            override fun onBeginningOfSpeech() { }
            override fun onRmsChanged(rmsdB: Float) { }
            override fun onBufferReceived(buffer: ByteArray?) { }
            override fun onEndOfSpeech() { }
            override fun onPartialResults(partialResults: Bundle?) { }
            override fun onEvent(eventType: Int, params: Bundle?) { }
        })
        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            putExtra(RecognizerIntent.EXTRA_LANGUAGE, Locale.getDefault())
            putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, false)
        }
        recognizer?.startListening(intent)
    }
    private fun speak(text: String) { tts?.speak(text, TextToSpeech.QUEUE_FLUSH, null, "jarvis_reply") }
    override fun onInit(status: Int) { if (status == TextToSpeech.SUCCESS) tts?.language = Locale.getDefault() }
    override fun onDestroy() { runCatching { unregisterReceiver(receiver) }; recognizer?.destroy(); tts?.shutdown(); super.onDestroy() }
}

@Composable
private fun JarvisScreen(onSpeak: (String) -> Unit, onListen: ((String) -> Unit) -> Unit, onWakeStart: () -> Unit, onWakeStop: () -> Unit) {
    val context = androidx.compose.ui.platform.LocalContext.current
    val prefs = remember { context.getSharedPreferences("jarvis", Context.MODE_PRIVATE) }
    var apiKey by remember { mutableStateOf(prefs.getString("gemini_key", "").orEmpty()) }
    var picovoiceKey by remember { mutableStateOf(prefs.getString("picovoice_key", "").orEmpty()) }
    var showSettings by remember { mutableStateOf(false) }
    var listening by remember { mutableStateOf(false) }
    var prompt by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    var status by remember { mutableStateOf("SYSTEM ONLINE • READY") }
    val messages = remember { mutableStateListOf<Pair<String, Boolean>>() }
    val scope = rememberCoroutineScope()
    val client = remember { GeminiClient() }
    val phoneCommands = remember {
    PhoneCommandHandler(context)
    }
    fun submit(text: String) {
    if (text.isBlank()) return

    messages.add(text to true)
    prompt = ""

    // First check whether this is a phone command
    val phoneReply = phoneCommands.execute(text)

    if (phoneReply != "PHONE_COMMAND_NOT_FOUND") {
        messages.add(phoneReply to false)
        onSpeak(phoneReply)
        status = "SYSTEM ONLINE • READY"
        return
    }

    // If it is not a phone command, ask Gemini
    busy = true
    status = "PROCESSING REQUEST"

    scope.launch {
        try {
            val answer = client.ask(apiKey, text)
            messages.add(answer to false)
            onSpeak(answer)
            status = "SYSTEM ONLINE • READY"
        } catch (e: Exception) {
            messages.add(
                e.message ?: "Something went wrong"
                to false
            )
            status = "CONNECTION ERROR"
        }

        busy = false
    }
}
    Box(Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(Color(0xFF07182B), Deep, Color.Black)))) {
        Column(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding().padding(18.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Column { Text("STARK INDUSTRIES", color = Cyan, fontSize = 11.sp, letterSpacing = 3.sp); Text("J.A.R.V.I.S", color = Color.White, fontSize = 27.sp, fontWeight = FontWeight.Bold) }
                IconButton(onClick = { showSettings = true }) { Icon(Icons.Default.Settings, "Settings", tint = Cyan) }
            }
            Spacer(Modifier.height(14.dp))
            Box(Modifier.size(196.dp).border(1.dp, Cyan.copy(alpha=.7f), CircleShape).padding(10.dp).border(1.dp, Cyan.copy(alpha=.35f), CircleShape).padding(12.dp).border(2.dp, Cyan, CircleShape), contentAlignment = Alignment.Center) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text("◈", color = Cyan, fontSize = 65.sp)
                    Text("ARC CORE", color = Cyan, fontSize = 11.sp, letterSpacing = 3.sp)
                }
            }
            Spacer(Modifier.height(10.dp))
            Text(status, color = Cyan, fontSize = 11.sp, letterSpacing = 2.sp)
            Spacer(Modifier.height(12.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Button(onClick = { if (!listening) { onWakeStart(); listening = true; status = "WAKE WORD ENGINE STARTING" } else { onWakeStop(); listening = false; status = "SYSTEM ONLINE • READY" } }, colors = ButtonDefaults.buttonColors(containerColor = if (listening) Color(0xFF8B2635) else Color(0xFF075A82))) {
                    Icon(Icons.Default.Mic, null); Spacer(Modifier.width(6.dp)); Text(if (listening) "STOP WAKE WORD" else "ACTIVATE JARVIS")
                }
                OutlinedButton(onClick = { onListen { submit(it) } }) { Text("TALK", color = Cyan) }
            }
            Spacer(Modifier.height(12.dp))
            LazyColumn(Modifier.weight(1f).fillMaxWidth().background(Panel.copy(alpha=.7f), RoundedCornerShape(14.dp)).border(1.dp, Cyan.copy(alpha=.25f), RoundedCornerShape(14.dp)).padding(12.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            if (messages.isEmpty()) item {
               Text(
                   "Good evening. JARVIS systems are standing by.\n" +
                   "Configure your Gemini and Picovoice keys in Settings to begin.",
                    color = Color(0xFFB8D8E8),
                    fontSize = 14.sp
                )
             }
                items(messages) { (message, user) ->
                    Column(Modifier.fillMaxWidth(), horizontalAlignment = if (user) Alignment.End else Alignment.Start) {
                        Text(if (user) "YOU" else "JARVIS", color = Cyan, fontSize = 10.sp, letterSpacing = 2.sp)
                        Text(message, color = Color.White, fontSize = 14.sp, modifier = Modifier.fillMaxWidth(.92f).background(if (user) Color(0xFF103B58) else Color(0xFF102236), RoundedCornerShape(10.dp)).padding(10.dp))
                    }
                }
                if (busy) item { CircularProgressIndicator(color = Cyan, modifier = Modifier.size(22.dp)) }
            }
            Spacer(Modifier.height(10.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                OutlinedTextField(value = prompt, onValueChange = { prompt = it }, modifier = Modifier.weight(1f), placeholder = { Text("Ask JARVIS anything...") }, singleLine = true, colors = OutlinedTextFieldDefaults.colors(focusedTextColor = Color.White, unfocusedTextColor = Color.White, focusedBorderColor = Cyan, unfocusedBorderColor = Cyan.copy(alpha=.4f), cursorColor = Cyan))
                IconButton(onClick = { submit(prompt) }, enabled = !busy && prompt.isNotBlank()) { Icon(Icons.Default.Send, "Send", tint = Cyan) }
            }
            Text("GEMINI AI  •  VOICE INTERFACE  •  BUILD 1.0.0", color = Color(0xFF4C829B), fontSize = 9.sp, letterSpacing = 1.sp)
        }
    }
    if (showSettings) AlertDialog(
        onDismissRequest = { showSettings = false },
        title = { Text("JARVIS CONFIGURATION") },
        text = { Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("Gemini API key", style = MaterialTheme.typography.labelMedium)
            OutlinedTextField(apiKey, { apiKey = it }, singleLine = true, placeholder = { Text("AIza...") })
            Text("Picovoice AccessKey", style = MaterialTheme.typography.labelMedium)
            OutlinedTextField(picovoiceKey, { picovoiceKey = it }, singleLine = true)
            Text("Keys are stored locally on this device. Do not commit them to GitHub.", style = MaterialTheme.typography.bodySmall)
        } },
        confirmButton = { TextButton(onClick = { prefs.edit().putString("gemini_key", apiKey.trim()).putString("picovoice_key", picovoiceKey.trim()).apply(); showSettings = false }) { Text("SAVE") } },
        dismissButton = { TextButton(onClick = { showSettings = false }) { Text("CANCEL") } }
    )
}
