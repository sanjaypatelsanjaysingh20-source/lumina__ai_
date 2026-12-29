package com.example.audio

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.media.MediaPlayer
import android.media.MediaRecorder
import android.os.Build
import android.util.Log
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.core.content.ContextCompat
import com.example.R
import kotlinx.coroutines.delay
import java.io.File
import java.util.UUID

private const val TAG = "VoiceRecorder"
private const val WAVEFORM_BARS = 24
private const val MAX_RECORDING_SECONDS = 300

data class RecordedVoiceClip(
    val filePath: String,
    val durationSec: Int
)

@Stable
class VoiceRecorderState(
    val isRecording: Boolean,
    val elapsedSeconds: Int,
    val amplitudes: List<Float>,
    val isSilentWarning: Boolean,
    val start: () -> Unit,
    val cancel: () -> Unit,
    val finishAndSend: () -> Unit
)

@Composable
fun rememberVoiceRecorder(
    onBeforeStart: () -> Unit = {},
    onClipReady: (RecordedVoiceClip) -> Unit
): VoiceRecorderState {
    val context = LocalContext.current
    val recordErrorMsg = stringResource(R.string.voice_record_error)
    val tooShortMsg = stringResource(R.string.voice_too_short)
    val permissionHintMsg = stringResource(R.string.voice_permission_hint)
    val latestCallback by rememberUpdatedState(onClipReady)
    val latestBeforeStart by rememberUpdatedState(onBeforeStart)

    var isRecording by remember { mutableStateOf(false) }
    var elapsedSeconds by remember { mutableIntStateOf(0) }
    var isSilentWarning by remember { mutableStateOf(false) }
    var startTimeMs by remember { mutableLongStateOf(0L) }
    var activeFile by remember { mutableStateOf<File?>(null) }
    var activeRecorder by remember { mutableStateOf<MediaRecorder?>(null) }
    val amplitudes = remember {
        mutableStateListOf<Float>().apply {
            repeat(WAVEFORM_BARS) { add(0.14f) }
        }
    }

    fun releaseRecorder() {
        try {
            activeRecorder?.release()
        } catch (_: Exception) {
        }
        activeRecorder = null
    }

    fun startInternal() {
        if (isRecording) return
        latestBeforeStart()
        val dir = File(context.filesDir, "voice_notes").apply { mkdirs() }
        val outputFile = File(dir, "voice_${UUID.randomUUID()}.m4a")
        val recorder = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            MediaRecorder(context)
        } else {
            @Suppress("DEPRECATION")
            MediaRecorder()
        }

        try {
            recorder.apply {
                setAudioSource(MediaRecorder.AudioSource.MIC)
                setOutputFormat(MediaRecorder.OutputFormat.MPEG_4)
                setAudioEncoder(MediaRecorder.AudioEncoder.AAC)
                setAudioSamplingRate(44_100)
                setAudioEncodingBitRate(96_000)
                setAudioChannels(1)
                setOutputFile(outputFile.absolutePath)
                prepare()
                start()
            }
            activeRecorder = recorder
            activeFile = outputFile
            startTimeMs = System.currentTimeMillis()
            elapsedSeconds = 0
            isSilentWarning = false
            for (i in amplitudes.indices) amplitudes[i] = 0.14f
            isRecording = true
        } catch (e: Exception) {
            Log.e(TAG, "Failed to start MediaRecorder", e)
            try {
                recorder.release()
            } catch (_: Exception) {
            }
            outputFile.delete()
            isRecording = false
            Toast.makeText(
                context,
                recordErrorMsg,
                Toast.LENGTH_SHORT
            ).show()
        }
    }

    fun cancelInternal() {
        if (!isRecording) return
        isRecording = false
        isSilentWarning = false
        try {
            activeRecorder?.stop()
        } catch (_: Exception) {
        }
        releaseRecorder()
        activeFile?.delete()
        activeFile = null
        elapsedSeconds = 0
    }

    fun finishInternal() {
        if (!isRecording) return
        val durationSec = ((System.currentTimeMillis() - startTimeMs) / 1000L).toInt().coerceAtLeast(1)
        val file = activeFile
        isRecording = false
        isSilentWarning = false
        var stoppedCleanly = false
        try {
            activeRecorder?.stop()
            stoppedCleanly = true
        } catch (e: Exception) {
            Log.w(TAG, "Recorder stop threw (recording too short)", e)
        } finally {
            releaseRecorder()
            activeFile = null
            elapsedSeconds = 0
        }

        if (stoppedCleanly && file != null && file.exists() && file.length() > 512L) {
            latestCallback(RecordedVoiceClip(file.absolutePath, durationSec))
        } else {
            file?.delete()
            Toast.makeText(
                context,
                tooShortMsg,
                Toast.LENGTH_SHORT
            ).show()
        }
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            startInternal()
        } else {
            Toast.makeText(
                context,
                permissionHintMsg,
                Toast.LENGTH_SHORT
            ).show()
        }
    }

    LaunchedEffect(isRecording) {
        var silentTicks = 0
        var heardAudio = false
        while (isRecording) {
            val seconds = ((System.currentTimeMillis() - startTimeMs) / 1000L).toInt()
            elapsedSeconds = seconds
            if (seconds >= MAX_RECORDING_SECONDS) {
                finishInternal()
                break
            }
            val rawAmp = try {
                activeRecorder?.maxAmplitude ?: 0
            } catch (_: Exception) {
                0
            }
            if (rawAmp > 120) {
                heardAudio = true
                isSilentWarning = false
                silentTicks = 0
            } else if (!heardAudio) {
                silentTicks++
                if (silentTicks >= 28) { // ~2.5s of pure silence
                    isSilentWarning = true
                }
            }
            // Sensitive curve so normal speaking volume animates the waveform clearly
            val normalized = (kotlin.math.sqrt(rawAmp.toFloat().coerceAtLeast(0f) / 18_000f))
                .coerceIn(0.12f, 1.0f)
            if (amplitudes.isNotEmpty()) {
                amplitudes.removeAt(0)
                amplitudes.add(normalized)
            }
            delay(90L)
        }
    }

    DisposableEffect(Unit) {
        onDispose {
            if (isRecording) {
                try {
                    activeRecorder?.stop()
                } catch (_: Exception) {
                }
                activeFile?.delete()
            }
            releaseRecorder()
        }
    }

    val startFn: () -> Unit = remember(context) {
        {
            val granted = ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.RECORD_AUDIO
            ) == PackageManager.PERMISSION_GRANTED
            if (granted) {
                startInternal()
            } else {
                permissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
            }
        }
    }

    val cancelFn: () -> Unit = remember { { cancelInternal() } }
    val finishFn: () -> Unit = remember { { finishInternal() } }

    return remember(
        isRecording,
        elapsedSeconds,
        amplitudes.toList(),
        isSilentWarning,
        startFn,
        cancelFn,
        finishFn
    ) {
        VoiceRecorderState(
            isRecording = isRecording,
            elapsedSeconds = elapsedSeconds,
            amplitudes = amplitudes.toList(),
            isSilentWarning = isSilentWarning,
            start = startFn,
            cancel = cancelFn,
            finishAndSend = finishFn
        )
    }
}

