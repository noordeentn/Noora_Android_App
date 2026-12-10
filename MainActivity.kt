package com.noora.assistant

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Bundle
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.speech.TextToSpeech
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Mic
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
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.util.Locale

private const val NOORA_BACKEND_URL = "https://YOUR_BACKEND_HOST/chat"

class MainActivity : ComponentActivity(), TextToSpeech.OnInitListener {
    private var tts: TextToSpeech? = null
    private var speechRecognizer: SpeechRecognizer? = null
    private var onRecognized: ((String) -> Unit)? = null
    private val askAudioPermission = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) startListeningInternal()
        else onRecognized?.invoke("Microphone permission is required.")
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        tts = TextToSpeech(this, this)
        if (SpeechRecognizer.isRecognitionAvailable(this)) {
            speechRecognizer = SpeechRecognizer.createSpeechRecognizer(this)
        }
        setContent {
            NooraScreen(
                onListen = { callback ->
                    onRecognized = callback
                    if (ContextCompat.checkSelfPermission(this, Manifest.permission.RECORD_AUDIO)
                        == PackageManager.PERMISSION_GRANTED) startListeningInternal()
                    else askAudioPermission.launch(Manifest.permission.RECORD_AUDIO)
                },
                onSpeak = { text, languageTag -> speak(text, languageTag) },
                onAskAI = { message, languageTag -> askNoora(message, languageTag) }
            )
        }
    }

    private fun startListeningInternal() {
        val recognizer = speechRecognizer ?: run {
            onRecognized?.invoke("Speech recognition is unavailable on this device.")
            return
        }
        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, false)
        }
        recognizer.setRecognitionListener(object : android.speech.RecognitionListener {
            override fun onReadyForSpeech(params: Bundle?) {}
            override fun onBeginningOfSpeech() {}
            override fun onRmsChanged(rmsdB: Float) {}
            override fun onBufferReceived(buffer: ByteArray?) {}
            override fun onEndOfSpeech() {}
            override fun onError(error: Int) { onRecognized?.invoke("I couldn't hear that clearly. Please try again.") }
            override fun onResults(results: Bundle?) {
                val words = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                onRecognized?.invoke(words?.firstOrNull().orEmpty())
            }
            override fun onPartialResults(partialResults: Bundle?) {}
            override fun onEvent(eventType: Int, params: Bundle?) {}
        })
        recognizer.startListening(intent)
    }

    private fun speak(text: String, languageTag: String) {
        val locale = Locale.forLanguageTag(languageTag)
        val result = tts?.setLanguage(locale)
        if (result == TextToSpeech.LANG_MISSING_DATA || result == TextToSpeech.LANG_NOT_SUPPORTED) {
            tts?.setLanguage(Locale.getDefault())
        }
        tts?.speak(text, TextToSpeech.QUEUE_FLUSH, null, "noora-response")
    }

    private fun askNoora(message: String, languageTag: String, callback: (String) -> Unit) {
        Thread {
            var connection: HttpURLConnection? = null
            val answer = try {
                connection = (URL(NOORA_BACKEND_URL).openConnection() as HttpURLConnection).apply {
                    requestMethod = "POST"
                    connectTimeout = 15000
                    readTimeout = 30000
                    doOutput = true
                    setRequestProperty("Content-Type", "application/json; charset=utf-8")
                }
                val payload = JSONObject()
                    .put("message", message)
                    .put("language", languageTag)
                connection.outputStream.use { it.write(payload.toString().toByteArray(Charsets.UTF_8)) }
                val stream = if (connection.responseCode in 200..299) connection.inputStream else connection.errorStream
                val body = stream.bufferedReader().use { it.readText() }
                if (connection.responseCode !in 200..299) {
                    "NOORA server error (${connection.responseCode}). Check backend setup."
                } else JSONObject(body).optString("reply", "I could not create a response.")
            } catch (e: Exception) {
                "I can't reach the NOORA AI server yet. Configure your backend URL and try again."
            } finally { connection?.disconnect() }
            runOnUiThread { callback(answer) }
        }.start()
    }

    override fun onInit(status: Int) {}
    override fun onDestroy() {
        speechRecognizer?.destroy()
        tts?.shutdown()
        super.onDestroy()
    }
}

