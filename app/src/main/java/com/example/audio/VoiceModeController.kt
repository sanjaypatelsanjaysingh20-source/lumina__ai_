package com.example.audio

import android.Manifest
import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Bundle
import android.provider.Settings
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import com.example.R
import kotlinx.coroutines.delay

private const val VOICE_WAVE_BARS = 20

enum class VoiceLanguage(
    val tag: String,
    val label: String,
    val shortLabel: String
) {
    HINGLISH("en-IN", "Hinglish / Auto", "HI / EN"),
    HINDI("hi-IN", "हिन्दी", "हिन्दी"),
    ENGLISH("en-US", "English", "EN")
}

sealed interface VoiceModeError {
    data class PermissionDenied(val permanentlyDenied: Boolean) : VoiceModeError
    data class RecognitionFailed(
        val message: String,
        val canFallbackToAudio: Boolean = false
    ) : VoiceModeError
}

@Stable
class VoiceModeState(
    val isListening: Boolean,
    val partialTranscript: String,
    val lastTranscript: String,
    val rmsLevel: Float,
    val waveform: List<Float>,
    val language: VoiceLanguage,
    val error: VoiceModeError?,
    val isSpeechRecognizerAvailable: Boolean,
    val startListening: () -> Unit,
    val stopAndSend: () -> Unit,
    val cancel: () -> Unit,
    val setLanguage: (VoiceLanguage) -> Unit,
    val clearError: () -> Unit,
    val openAppSettings: () -> Unit
)

