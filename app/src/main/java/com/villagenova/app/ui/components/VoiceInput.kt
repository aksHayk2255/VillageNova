package com.villagenova.app.ui.components

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Bundle
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.VolumeOff
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.villagenova.app.ui.theme.VillageNovaTheme
import com.villagenova.app.utils.AppLanguage
import com.villagenova.app.utils.LocalAppLanguage
import com.villagenova.app.utils.LocalAppStrings
import com.villagenova.app.utils.LocalTtsEnabled
import java.util.Locale

@Composable
fun VoiceInputButton(
    onRecognized: (String) -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true
) {
    val context = LocalContext.current
    val language = LocalAppLanguage.current
    val strings = LocalAppStrings.current
    var listening by remember { mutableStateOf(false) }
    var recognizedText by remember { mutableStateOf("") }
    var errorText by remember { mutableStateOf<String?>(null) }
    var showDialog by remember { mutableStateOf(false) }
    var recognizer by remember { mutableStateOf<SpeechRecognizer?>(null) }

    fun stopRecognizer() {
        recognizer?.cancel()
        recognizer?.destroy()
        recognizer = null
        listening = false
    }

    fun startListening() {
        errorText = null
        recognizedText = ""
        if (!SpeechRecognizer.isRecognitionAvailable(context)) {
            errorText = strings.voiceUnavailableError
            showDialog = true
            return
        }
        val speechRecognizer = SpeechRecognizer.createSpeechRecognizer(context)
        recognizer = speechRecognizer
        speechRecognizer.setRecognitionListener(object : RecognitionListener {
            override fun onReadyForSpeech(params: Bundle?) {
                listening = true
            }

            override fun onBeginningOfSpeech() = Unit
            override fun onRmsChanged(rmsdB: Float) = Unit
            override fun onBufferReceived(buffer: ByteArray?) = Unit
            override fun onEndOfSpeech() {
                listening = false
            }

            override fun onError(error: Int) {
                listening = false
                errorText = when (error) {
                    SpeechRecognizer.ERROR_NO_MATCH -> strings.voiceNoSpeechError
                    SpeechRecognizer.ERROR_NETWORK,
                    SpeechRecognizer.ERROR_NETWORK_TIMEOUT -> strings.voiceNetworkError
                    SpeechRecognizer.ERROR_LANGUAGE_NOT_SUPPORTED,
                    SpeechRecognizer.ERROR_LANGUAGE_UNAVAILABLE -> strings.voiceUnsupportedLanguageError
                    SpeechRecognizer.ERROR_AUDIO,
                    SpeechRecognizer.ERROR_CLIENT,
                    SpeechRecognizer.ERROR_SERVER -> strings.voiceUnavailableError
                    else -> strings.voiceUnavailableError
                }
                showDialog = true
            }

            override fun onResults(results: Bundle) {
                listening = false
                val matches = results.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                recognizedText = matches?.firstOrNull().orEmpty()
                showDialog = recognizedText.isNotBlank()
                if (recognizedText.isBlank()) {
                    errorText = strings.voiceNoSpeechError
                    showDialog = true
                }
            }

            override fun onPartialResults(partialResults: Bundle) {
                val matches = partialResults.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                if (!matches.isNullOrEmpty()) recognizedText = matches[0]
            }

            override fun onEvent(eventType: Int, params: Bundle?) = Unit
        })

        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            putExtra(RecognizerIntent.EXTRA_LANGUAGE, language.bcp47Tag)
            putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
            putExtra(RecognizerIntent.EXTRA_PROMPT, strings.tapMicToSpeak)
        }
        listening = true
        speechRecognizer.startListening(intent)
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) startListening() else {
            errorText = strings.micPermissionDeniedError
            showDialog = true
        }
    }

    DisposableEffect(Unit) {
        onDispose { stopRecognizer() }
    }

    fun launchWithPermission() {
        if (ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) ==
            PackageManager.PERMISSION_GRANTED
        ) {
            startListening()
        } else {
            permissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
        }
    }

    FilledIconButton(
        onClick = {
            if (listening) {
                stopRecognizer()
            } else {
                launchWithPermission()
            }
        },
        enabled = enabled,
        colors = IconButtonDefaults.filledIconButtonColors(
            containerColor = if (listening) {
                VillageNovaTheme.colors.accentContainer
            } else {
                MaterialTheme.colorScheme.primaryContainer
            },
            contentColor = if (listening) {
                VillageNovaTheme.colors.onAccentContainer
            } else {
                MaterialTheme.colorScheme.onPrimaryContainer
            }
        ),
        modifier = modifier.size(40.dp)
    ) {
        Icon(
            imageVector = if (listening) Icons.Rounded.Stop else Icons.Rounded.Mic,
            contentDescription = strings.voiceSearchCdFallback(),
            modifier = Modifier.size(20.dp)
        )
    }

    if (showDialog) {
        AlertDialog(
            onDismissRequest = { showDialog = false },
            title = { Text(if (listening) strings.listeningInLanguage else strings.recognizedSpeechLabel) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    if (!errorText.isNullOrBlank()) {
                        Text(text = errorText.orEmpty())
                    } else {
                        OutlinedTextField(
                            value = recognizedText,
                            onValueChange = { recognizedText = it },
                            label = { Text(strings.recognizedSpeechLabel) },
                            modifier = Modifier.fillMaxWidth()
                        )
                        if (listening) {
                            Text(
                                text = strings.listeningInLanguage,
                                modifier = Modifier.align(Alignment.CenterHorizontally)
                            )
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        val query = recognizedText.trim()
                        if (query.isNotBlank()) {
                            showDialog = false
                            onRecognized(query)
                        }
                    },
                    enabled = recognizedText.isNotBlank()
                ) { Text(strings.submitVoiceQuery) }
            },
            dismissButton = {
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    if (errorText != null) {
                        TextButton(onClick = {
                            errorText = null
                            showDialog = false
                            launchWithPermission()
                        }) { Text(strings.retryVoice) }
                    }
                    TextButton(onClick = { stopRecognizer(); showDialog = false }) {
                        Text(strings.stopSpeakingCdFallback())
                    }
                }
            }
        )
    }
}