@Composable
private fun NooraScreen(
    onListen: (((String) -> Unit) -> Unit),
    onSpeak: (String, String) -> Unit,
    onAskAI: (String, String, (String) -> Unit) -> Unit
) {
    val languages = listOf(
        "தமிழ்" to "ta-IN", "English" to "en-US", "العربية" to "ar-SA",
        "हिन्दी" to "hi-IN", "മലയാളം" to "ml-IN", "తెలుగు" to "te-IN",
        "ಕನ್ನಡ" to "kn-IN", "বাংলা" to "bn-IN", "اردو" to "ur-PK",
        "中文" to "zh-CN", "日本語" to "ja-JP", "Français" to "fr-FR",
        "Español" to "es-ES"
    )
    var selectedLanguage by remember { mutableStateOf(languages[0]) }
    var transcript by remember { mutableStateOf("வணக்கம்! நான் NOORA. என்ன உதவி வேண்டும்?") }
    var status by remember { mutableStateOf("Ready") }
    val scope = rememberCoroutineScope()

    MaterialTheme(colorScheme = darkColorScheme(
        primary = Color(0xFF65D9E8),
        background = Color(0xFF08111F),
        surface = Color(0xFF142238)
    )) {
        Box(
            modifier = Modifier.fillMaxSize().background(
                Brush.verticalGradient(listOf(Color(0xFF08111F), Color(0xFF172746)))
            ).padding(24.dp),
            contentAlignment = Alignment.Center
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(20.dp)) {
                Text("NOORA", color = Color.White, fontSize = 34.sp, fontWeight = FontWeight.Bold)
                Text("Your Voice. Your Assistant. Your Control.", color = Color(0xFFB6C7DE), fontSize = 13.sp)
                Box(
                    modifier = Modifier.size(170.dp).background(
                        Brush.radialGradient(listOf(Color(0xFF267D9C), Color(0xFF342B78), Color.Transparent)),
                        CircleShape
                    ), contentAlignment = Alignment.Center
                ) { Icon(Icons.Default.Mic, contentDescription = "NOORA microphone", tint = Color.White, modifier = Modifier.size(62.dp)) }
                Text(status, color = Color(0xFF65D9E8), fontSize = 14.sp)
                Card(colors = CardDefaults.cardColors(containerColor = Color(0xFF142238)), shape = RoundedCornerShape(18.dp)) {
                    Text(transcript, color = Color.White, modifier = Modifier.padding(18.dp))
                }
                var expanded by remember { mutableStateOf(false) }
                Box {
                    OutlinedButton(onClick = { expanded = true }) { Text(selectedLanguage.first) }
                    DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
                        languages.forEach { language ->
                            DropdownMenuItem(text = { Text(language.first) }, onClick = { selectedLanguage = language; expanded = false })
                        }
                    }
                }
                Button(
                    onClick = {
                        status = "Listening..."
                        onListen { recognized ->
                            if (recognized.isBlank()) {
                                status = "Ready"
                                transcript = "மீண்டும் முயற்சிக்கவும்."
                            } else {
                                transcript = "நீங்கள்: $recognized"
                                status = "Thinking..."
                                onAskAI(recognized, selectedLanguage.second) { reply ->
                                    transcript = reply
                                    status = "Ready"
                                    onSpeak(reply, selectedLanguage.second)
                                }
                            }
                        }
                    },
                    modifier = Modifier.size(82.dp), shape = CircleShape
                ) { Icon(Icons.Default.Mic, contentDescription = "Speak to NOORA", modifier = Modifier.size(34.dp)) }
                Text("Tap the microphone and speak", color = Color(0xFFB6C7DE), fontSize = 12.sp)
                Text("AI connection requires your own secure backend deployment.", color = Color(0xFF71849E), fontSize = 11.sp)
            }
        }
    }
}