@Composable
fun rememberVoiceModeState(
    onBeforeStart: () -> Unit = {},
    onTranscriptReady: (String) -> Unit
): VoiceModeState {
    val context = LocalContext.current
    val activity = remember(context) { context.findActivity() }

    val noSpeechMsg = stringResource(R.string.gemini_voice_live_no_speech)
    val networkErrorMsg = stringResource(R.string.gemini_voice_live_network_error)
    val busyErrorMsg = stringResource(R.string.gemini_voice_live_busy_error)
    val unavailableMsg = stringResource(R.string.gemini_voice_live_unavailable)
    val noAudioMsg = stringResource(R.string.voice_no_audio_warning)

    val latestBeforeStart by rememberUpdatedState(onBeforeStart)
    val latestOnTranscript by rememberUpdatedState(onTranscriptReady)

    var language by remember { mutableStateOf(VoiceLanguage.HINGLISH) }
    var isListening by remember { mutableStateOf(false) }
    var partialTranscript by remember { mutableStateOf("") }
    var lastTranscript by remember { mutableStateOf("") }
    var rmsLevel by remember { mutableFloatStateOf(0f) }
    var error by remember { mutableStateOf<VoiceModeError?>(null) }
    var ignoreNextCallbacks by remember { mutableStateOf(false) }
    var hasRequestedPermissionOnce by remember { mutableStateOf(false) }

    val waveform = remember {
        mutableStateListOf<Float>().apply {
            repeat(VOICE_WAVE_BARS) { add(0.14f) }
        }
    }

    val isAvailable = remember(context) {
        SpeechRecognizer.isRecognitionAvailable(context)
    }

    val recognizer = remember(context, isAvailable) {
        if (isAvailable) {
            try {
                SpeechRecognizer.createSpeechRecognizer(context)
            } catch (_: Exception) {
                null
            }
        } else {
            null
        }
    }

    val startRecognitionInternal: (VoiceLanguage) -> Unit = remember(recognizer, unavailableMsg) {
        { targetLang ->
            if (recognizer == null) {
                isListening = false
                error = VoiceModeError.RecognitionFailed(
                    message = unavailableMsg,
                    canFallbackToAudio = true
                )
            } else {
                latestBeforeStart()
                error = null
                partialTranscript = ""
                rmsLevel = 0f
                ignoreNextCallbacks = false
                for (i in waveform.indices) waveform[i] = 0.14f

                try {
                    recognizer.cancel()
                } catch (_: Exception) {
                }

                val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                    putExtra(
                        RecognizerIntent.EXTRA_LANGUAGE_MODEL,
                        RecognizerIntent.LANGUAGE_MODEL_FREE_FORM
                    )
                    putExtra(RecognizerIntent.EXTRA_LANGUAGE, targetLang.tag)
                    putExtra(RecognizerIntent.EXTRA_LANGUAGE_PREFERENCE, targetLang.tag)
                    putExtra(RecognizerIntent.EXTRA_ONLY_RETURN_LANGUAGE_PREFERENCE, false)
                    putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
                    putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 3)
                    putExtra(RecognizerIntent.EXTRA_PREFER_OFFLINE, false)
                    putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_MINIMUM_LENGTH_MILLIS, 1200L)
                    putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_COMPLETE_SILENCE_LENGTH_MILLIS, 1600L)
                    putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_POSSIBLY_COMPLETE_SILENCE_LENGTH_MILLIS, 1300L)
                }

                try {
                    isListening = true
                    recognizer.startListening(intent)
                } catch (_: Exception) {
                    isListening = false
                    rmsLevel = 0f
                    error = VoiceModeError.RecognitionFailed(
                        message = unavailableMsg,
                        canFallbackToAudio = true
                    )
                }
            }
        }
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            error = null
            startRecognitionInternal(language)
        } else {
            isListening = false
            rmsLevel = 0f
            val canShowRationale = activity?.let {
                ActivityCompat.shouldShowRequestPermissionRationale(
                    it,
                    Manifest.permission.RECORD_AUDIO
                )
            } ?: false
            val permanentlyDenied = hasRequestedPermissionOnce && !canShowRationale
            error = VoiceModeError.PermissionDenied(permanentlyDenied = permanentlyDenied)
        }
    }

    val requestPermissionAndStart: (VoiceLanguage) -> Unit = remember(context, permissionLauncher, startRecognitionInternal) {
        { targetLang ->
            val granted = ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.RECORD_AUDIO
            ) == PackageManager.PERMISSION_GRANTED
            if (granted) {
                startRecognitionInternal(targetLang)
            } else {
                hasRequestedPermissionOnce = true
                isListening = false
                error = null
                permissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
            }
        }
    }

    DisposableEffect(recognizer) {
        recognizer?.setRecognitionListener(object : RecognitionListener {
            override fun onReadyForSpeech(params: Bundle?) {
                if (!ignoreNextCallbacks) {
                    isListening = true
                    error = null
                }
            }

            override fun onBeginningOfSpeech() {
                if (!ignoreNextCallbacks) {
                    isListening = true
                }
            }

            override fun onRmsChanged(rmsdB: Float) {
                if (!ignoreNextCallbacks) {
                    rmsLevel = ((rmsdB + 2f) / 10f).coerceIn(0f, 1f)
                }
            }

            override fun onBufferReceived(buffer: ByteArray?) = Unit

            override fun onEndOfSpeech() {
                rmsLevel = 0f
            }

            override fun onError(errorCode: Int) {
                if (ignoreNextCallbacks) {
                    ignoreNextCallbacks = false
                    return
                }
                isListening = false
                rmsLevel = 0f

                // If we already captured partial speech and the recognizer timed out or returned no-match,
                // submit that recognized text instead of throwing it away.
                val captured = partialTranscript.trim()
                if (captured.isNotEmpty() && (
                        errorCode == SpeechRecognizer.ERROR_NO_MATCH ||
                            errorCode == SpeechRecognizer.ERROR_SPEECH_TIMEOUT
                        )
                ) {
                    lastTranscript = captured
                    partialTranscript = ""
                    error = null
                    latestOnTranscript(captured)
                    return
                }

                error = when (errorCode) {
                    SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS -> {
                        val canShowRationale = activity?.let {
                            ActivityCompat.shouldShowRequestPermissionRationale(
                                it,
                                Manifest.permission.RECORD_AUDIO
                            )
                        } ?: false
                        VoiceModeError.PermissionDenied(permanentlyDenied = !canShowRationale)
                    }
                    SpeechRecognizer.ERROR_AUDIO -> VoiceModeError.RecognitionFailed(
                        message = noAudioMsg,
                        canFallbackToAudio = false
                    )
                    SpeechRecognizer.ERROR_NETWORK,
                    SpeechRecognizer.ERROR_NETWORK_TIMEOUT -> VoiceModeError.RecognitionFailed(
                        message = networkErrorMsg,
                        canFallbackToAudio = true
                    )
                    SpeechRecognizer.ERROR_NO_MATCH,
                    SpeechRecognizer.ERROR_SPEECH_TIMEOUT -> VoiceModeError.RecognitionFailed(
                        message = noSpeechMsg,
                        canFallbackToAudio = false
                    )
                    SpeechRecognizer.ERROR_RECOGNIZER_BUSY -> VoiceModeError.RecognitionFailed(
                        message = busyErrorMsg,
                        canFallbackToAudio = true
                    )
                    SpeechRecognizer.ERROR_LANGUAGE_NOT_SUPPORTED,
                    SpeechRecognizer.ERROR_LANGUAGE_UNAVAILABLE,
                    SpeechRecognizer.ERROR_CLIENT -> VoiceModeError.RecognitionFailed(
                        message = unavailableMsg,
                        canFallbackToAudio = true
                    )
                    else -> VoiceModeError.RecognitionFailed(
                        message = unavailableMsg,
                        canFallbackToAudio = true
                    )
                }
            }

            override fun onResults(results: Bundle?) {
                if (ignoreNextCallbacks) {
                    ignoreNextCallbacks = false
                    return
                }
                isListening = false
                rmsLevel = 0f
                val spoken = results
                    ?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                    ?.firstOrNull()
                    ?.trim()
                    .orEmpty()
                    .ifEmpty { partialTranscript.trim() }

                if (spoken.isNotEmpty()) {
                    lastTranscript = spoken
                    partialTranscript = ""
                    error = null
                    latestOnTranscript(spoken)
                } else {
                    error = VoiceModeError.RecognitionFailed(
                        message = noSpeechMsg,
                        canFallbackToAudio = false
                    )
                }
            }

            override fun onPartialResults(partialResults: Bundle?) {
                if (ignoreNextCallbacks) return
                val spoken = partialResults
                    ?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                    ?.firstOrNull()
                    ?.trim()
                if (!spoken.isNullOrEmpty()) {
                    partialTranscript = spoken
                }
            }

            override fun onEvent(eventType: Int, params: Bundle?) = Unit
        })

        onDispose {
            ignoreNextCallbacks = true
            try {
                recognizer?.cancel()
                recognizer?.destroy()
            } catch (_: Exception) {
            }
        }
    }

    LaunchedEffect(isListening) {
        while (isListening) {
            val target = rmsLevel.coerceIn(0.12f, 1.0f)
            if (waveform.isNotEmpty()) {
                waveform.removeAt(0)
                waveform.add(target)
            }
            delay(85L)
        }
    }

    val startFn: () -> Unit = remember(requestPermissionAndStart) {
        { requestPermissionAndStart(language) }
    }

    val stopAndSendFn: () -> Unit = remember(recognizer) {
        {
            val captured = partialTranscript.trim()
            if (captured.isNotEmpty()) {
                ignoreNextCallbacks = true
                isListening = false
                rmsLevel = 0f
                try {
                    recognizer?.cancel()
                } catch (_: Exception) {
                }
                lastTranscript = captured
                partialTranscript = ""
                error = null
                latestOnTranscript(captured)
            } else {
                // Ask Android SpeechRecognizer to finalize whatever audio has been buffered.
                try {
                    recognizer?.stopListening()
                } catch (_: Exception) {
                    isListening = false
                    rmsLevel = 0f
                }
            }
        }
    }

    val cancelFn: () -> Unit = remember(recognizer) {
        {
            ignoreNextCallbacks = true
            isListening = false
            partialTranscript = ""
            rmsLevel = 0f
            try {
                recognizer?.cancel()
            } catch (_: Exception) {
            }
        }
    }

    val setLanguageFn: (VoiceLanguage) -> Unit = remember(requestPermissionAndStart, cancelFn) {
        { next ->
            language = next
            error = null
            if (isListening) {
                cancelFn()
                requestPermissionAndStart(next)
            }
        }
    }

    val clearErrorFn: () -> Unit = remember {
        { error = null }
    }

    val openSettingsFn: () -> Unit = remember(context) {
        {
            val settingsIntent = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
                data = Uri.fromParts("package", context.packageName, null)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            try {
                context.startActivity(settingsIntent)
            } catch (_: Exception) {
            }
        }
    }

    return remember(
        isListening,
        partialTranscript,
        lastTranscript,
        rmsLevel,
        waveform.toList(),
        language,
        error,
        recognizer,
        startFn,
        stopAndSendFn,
        cancelFn,
        setLanguageFn,
        clearErrorFn,
        openSettingsFn
    ) {
        VoiceModeState(
            isListening = isListening,
            partialTranscript = partialTranscript,
            lastTranscript = lastTranscript,
            rmsLevel = rmsLevel,
            waveform = waveform.toList(),
            language = language,
            error = error,
            isSpeechRecognizerAvailable = recognizer != null,
            startListening = startFn,
            stopAndSend = stopAndSendFn,
            cancel = cancelFn,
            setLanguage = setLanguageFn,
            clearError = clearErrorFn,
            openAppSettings = openSettingsFn
        )
    }
}

private tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}
