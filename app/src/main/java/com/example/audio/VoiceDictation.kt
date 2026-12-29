package com.example.audio

import android.Manifest
import android.app.Activity
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Bundle
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.core.content.ContextCompat
import com.example.R
import java.util.Locale

@Stable
class VoiceDictationState(
    val isListening: Boolean,
    val level: Float,
    val toggle: () -> Unit,
    val stop: () -> Unit
)

@Composable
fun rememberVoiceDictation(
    currentText: String,
    onBeforeStart: () -> Unit = {},
    onFinalResult: (String) -> Unit = {},
    onTextResult: (String) -> Unit
): VoiceDictationState {
    val context = LocalContext.current
    val listeningStatusMsg = stringResource(R.string.voice_listening_status)
    val noServiceMsg = stringResource(R.string.voice_no_service)
    val permissionHintMsg = stringResource(R.string.voice_permission_hint)
    val noAudioWarningMsg = stringResource(R.string.voice_no_audio_warning)
    val noSpeechHeardMsg = stringResource(R.string.voice_no_speech_heard)
    val latestText by rememberUpdatedState(currentText)
    val latestCallback by rememberUpdatedState(onTextResult)
    val latestFinalCallback by rememberUpdatedState(onFinalResult)
    val latestBeforeStart by rememberUpdatedState(onBeforeStart)

    var isListening by remember { mutableStateOf(false) }
    var audioLevel by remember { mutableFloatStateOf(0f) }
    var basePrefix by remember { mutableStateOf("") }

    val recognizer = remember(context) {
        if (SpeechRecognizer.isRecognitionAvailable(context)) {
            SpeechRecognizer.createSpeechRecognizer(context)
        } else {
            null
        }
    }

    val intentFallbackLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) { result ->
        isListening = false
        audioLevel = 0f
        if (result.resultCode == Activity.RESULT_OK) {
            val spoken = result.data
                ?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)
                ?.firstOrNull()
                ?.trim()
            if (!spoken.isNullOrEmpty()) {
                val combined = mergeDictation(latestText, spoken)
                latestCallback(combined)
                latestFinalCallback(combined)
            }
        }
    }

    val preferredLangTag = remember {
        val current = Locale.getDefault()
        if (current.language == "hi" || current.language == "en") "en-IN" else current.toLanguageTag()
    }

    val launchSystemPrompt = remember(context, listeningStatusMsg, noServiceMsg, preferredLangTag) {
        {
            val fallbackIntent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                putExtra(
                    RecognizerIntent.EXTRA_LANGUAGE_MODEL,
                    RecognizerIntent.LANGUAGE_MODEL_FREE_FORM
                )
                putExtra(RecognizerIntent.EXTRA_LANGUAGE, preferredLangTag)
                putExtra(RecognizerIntent.EXTRA_LANGUAGE_PREFERENCE, preferredLangTag)
                putExtra(RecognizerIntent.EXTRA_ONLY_RETURN_LANGUAGE_PREFERENCE, false)
                putExtra(
                    RecognizerIntent.EXTRA_PROMPT,
                    listeningStatusMsg
                )
            }
            try {
                isListening = true
                intentFallbackLauncher.launch(fallbackIntent)
            } catch (_: Exception) {
                isListening = false
                Toast.makeText(
                    context,
                    noServiceMsg,
                    Toast.LENGTH_SHORT
                ).show()
            }
        }
    }

    val beginListening = remember(recognizer, context, launchSystemPrompt, preferredLangTag) {
        {
            latestBeforeStart()
            basePrefix = latestText.trimEnd()
            if (recognizer != null) {
                try {
                    recognizer.cancel()
                } catch (_: Exception) {
                }
                val speechIntent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                    putExtra(
                        RecognizerIntent.EXTRA_LANGUAGE_MODEL,
                        RecognizerIntent.LANGUAGE_MODEL_FREE_FORM
                    )
                    putExtra(RecognizerIntent.EXTRA_LANGUAGE, preferredLangTag)
                    putExtra(RecognizerIntent.EXTRA_LANGUAGE_PREFERENCE, preferredLangTag)
                    putExtra(RecognizerIntent.EXTRA_ONLY_RETURN_LANGUAGE_PREFERENCE, false)
                    putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
                    putExtra(RecognizerIntent.EXTRA_PREFER_OFFLINE, false)
                    putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_MINIMUM_LENGTH_MILLIS, 1500L)
                    putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_COMPLETE_SILENCE_LENGTH_MILLIS, 1800L)
                }
                try {
                    isListening = true
                    recognizer.startListening(speechIntent)
                } catch (_: Exception) {
                    launchSystemPrompt()
                }
            } else {
                launchSystemPrompt()
            }
        }
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            beginListening()
        } else {
            Toast.makeText(
                context,
                permissionHintMsg,
                Toast.LENGTH_SHORT
            ).show()
        }
    }

    DisposableEffect(recognizer) {
        if (recognizer != null) {
            recognizer.setRecognitionListener(object : RecognitionListener {
                override fun onReadyForSpeech(params: Bundle?) {
                    isListening = true
                }

                override fun onBeginningOfSpeech() {
                    isListening = true
                }

                override fun onRmsChanged(rmsdB: Float) {
                    audioLevel = ((rmsdB + 2f) / 10f).coerceIn(0f, 1f)
                }

                override fun onBufferReceived(buffer: ByteArray?) = Unit

                override fun onEndOfSpeech() {
                    audioLevel = 0f
                }

                override fun onError(error: Int) {
                    isListening = false
                    audioLevel = 0f
                    val msg = when (error) {
                        SpeechRecognizer.ERROR_AUDIO -> noAudioWarningMsg
                        SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS -> permissionHintMsg
                        SpeechRecognizer.ERROR_NETWORK,
                        SpeechRecognizer.ERROR_NETWORK_TIMEOUT ->
                            "Network error during dictation."
                        SpeechRecognizer.ERROR_NO_MATCH,
                        SpeechRecognizer.ERROR_SPEECH_TIMEOUT -> noSpeechHeardMsg
                        SpeechRecognizer.ERROR_RECOGNIZER_BUSY ->
                            "Mic is busy. Please try again in a moment."
                        SpeechRecognizer.ERROR_CLIENT,
                        SpeechRecognizer.ERROR_LANGUAGE_NOT_SUPPORTED,
                        SpeechRecognizer.ERROR_LANGUAGE_UNAVAILABLE -> {
                            launchSystemPrompt()
                            null
                        }
                        else -> noServiceMsg
                    }
                    if (msg != null) {
                        Toast.makeText(context, msg, Toast.LENGTH_LONG).show()
                    }
                }

                override fun onResults(results: Bundle?) {
                    isListening = false
                    audioLevel = 0f
                    val spoken = results
                        ?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                        ?.firstOrNull()
                        ?.trim()
                    if (!spoken.isNullOrEmpty()) {
                        val combined = mergeDictation(basePrefix, spoken)
                        latestCallback(combined)
                        latestFinalCallback(combined)
                    }
                }

                override fun onPartialResults(partialResults: Bundle?) {
                    val spoken = partialResults
                        ?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                        ?.firstOrNull()
                        ?.trim()
                    if (!spoken.isNullOrEmpty()) {
                        latestCallback(mergeDictation(basePrefix, spoken))
                    }
                }

                override fun onEvent(eventType: Int, params: Bundle?) = Unit
            })
        }

        onDispose {
            try {
                recognizer?.cancel()
                recognizer?.destroy()
            } catch (_: Exception) {
            }
        }
    }

    val stopFn: () -> Unit = remember(recognizer) {
        {
            isListening = false
            audioLevel = 0f
            try {
                recognizer?.stopListening()
            } catch (_: Exception) {
            }
        }
    }

    val toggleFn: () -> Unit = remember(context, isListening, permissionLauncher, beginListening, stopFn) {
        {
            if (isListening) {
                stopFn()
            } else {
                val granted = ContextCompat.checkSelfPermission(
                    context,
                    Manifest.permission.RECORD_AUDIO
                ) == PackageManager.PERMISSION_GRANTED
                if (granted) {
                    beginListening()
                } else {
                    permissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                }
            }
        }
    }

    return remember(isListening, audioLevel, toggleFn, stopFn) {
        VoiceDictationState(
            isListening = isListening,
            level = audioLevel,
            toggle = toggleFn,
            stop = stopFn
        )
    }
}

private fun mergeDictation(existing: String, addition: String): String {
    val cleanBase = existing.trimEnd()
    return if (cleanBase.isEmpty()) addition else "$cleanBase $addition"
}
