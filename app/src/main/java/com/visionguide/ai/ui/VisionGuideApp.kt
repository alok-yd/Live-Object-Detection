package com.visionguide.ai.ui

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Bundle
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.lifecycle.LifecycleOwner
import com.visionguide.ai.assistant.AssistantClient
import com.visionguide.ai.camera.LiveCameraPreview
import com.visionguide.ai.domain.AlertGate
import com.visionguide.ai.domain.DetectedObject
import com.visionguide.ai.domain.SceneSummary
import com.visionguide.ai.domain.SpatialZone
import com.visionguide.ai.domain.VoiceCommand
import com.visionguide.ai.domain.VoiceCommandParser
import com.visionguide.ai.voice.SpeechOutput
import kotlinx.coroutines.launch

private val AppBackground = Color(0xFF08111F)
private val PanelBackground = Color(0xFF111F32)
private val Accent = Color(0xFF63E6C2)
private val MutedText = Color(0xFFB4C1D2)

@Composable
fun VisionGuideApp(lifecycleOwner: LifecycleOwner) {
    val context = LocalContext.current
    val speech = remember { SpeechOutput(context) }
    val alertGate = remember { AlertGate() }
    val scope = rememberCoroutineScope()

    var cameraActive by remember { mutableStateOf(false) }
    var languageTag by remember { mutableStateOf("en-IN") }
    var detections by remember { mutableStateOf<List<DetectedObject>>(emptyList()) }
    var status by remember { mutableStateOf("Camera is paused. Start assistance when you are ready.") }
    var lastSpoken by remember {
        mutableStateOf("Welcome to VisionGuide AI. This app supplements, not replaces, established mobility aids.")
    }
    var listening by remember { mutableStateOf(false) }
    var cloudBusy by remember { mutableStateOf(false) }

    LaunchedEffect(languageTag) { speech.setLanguage(languageTag) }

    val handleCommand: (String) -> Unit = { raw ->
        when (VoiceCommandParser.parse(raw)) {
            VoiceCommand.DESCRIBE -> {
                val message = SceneSummary.describe(detections)
                lastSpoken = message
                status = message
                speech.speak(message)
            }
            VoiceCommand.LEFT -> {
                val message = SceneSummary.describe(detections, SpatialZone.LEFT)
                lastSpoken = message
                status = message
                speech.speak(message)
            }
            VoiceCommand.RIGHT -> {
                val message = SceneSummary.describe(detections, SpatialZone.RIGHT)
                lastSpoken = message
                status = message
                speech.speak(message)
            }
            VoiceCommand.CENTRE -> {
                val message = SceneSummary.describe(detections, SpatialZone.CENTRE)
                lastSpoken = message
                status = message
                speech.speak(message)
            }
            VoiceCommand.FIND_DOOR -> {
                val door = detections.firstOrNull { it.label.contains("door", ignoreCase = true) }
                val message = if (door == null) {
                    "I cannot identify a door in the current frame. This detector may not support door recognition."
                } else {
                    "A door-like label appears in the ${SceneSummary.zoneOf(door).spokenName} region of your camera view."
                }
                lastSpoken = message
                status = message
                speech.speak(message)
            }
            VoiceCommand.READ_TEXT -> {
                val message = "Text reading is not included in this first build yet."
                lastSpoken = message
                status = message
                speech.speak(message)
            }
            VoiceCommand.REPEAT -> {
                status = "Repeating the last message."
                speech.speak(lastSpoken)
            }
            VoiceCommand.STOP -> {
                speech.stop()
                status = "Speech stopped."
            }
            VoiceCommand.HINDI -> {
                languageTag = "hi-IN"
                val message = "भाषा हिंदी में बदल दी गई है।"
                lastSpoken = message
                status = message
                speech.setLanguage(languageTag)
                speech.speak(message)
            }
            VoiceCommand.ENGLISH -> {
                languageTag = "en-IN"
                val message = "Language changed to English."
                lastSpoken = message
                status = message
                speech.setLanguage(languageTag)
                speech.speak(message)
            }
            VoiceCommand.HELP -> {
                val message = "You can ask me to describe the surroundings, tell you what appears on the left or right, find a door, repeat, stop speaking, or switch language."
                lastSpoken = message
                status = message
                speech.speak(message)
            }
            VoiceCommand.UNKNOWN -> {
                val message = "I did not understand that command. Say help to hear available commands."
                status = message
                speech.speak(message)
            }
        }
    }
    val currentHandler = rememberUpdatedState(handleCommand)

    val speechRecognizer = remember(context) {
        if (SpeechRecognizer.isRecognitionAvailable(context)) {
            SpeechRecognizer.createSpeechRecognizer(context)
        } else null
    }

    DisposableEffect(speechRecognizer) {
        speechRecognizer?.setRecognitionListener(object : RecognitionListener {
            override fun onReadyForSpeech(params: Bundle?) {
                listening = true
                status = "Listening. Ask a question about the current camera view."
            }
            override fun onBeginningOfSpeech() = Unit
            override fun onRmsChanged(rmsdB: Float) = Unit
            override fun onBufferReceived(buffer: ByteArray?) = Unit
            override fun onEndOfSpeech() { listening = false }
            override fun onError(error: Int) {
                listening = false
                status = "Speech recognition is unavailable right now. You can try again."
            }
            override fun onResults(results: Bundle?) {
                listening = false
                val spoken = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)?.firstOrNull()
                if (!spoken.isNullOrBlank()) currentHandler.value(spoken)
                else status = "I did not receive speech. Please try again."
            }
            override fun onPartialResults(partialResults: Bundle?) = Unit
            override fun onEvent(eventType: Int, params: Bundle?) = Unit
        })
        onDispose { speechRecognizer?.destroy() }
    }

    val cameraPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        cameraActive = granted
        status = if (granted) {
            "Camera assistance started. Descriptions refer to the camera image."
        } else {
            "Camera permission is required for live visual assistance."
        }
        speech.speak(status)
    }

    val microphonePermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) startListening(speechRecognizer, languageTag) { status = it }
        else {
            status = "Microphone permission was not granted. Camera detection can still run."
            speech.speak(status)
        }
    }

    val onDetections: (List<DetectedObject>) -> Unit = { current ->
        detections = current
        alertGate.nextAnnouncement(current, System.currentTimeMillis())?.let { message ->
            lastSpoken = message
            status = message
            speech.speak(message, interrupt = false)
        }
    }

    MaterialTheme(colorScheme = darkColorScheme(
        primary = Accent,
        onPrimary = Color(0xFF06241D),
        background = AppBackground,
        surface = PanelBackground,
        onSurface = Color.White
    )) {
        Surface(modifier = Modifier.fillMaxSize(), color = AppBackground) {
            Column(
                modifier = Modifier.fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 18.dp, vertical = 20.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text("VISIONGUIDE AI", color = Accent, fontSize = 13.sp, fontWeight = FontWeight.Bold, letterSpacing = 2.sp)
                    Text("See your surroundings through sound.", color = Color.White, fontSize = 25.sp, fontWeight = FontWeight.Bold)
                    Text("Local-first visual assistance for blind and low-vision users", color = MutedText, fontSize = 14.sp)
                }

                Card(colors = CardDefaults.cardColors(containerColor = PanelBackground), shape = RoundedCornerShape(24.dp)) {
                    Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text("LIVE CAMERA", color = Color.White, fontWeight = FontWeight.Bold)
                            Spacer(Modifier.weight(1f))
                            Text(
                                if (cameraActive) "ACTIVE" else "PAUSED",
                                color = if (cameraActive) Accent else MutedText,
                                fontWeight = FontWeight.Bold,
                                fontSize = 12.sp
                            )
                        }
                        Box(
                            modifier = Modifier.fillMaxWidth().height(310.dp)
                                .clip(RoundedCornerShape(18.dp))
                                .background(Color(0xFF03070D))
                        ) {
                            LiveCameraPreview(
                                active = cameraActive,
                                lifecycleOwner = lifecycleOwner,
                                detections = detections,
                                onDetections = onDetections,
                                modifier = Modifier.fillMaxSize()
                            )
                            if (!cameraActive) {
                                Text("Camera preview is paused", modifier = Modifier.align(Alignment.Center), color = MutedText)
                            }
                        }
                        Text(
                            "Detected labels: ${detections.map { it.label }.distinct().take(5).joinToString().ifBlank { "None yet" }}",
                            color = MutedText,
                            fontSize = 13.sp
                        )
                    }
                }

                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                    Button(
                        onClick = {
                            if (ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED) {
                                cameraActive = true
                                status = "Camera assistance started."
                            } else cameraPermissionLauncher.launch(Manifest.permission.CAMERA)
                        },
                        modifier = Modifier.weight(1f).height(58.dp)
                            .semantics { contentDescription = "Start live visual assistance" },
                        colors = ButtonDefaults.buttonColors(containerColor = Accent)
                    ) {
                        Text("Start assistance", fontWeight = FontWeight.Bold)
                    }
                    OutlinedButton(
                        onClick = {
                            cameraActive = false
                            speech.stop()
                            status = "Assistance stopped. Camera analysis is off."
                        },
                        modifier = Modifier.weight(1f).height(58.dp)
                            .semantics { contentDescription = "Stop camera assistance and speech" }
                    ) { Text("Stop") }
                }

                Card(colors = CardDefaults.cardColors(containerColor = PanelBackground)) {
                    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text("VOICE ASSISTANT", color = Color.White, fontWeight = FontWeight.Bold)
                        Text(status, color = MutedText, fontSize = 14.sp)
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                            Button(
                                onClick = {
                                    if (speechRecognizer == null) {
                                        status = "Speech recognition is not available on this device."
                                        speech.speak(status)
                                    } else if (ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED) {
                                        startListening(speechRecognizer, languageTag) { status = it }
                                    } else microphonePermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                                },
                                modifier = Modifier.weight(1f).height(54.dp)
                                    .semantics { contentDescription = "Ask VisionGuide a voice question" }
                            ) { Text(if (listening) "Listening…" else "Ask by voice") }
                            OutlinedButton(
                                onClick = {
                                    speech.speak(lastSpoken)
                                    status = "Repeating the last guidance."
                                },
                                modifier = Modifier.weight(1f).height(54.dp)
                            ) { Text("Repeat") }
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                            OutlinedButton(
                                onClick = {
                                    if (!cloudBusy) {
                                        cloudBusy = true
                                        status = "Preparing an optional scene explanation…"
                                        scope.launch {
                                            try {
                                                val response = AssistantClient.describeScene(SceneSummary.forAssistant(detections))
                                                lastSpoken = response
                                                status = response
                                                speech.speak(response)
                                            } catch (error: Exception) {
                                                status = error.message ?: "Cloud assistant is unavailable. Local detection remains active."
                                                speech.speak(status)
                                            } finally {
                                                cloudBusy = false
                                            }
                                        }
                                    }
                                },
                                modifier = Modifier.weight(1f).height(52.dp),
                                enabled = !cloudBusy
                            ) { Text(if (cloudBusy) "Connecting…" else "Ask cloud AI") }
                            OutlinedButton(
                                onClick = {
                                    languageTag = if (languageTag == "en-IN") "hi-IN" else "en-IN"
                                    val message = if (languageTag == "hi-IN") "भाषा हिंदी में बदल दी गई है।" else "Language changed to English."
                                    lastSpoken = message
                                    status = message
                                    speech.speak(message)
                                },
                                modifier = Modifier.weight(1f).height(52.dp)
                            ) { Text(if (languageTag == "en-IN") "हिंदी" else "English") }
                        }
                        Text(
                            "Voice input uses the speech-recognition service available on your Android device. It may require network access.",
                            color = MutedText,
                            fontSize = 11.sp
                        )
                    }
                }

                Card(colors = CardDefaults.cardColors(containerColor = PanelBackground)) {
                    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("CURRENT OBSERVATIONS", color = Color.White, fontWeight = FontWeight.Bold)
                        Text(SceneSummary.describe(detections), color = MutedText, fontSize = 14.sp)
                        Text(
                            "Image position is not physical distance or proof of a safe walking path.",
                            color = Color(0xFFFFD18A),
                            fontSize = 12.sp
                        )
                    }
                }

                Text(
                    "SAFETY NOTICE: VisionGuide AI is experimental. It does not detect every obstacle, cannot verify a safe route or road crossing, and does not replace a white cane, guide dog, or mobility training. Test only in a controlled, supervised environment.",
                    color = MutedText,
                    fontSize = 12.sp,
                    modifier = Modifier.padding(bottom = 12.dp)
                )
            }
        }
    }

    DisposableEffect(speech) {
        onDispose { speech.close() }
    }
}

private fun startListening(
    recognizer: SpeechRecognizer?,
    languageTag: String,
    onStatus: (String) -> Unit
) {
    if (recognizer == null) {
        onStatus("Speech recognition is not available on this device.")
        return
    }
    try {
        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            putExtra(RecognizerIntent.EXTRA_LANGUAGE, languageTag)
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_PREFERENCE, languageTag)
            putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, false)
            putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 3)
        }
        recognizer.startListening(intent)
        onStatus("Starting speech recognition…")
    } catch (error: Exception) {
        onStatus(error.message ?: "Could not start speech recognition.")
    }
}
