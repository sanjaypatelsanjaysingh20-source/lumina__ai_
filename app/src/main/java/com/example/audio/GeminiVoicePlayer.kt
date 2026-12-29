package com.example.audio

import android.content.Context
import android.media.MediaPlayer
import android.os.Handler
import android.os.Looper
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import android.util.Log
import com.example.ai.SynthesizedAudio
import com.example.model.VoiceStyle
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.util.Locale
import java.util.UUID

private const val TAG = "GeminiVoicePlayer"

class GeminiVoicePlayer(private val appContext: Context) {
    private var mediaPlayer: MediaPlayer? = null
    private var textToSpeech: TextToSpeech? = null
    private var isTtsReady = false
    private var isTtsInitializing = false
    private var pendingLocalSpeech: PendingLocalSpeech? = null
    private val mainHandler = Handler(Looper.getMainLooper())

    private data class PendingLocalSpeech(
        val text: String,
        val style: VoiceStyle,
        val speed: Float,
        val onStart: () -> Unit,
        val onComplete: () -> Unit,
        val onError: (String) -> Unit
    )

    fun cacheDir(): File = File(appContext.filesDir, "gemini_voices").apply { mkdirs() }

    private fun sanitizeKey(key: String): String =
        key.replace(Regex("[^a-zA-Z0-9_-]"), "_").take(120)

    fun cachedFileFor(key: String, ext: String): File = File(cacheDir(), "${sanitizeKey(key)}.${ext}")

    fun findCachedFile(key: String): File? {
        val dir = cacheDir()
        val safe = sanitizeKey(key)
        return listOf("wav", "mp3", "m4a", "ogg")
            .map { File(dir, "$safe.$it") }
            .firstOrNull { it.exists() && it.length() > 64L }
    }

    suspend fun saveToCache(key: String, audio: SynthesizedAudio): File =
        withContext(Dispatchers.IO) {
            val dir = cacheDir()
            val existing = dir.listFiles()?.sortedBy { it.lastModified() }.orEmpty()
            if (existing.size >= 40) {
                existing.take(existing.size - 35).forEach { it.delete() }
            }
            val file = cachedFileFor(key, audio.fileExtension)
            file.writeBytes(audio.bytes)
            file
        }

    fun getCacheSizeBytes(): Long = try {
        cacheDir().listFiles()?.sumOf { it.length() } ?: 0L
    } catch (_: Exception) {
        0L
    }

    suspend fun clearCache() = withContext(Dispatchers.IO) {
        try {
            stop()
            cacheDir().listFiles()?.forEach { it.delete() }
        } catch (e: Exception) {
            Log.w(TAG, "Failed to clear voice cache", e)
        }
    }

    fun playFile(
        file: File,
        speed: Float = 1.0f,
        onComplete: () -> Unit,
        onError: (String) -> Unit
    ) {
        stop()
        try {
            val mp = MediaPlayer().apply {
                setDataSource(file.absolutePath)
                setOnCompletionListener {
                    stopMediaPlayer()
                    mainHandler.post(onComplete)
                }
                setOnErrorListener { _, _, _ ->
                    stopMediaPlayer()
                    mainHandler.post { onError("Could not play Gemini voice clip.") }
                    true
                }
                prepare()
                val safeSpeed = speed.coerceIn(0.6f, 2.0f)
                if (safeSpeed != 1.0f) {
                    runCatching {
                        playbackParams = playbackParams.setSpeed(safeSpeed)
                    }
                }
                start()
            }
            mediaPlayer = mp
        } catch (e: Exception) {
            Log.e(TAG, "Failed to play Gemini voice audio", e)
            stopMediaPlayer()
            mainHandler.post { onError(e.localizedMessage ?: "Could not play Gemini voice clip.") }
        }
    }

    fun speakWithLocalTts(
        text: String,
        style: VoiceStyle = VoiceStyle.NORMAL,
        speed: Float = 1.0f,
        onStart: () -> Unit = {},
        onComplete: () -> Unit,
        onError: (String) -> Unit
    ) {
        val cleaned = cleanTextForSpeech(text).take(2200)
        if (cleaned.isBlank()) {
            mainHandler.post { onError("Nothing to speak aloud.") }
            return
        }
        stop()

        val request = PendingLocalSpeech(cleaned, style, speed.coerceIn(0.6f, 2.0f), onStart, onComplete, onError)
        if (isTtsReady && textToSpeech != null) {
            executeLocalTts(request)
            return
        }

        pendingLocalSpeech = request
        if (isTtsInitializing) return

        isTtsInitializing = true
        try {
            textToSpeech = TextToSpeech(appContext) { status ->
                isTtsInitializing = false
                if (status == TextToSpeech.SUCCESS) {
                    isTtsReady = true
                    val queued = pendingLocalSpeech
                    pendingLocalSpeech = null
                    if (queued != null) {
                        executeLocalTts(queued)
                    }
                } else {
                    isTtsReady = false
                    val queued = pendingLocalSpeech
                    pendingLocalSpeech = null
                    mainHandler.post {
                        queued?.onError("Voice playback is unavailable on this device.")
                    }
                }
            }
        } catch (e: Exception) {
            Log.e(TAG, "Failed to initialize device TextToSpeech", e)
            isTtsInitializing = false
            isTtsReady = false
            pendingLocalSpeech = null
            mainHandler.post { onError("Voice playback is unavailable on this device.") }
        }
    }