private fun com.villagenova.app.utils.VillageNovaStrings.voiceSearchCdFallback(): String =
    "Voice search"

private fun com.villagenova.app.utils.VillageNovaStrings.stopSpeakingCdFallback(): String =
    "Cancel"

@Composable
fun SpeakerButton(
    text: String,
    enabled: Boolean = true,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val language = LocalAppLanguage.current
    val strings = LocalAppStrings.current
    val ttsEnabled = LocalTtsEnabled.current
    var isSpeaking by remember { mutableStateOf(false) }
    var ttsReady by remember { mutableStateOf(false) }
    var ttsLanguageAvailable by remember { mutableStateOf(false) }
    var textToSpeech by remember { mutableStateOf<TextToSpeech?>(null) }

    DisposableEffect(context) {
        val tts = TextToSpeech(context) { status ->
            ttsReady = status == TextToSpeech.SUCCESS
        }
        tts.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
            override fun onStart(utteranceId: String?) {
                isSpeaking = true
            }

            override fun onDone(utteranceId: String?) {
                isSpeaking = false
            }

            override fun onError(utteranceId: String?) {
                isSpeaking = false
            }

            override fun onStop(utteranceId: String?, interrupted: Boolean) {
                isSpeaking = false
            }
        })
        textToSpeech = tts
        onDispose {
            tts.stop()
            tts.shutdown()
            textToSpeech = null
        }
    }

    LaunchedEffect(language, textToSpeech, ttsReady) {
        val tts = textToSpeech
        if (tts == null || !ttsReady) {
            ttsLanguageAvailable = false
            return@LaunchedEffect
        }

        tts.stop()
        isSpeaking = false
        val locale = Locale.forLanguageTag(language.bcp47Tag)
        ttsLanguageAvailable = tts.isLanguageAvailable(locale) >= TextToSpeech.LANG_AVAILABLE
        if (ttsLanguageAvailable) {
            ttsLanguageAvailable = tts.setLanguage(locale) >= TextToSpeech.LANG_AVAILABLE
        }
    }

    LaunchedEffect(ttsEnabled) {
        if (!ttsEnabled) {
            textToSpeech?.stop()
            isSpeaking = false
        }
    }

    FilledIconButton(
        onClick = {
            val tts = textToSpeech
            if (isSpeaking) {
                tts?.stop()
                isSpeaking = false
            } else if (ttsReady && ttsLanguageAvailable && tts != null) {
                val result = tts.speak(text, TextToSpeech.QUEUE_FLUSH, null, "villagenova_response")
                if (result == TextToSpeech.SUCCESS) isSpeaking = true
            }
        },
        enabled = enabled && ttsEnabled && ttsReady && ttsLanguageAvailable,
        colors = IconButtonDefaults.filledIconButtonColors(
            containerColor = MaterialTheme.colorScheme.primaryContainer,
            contentColor = MaterialTheme.colorScheme.onPrimaryContainer
        ),
        modifier = modifier.size(38.dp)
    ) {
        Icon(
            imageVector = if (isSpeaking) Icons.AutoMirrored.Rounded.VolumeOff else Icons.AutoMirrored.Rounded.VolumeUp,
            contentDescription = when {
                isSpeaking -> strings.stopSpeakingCd
                ttsEnabled && ttsReady && !ttsLanguageAvailable -> strings.voiceUnsupportedLanguageError
                else -> strings.speakAloudCd
            }
        )
    }
}