@Stable
class VoicePlaybackState(
    val playingPath: String?,
    val progress: Float,
    val togglePlay: (String) -> Unit
)

@Composable
fun rememberVoicePlayer(): VoicePlaybackState {
    val context = LocalContext.current
    val playbackErrorMsg = stringResource(R.string.voice_playback_error)
    var playingPath by remember { mutableStateOf<String?>(null) }
    var progress by remember { mutableFloatStateOf(0f) }
    var mediaPlayer by remember { mutableStateOf<MediaPlayer?>(null) }

    fun stopPlayback() {
        try {
            mediaPlayer?.stop()
        } catch (_: Exception) {
        }
        try {
            mediaPlayer?.release()
        } catch (_: Exception) {
        }
        mediaPlayer = null
        playingPath = null
        progress = 0f
    }

    LaunchedEffect(playingPath) {
        while (playingPath != null) {
            val mp = mediaPlayer
            if (mp != null && mp.isPlaying) {
                val dur = mp.duration.coerceAtLeast(1)
                progress = (mp.currentPosition.toFloat() / dur.toFloat()).coerceIn(0f, 1f)
            }
            delay(80L)
        }
    }

    DisposableEffect(Unit) {
        onDispose { stopPlayback() }
    }

    val toggleFn: (String) -> Unit = remember(context) {
        { path ->
            if (playingPath == path) {
                stopPlayback()
            } else {
                stopPlayback()
                val file = File(path)
                if (file.exists()) {
                    try {
                        val mp = MediaPlayer().apply {
                            setDataSource(path)
                            setOnCompletionListener {
                                stopPlayback()
                            }
                            prepare()
                            start()
                        }
                        mediaPlayer = mp
                        playingPath = path
                        progress = 0f
                    } catch (e: Exception) {
                        Log.e(TAG, "Failed to play voice clip", e)
                        Toast.makeText(
                            context,
                            playbackErrorMsg,
                            Toast.LENGTH_SHORT
                        ).show()
                        stopPlayback()
                    }
                }
            }
        }
    }

    return remember(playingPath, progress, toggleFn) {
        VoicePlaybackState(
            playingPath = playingPath,
            progress = progress,
            togglePlay = toggleFn
        )
    }
}

fun formatDuration(seconds: Int): String {
    val safe = seconds.coerceAtLeast(0)
    val mins = safe / 60
    val secs = safe % 60
    return "$mins:${secs.toString().padStart(2, '0')}"
}