    private fun executeLocalTts(request: PendingLocalSpeech) {
        val tts = textToSpeech ?: run {
            mainHandler.post { request.onError("Voice playback is unavailable on this device.") }
            return
        }

        val targetLocale = detectSpeechLocale(request.text)
        val langResult = tts.setLanguage(targetLocale)
        if (langResult == TextToSpeech.LANG_MISSING_DATA || langResult == TextToSpeech.LANG_NOT_SUPPORTED) {
            val fallbackLocale = Locale.forLanguageTag("en-IN")
            val indianResult = tts.setLanguage(fallbackLocale)
            if (indianResult == TextToSpeech.LANG_MISSING_DATA || indianResult == TextToSpeech.LANG_NOT_SUPPORTED) {
                tts.setLanguage(Locale.getDefault())
            }
        }

        val speedFactor = request.speed.coerceIn(0.6f, 2.0f)
        when (request.style) {
            VoiceStyle.VILLAGE -> {
                tts.setPitch(1.04f)
                tts.setSpeechRate((0.98f * speedFactor).coerceIn(0.5f, 2.0f))
            }
            VoiceStyle.VILLAGE_WOMAN -> {
                tts.setPitch(1.10f)
                tts.setSpeechRate((0.96f * speedFactor).coerceIn(0.5f, 2.0f))
            }
            VoiceStyle.VILLAGE_ELDER -> {
                tts.setPitch(0.88f)
                tts.setSpeechRate((0.88f * speedFactor).coerceIn(0.5f, 2.0f))
            }
            VoiceStyle.NORMAL -> {
                tts.setPitch(1.0f)
                tts.setSpeechRate(speedFactor.coerceIn(0.5f, 2.0f))
            }
        }

        val utteranceId = "lumina_tts_${UUID.randomUUID()}"
        tts.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
            override fun onStart(id: String?) {
                if (id == utteranceId) {
                    mainHandler.post(request.onStart)
                }
            }

            override fun onDone(id: String?) {
                if (id == utteranceId) {
                    mainHandler.post(request.onComplete)
                }
            }

            @Deprecated("Deprecated in Java")
            override fun onError(id: String?) {
                if (id == utteranceId) {
                    mainHandler.post { request.onError("Device voice could not read this reply aloud.") }
                }
            }

            override fun onError(id: String?, errorCode: Int) {
                if (id == utteranceId) {
                    mainHandler.post { request.onError("Device voice could not read this reply aloud.") }
                }
            }
        })

        val queued = tts.speak(request.text, TextToSpeech.QUEUE_FLUSH, null, utteranceId)
        if (queued == TextToSpeech.ERROR) {
            mainHandler.post { request.onError("Device voice could not start playback.") }
        }
    }

    private fun detectSpeechLocale(text: String): Locale {
        val hasDevanagari = text.any { ch -> ch in '\u0900'..'\u097F' }
        return if (hasDevanagari) {
            Locale.forLanguageTag("hi-IN")
        } else {
            Locale.forLanguageTag("en-IN")
        }
    }

    private fun cleanTextForSpeech(markdown: String): String =
        markdown
            .replace(Regex("```[\\s\\S]*?```"), " code snippet omitted. ")
            .replace(Regex("`([^`]*)`"), "$1")
            .replace(Regex("\\*\\*([^*]*)\\*\\*"), "$1")
            .replace(Regex("\\*([^*]*)\\*"), "$1")
            .replace(Regex("^#+\\s*", RegexOption.MULTILINE), "")
            .replace(Regex("^[-*•]\\s+", RegexOption.MULTILINE), "")
            .replace(Regex("\\[([^]]+)]\\([^)]+\\)"), "$1")
            .replace(Regex("\\s+"), " ")
            .trim()

    private fun stopMediaPlayer() {
        try {
            mediaPlayer?.stop()
        } catch (_: Exception) {
        }
        try {
            mediaPlayer?.release()
        } catch (_: Exception) {
        }
        mediaPlayer = null
    }

    fun stop() {
        stopMediaPlayer()
        pendingLocalSpeech = null
        try {
            textToSpeech?.stop()
        } catch (_: Exception) {
        }
    }

    fun release() {
        stop()
        try {
            textToSpeech?.shutdown()
        } catch (_: Exception) {
        }
        textToSpeech = null
        isTtsReady = false
        isTtsInitializing = false
    }
}
