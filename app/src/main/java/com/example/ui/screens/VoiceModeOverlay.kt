package com.example.ui.screens

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.MicOff
import androidx.compose.material.icons.rounded.RecordVoiceOver
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material.icons.rounded.Translate
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.audio.VoiceLanguage
import com.example.audio.VoiceModeError
import com.example.audio.formatDuration
import com.example.model.GeminiVoice
import com.example.model.StreamingState
import com.example.model.VoiceStyle
import com.example.ui.components.ErrorBanner
import com.example.ui.components.FormattedMarkdownText
import com.example.ui.components.LuminaSparkBadge
import com.example.ui.theme.LuminaViolet
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

private enum class VoicePhase {
    LISTENING,
    PROCESSING,
    SPEAKING,
    ERROR,
    READY
}

@Composable
fun VoiceModeOverlay(
    isSpeechListening: Boolean,
    isAudioRecordingFallback: Boolean,
    elapsedSeconds: Int,
    waveform: List<Float>,
    rmsLevel: Float,
    isSilentWarning: Boolean,
    partialTranscript: String,
    lastTranscript: String,
    language: VoiceLanguage,
    autoListenEnabled: Boolean,
    voiceModeError: VoiceModeError?,
    streamingState: StreamingState,
    speakingMessageId: String?,
    isSynthesizingVoice: Boolean,
    isUsingLocalTts: Boolean,
    voiceError: String?,
    selectedVoice: GeminiVoice,
    selectedVoiceStyle: VoiceStyle,
    latestAssistantText: String,
    onSelectLanguage: (VoiceLanguage) -> Unit,
    onToggleAutoListen: () -> Unit,
    onOpenVoicePicker: () -> Unit,
    onStartListening: () -> Unit,
    onStopAndSend: () -> Unit,
    onStartAudioFallback: () -> Unit,
    onSendAudioFallback: () -> Unit,
    onOpenSettings: () -> Unit,
    onStopAll: () -> Unit,
    onDismissError: () -> Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier
) {
    val isListeningAny = isSpeechListening || isAudioRecordingFallback
    val isThinkingOrStreaming = streamingState is StreamingState.Thinking ||
        streamingState is StreamingState.Streaming
    val isProcessing = isThinkingOrStreaming || isSynthesizingVoice
    val isSpeaking = speakingMessageId != null && !isSynthesizingVoice
    val hasVoiceError = voiceModeError != null

    val phase = when {
        isListeningAny -> VoicePhase.LISTENING
        isProcessing -> VoicePhase.PROCESSING
        isSpeaking -> VoicePhase.SPEAKING
        hasVoiceError -> VoicePhase.ERROR
        else -> VoicePhase.READY
    }

    val activeVoiceLabel = when {
        isUsingLocalTts && isSpeaking -> stringResource(R.string.gemini_voice_live_tts_local)
        selectedVoiceStyle.isVillage -> "${selectedVoice.label} · ${selectedVoiceStyle.label}"
        else -> selectedVoice.label
    }
    val displayReplyText = when (streamingState) {
        is StreamingState.Streaming -> streamingState.partialText
        else -> latestAssistantText
    }
    val userSpokenText = when {
        isSpeechListening && partialTranscript.isNotBlank() -> partialTranscript
        lastTranscript.isNotBlank() -> lastTranscript
        else -> ""
    }

    val infiniteTransition = rememberInfiniteTransition(label = "voice_mode_anim")
    val spinAngle by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 2000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "processing_spin"
    )
    val ripplePhase by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1600, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "ripple_phase"
    )
    val speakPhase by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = (2 * PI).toFloat(),
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1400, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "speak_wave"
    )
    val idleBreath by infiniteTransition.animateFloat(
        initialValue = 0.94f,
        targetValue = 1.07f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1500, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "idle_breath"
    )

    val primaryColor = MaterialTheme.colorScheme.primary
    val secondaryColor = MaterialTheme.colorScheme.secondary
    val tertiaryColor = MaterialTheme.colorScheme.tertiary
    val errorColor = MaterialTheme.colorScheme.error

    Surface(
        color = MaterialTheme.colorScheme.background,
        modifier = modifier
            .fillMaxSize()
            .testTag("gemini_voice_live_overlay")
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 20.dp, vertical = 12.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            // Top Bar
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    LuminaSparkBadge(size = 28.dp)
                    Column {
                        Text(
                            text = stringResource(R.string.gemini_voice_live_title),
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                            color = MaterialTheme.colorScheme.onBackground,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "Hindi · English · Hinglish",
                            style = MaterialTheme.typography.labelSmall,
                            color = primaryColor,
                            maxLines = 1
                        )
                    }
                }

                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .clip(RoundedCornerShape(20.dp))
                        .clickable(onClick = onOpenVoicePicker)
                        .testTag("live_voice_picker_chip")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.RecordVoiceOver,
                            contentDescription = stringResource(R.string.gemini_voice_button),
                            tint = primaryColor,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = if (selectedVoiceStyle.isVillage) selectedVoiceStyle.label else selectedVoice.label,
                            style = MaterialTheme.typography.labelMedium,
                            color = primaryColor,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                IconButton(
                    onClick = onClose,
                    modifier = Modifier.testTag("close_voice_live_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = stringResource(R.string.gemini_voice_live_close),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            Spacer(modifier = Modifier.height(6.dp))

            // Language + Auto-listen controls
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
                verticalAlignment = Alignment.CenterVertically
            ) {
                VoiceLanguage.entries.forEach { lang ->
                    FilterChip(
                        selected = language == lang,
                        onClick = { onSelectLanguage(lang) },
                        label = { Text(lang.shortLabel) },
                        leadingIcon = if (language == lang) {
                            {
                                Icon(
                                    imageVector = Icons.Rounded.Translate,
                                    contentDescription = null,
                                    modifier = Modifier.size(14.dp)
                                )
                            }
                        } else {
                            null
                        },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                            selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer,
                            selectedLeadingIconColor = primaryColor
                        ),
                        modifier = Modifier.testTag("voice_lang_${lang.name.lowercase()}")
                    )
                }
                FilterChip(
                    selected = autoListenEnabled,
                    onClick = onToggleAutoListen,
                    label = { Text(stringResource(R.string.gemini_voice_live_auto_listen)) },
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Rounded.AutoAwesome,
                            contentDescription = null,
                            modifier = Modifier.size(14.dp)
                        )
                    },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = MaterialTheme.colorScheme.secondaryContainer,
                        selectedLabelColor = MaterialTheme.colorScheme.onSecondaryContainer,
                        selectedLeadingIconColor = secondaryColor
                    ),
                    modifier = Modifier.testTag("voice_auto_listen_chip")
                )
            }

            if (streamingState is StreamingState.Error) {
                Spacer(modifier = Modifier.height(8.dp))
                ErrorBanner(
                    message = streamingState.message,
                    onDismiss = onDismissError,
                    onRetry = onStartListening,
                    modifier = Modifier.fillMaxWidth()
                )
            } else if (!voiceError.isNullOrBlank()) {
                Spacer(modifier = Modifier.height(8.dp))
                ErrorBanner(
                    message = voiceError,
                    onDismiss = onDismissError,
                    modifier = Modifier.fillMaxWidth()
                )
            }

            Spacer(modifier = Modifier.weight(0.5f))

            // Animated Central Orb
            val orbScale = when (phase) {
                VoicePhase.LISTENING -> 0.96f + rmsLevel.coerceIn(0f, 1f) * 0.16f
                VoicePhase.SPEAKING -> 1f + sin(speakPhase) * 0.055f
                VoicePhase.PROCESSING -> idleBreath
                VoicePhase.ERROR -> 1f
                VoicePhase.READY -> idleBreath
            }

            Box(
                modifier = Modifier
                    .size(214.dp)
                    .clickable(enabled = true) {
                        when (phase) {
                            VoicePhase.LISTENING -> {
                                if (isAudioRecordingFallback) onSendAudioFallback() else onStopAndSend()
                            }
                            VoicePhase.PROCESSING -> onStopAll()
                            VoicePhase.SPEAKING -> {
                                onStopAll()
                                onStartListening()
                            }
                            VoicePhase.ERROR -> {
                                if (voiceModeError is VoiceModeError.PermissionDenied && voiceModeError.permanentlyDenied) {
                                    onOpenSettings()
                                } else {
                                    onStartListening()
                                }
                            }
                            VoicePhase.READY -> onStartListening()
                        }
                    }
                    .testTag("gemini_voice_orb_button"),
                contentAlignment = Alignment.Center
            ) {
                // Phase-specific Canvas halo (ripple rings / spinning arc / harmonic aura)
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val cx = size.width / 2f
                    val cy = size.height / 2f
                    val maxR = size.minDimension / 2f
                    val baseR = maxR * 0.56f

                    when (phase) {
                        VoicePhase.LISTENING -> {
                            // Two expanding concentric live-mic ripples
                            for (i in 0..1) {
                                val t = (ripplePhase + i * 0.5f) % 1f
                                val boost = rmsLevel.coerceIn(0f, 1f) * maxR * 0.16f
                                val radius = baseR + t * (maxR - baseR) + boost * (1f - t)
                                val alpha = (1f - t) * (0.35f + rmsLevel * 0.35f)
                                drawCircle(
                                    color = primaryColor.copy(alpha = alpha.coerceIn(0f, 0.7f)),
                                    radius = radius.coerceAtMost(maxR),
                                    center = Offset(cx, cy),
                                    style = Stroke(width = 3.dp.toPx())
                                )
                            }
                        }
                        VoicePhase.PROCESSING -> {
                            val arcRadius = maxR * 0.74f
                            val topLeft = Offset(cx - arcRadius, cy - arcRadius)
                            val arcSize = Size(arcRadius * 2f, arcRadius * 2f)
                            drawArc(
                                brush = Brush.sweepGradient(
                                    colors = listOf(
                                        Color.Transparent,
                                        primaryColor,
                                        secondaryColor,
                                        Color.Transparent
                                    ),
                                    center = Offset(cx, cy)
                                ),
                                startAngle = spinAngle,
                                sweepAngle = 210f,
                                useCenter = false,
                                topLeft = topLeft,
                                size = arcSize,
                                style = Stroke(width = 5.dp.toPx(), cap = StrokeCap.Round)
                            )
                            drawArc(
                                color = tertiaryColor.copy(alpha = 0.65f),
                                startAngle = -spinAngle * 0.8f,
                                sweepAngle = 70f,
                                useCenter = false,
                                topLeft = Offset(cx - arcRadius * 1.12f, cy - arcRadius * 1.12f),
                                size = Size(arcRadius * 2.24f, arcRadius * 2.24f),
                                style = Stroke(width = 2.5.dp.toPx(), cap = StrokeCap.Round)
                            )
                        }
                        VoicePhase.SPEAKING -> {
                            val pulseA = 0.5f + 0.5f * sin(speakPhase)
                            val pulseB = 0.5f + 0.5f * sin(speakPhase + PI.toFloat())
                            drawCircle(
                                color = primaryColor.copy(alpha = 0.16f + pulseA * 0.18f),
                                radius = baseR + (maxR - baseR) * (0.42f + pulseA * 0.45f),
                                center = Offset(cx, cy)
                            )
                            drawCircle(
                                color = secondaryColor.copy(alpha = 0.14f + pulseB * 0.16f),
                                radius = baseR + (maxR - baseR) * (0.28f + pulseB * 0.42f),
                                center = Offset(cx, cy)
                            )
                        }
                        VoicePhase.ERROR -> {
                            drawCircle(
                                color = errorColor.copy(alpha = 0.18f),
                                radius = maxR * 0.78f,
                                center = Offset(cx, cy)
                            )
                        }
                        VoicePhase.READY -> {
                            drawCircle(
                                color = primaryColor.copy(alpha = 0.12f),
                                radius = maxR * 0.76f * idleBreath,
                                center = Offset(cx, cy)
                            )
                        }
                    }
                }

                // Ambient particle orbit halo around the 3D voice orb
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val cx = size.width / 2f
                    val cy = size.height / 2f
                    val orbitR = size.minDimension * 0.44f
                    val dotCount = 6
                    for (i in 0 until dotCount) {
                        val angleRad = ((spinAngle + i * (360f / dotCount)) * PI / 180.0)
                        val px = cx + cos(angleRad).toFloat() * orbitR
                        val py = cy + sin(angleRad).toFloat() * orbitR
                        val dotAlpha = when (phase) {
                            VoicePhase.LISTENING -> 0.55f + rmsLevel.coerceIn(0f, 1f) * 0.4f
                            VoicePhase.PROCESSING -> 0.85f
                            VoicePhase.SPEAKING -> 0.7f
                            else -> 0.3f
                        }
                        drawCircle(
                            color = (if (i % 2 == 0) primaryColor else LuminaViolet).copy(alpha = dotAlpha),
                            radius = (if (phase == VoicePhase.LISTENING) 3.2.dp else 2.2.dp).toPx(),
                            center = Offset(px, py)
                        )
                    }
                }

                // Glowing 3D iridescent glass orb
                Box(
                    modifier = Modifier
                        .size(124.dp)
                        .scale(orbScale)
                        .clip(CircleShape)
                        .background(
                            Brush.radialGradient(
                                colors = when (phase) {
                                    VoicePhase.LISTENING -> listOf(Color.White.copy(alpha = 0.85f), primaryColor, secondaryColor, LuminaViolet)
                                    VoicePhase.PROCESSING -> listOf(Color.White.copy(alpha = 0.78f), secondaryColor, LuminaViolet, primaryColor)
                                    VoicePhase.SPEAKING -> listOf(Color.White.copy(alpha = 0.85f), primaryColor, tertiaryColor, secondaryColor)
                                    VoicePhase.ERROR -> listOf(errorColor.copy(alpha = 0.9f), errorColor, errorColor.copy(alpha = 0.65f))
                                    VoicePhase.READY -> listOf(Color.White.copy(alpha = 0.78f), primaryColor, secondaryColor, LuminaViolet)
                                },
                                center = Offset(95f, 80f),
                                radius = 260f
                            )
                        )
                        .border(
                            width = 2.dp,
                            brush = Brush.linearGradient(
                                colors = listOf(
                                    Color.White.copy(alpha = 0.65f),
                                    primaryColor.copy(alpha = 0.25f),
                                    LuminaViolet.copy(alpha = 0.55f)
                                )
                            ),
                            shape = CircleShape
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    // Top-left glossy glass highlight sheen
                    Canvas(modifier = Modifier.fillMaxSize()) {
                        drawOval(
                            brush = Brush.verticalGradient(
                                colors = listOf(Color.White.copy(alpha = 0.36f), Color.Transparent)
                            ),
                            topLeft = Offset(size.width * 0.2f, size.height * 0.08f),
                            size = Size(size.width * 0.6f, size.height * 0.34f)
                        )
                    }
                    AnimatedContent(
                        targetState = phase,
                        transitionSpec = { fadeIn() togetherWith fadeOut() },
                        label = "orb_icon_transition"
                    ) { currentPhase ->
                        when (currentPhase) {
                            VoicePhase.LISTENING -> Icon(
                                imageVector = Icons.Rounded.Mic,
                                contentDescription = stringResource(R.string.gemini_voice_live_listening),
                                tint = MaterialTheme.colorScheme.onPrimary,
                                modifier = Modifier.size(46.dp)
                            )
                            VoicePhase.PROCESSING -> CircularProgressIndicator(
                                modifier = Modifier.size(40.dp),
                                strokeWidth = 3.5.dp,
                                color = MaterialTheme.colorScheme.onPrimary
                            )
                            VoicePhase.SPEAKING -> Icon(
                                imageVector = Icons.AutoMirrored.Rounded.VolumeUp,
                                contentDescription = activeVoiceLabel,
                                tint = MaterialTheme.colorScheme.onPrimary,
                                modifier = Modifier.size(46.dp)
                            )
                            VoicePhase.ERROR -> Icon(
                                imageVector = Icons.Rounded.MicOff,
                                contentDescription = stringResource(R.string.gemini_voice_live_permission_title),
                                tint = MaterialTheme.colorScheme.onError,
                                modifier = Modifier.size(44.dp)
                            )
                            VoicePhase.READY -> Icon(
                                imageVector = Icons.Rounded.GraphicEq,
                                contentDescription = stringResource(R.string.gemini_voice_live_ready),
                                tint = MaterialTheme.colorScheme.onPrimary,
                                modifier = Modifier.size(48.dp)
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            // Status Headline
            val statusText = when {
                isAudioRecordingFallback -> "${stringResource(R.string.gemini_voice_live_audio_recording)} · ${formatDuration(elapsedSeconds)}"
                isSpeechListening -> stringResource(R.string.gemini_voice_live_listening)
                isSynthesizingVoice -> stringResource(R.string.gemini_voice_preparing, activeVoiceLabel)
                isThinkingOrStreaming -> stringResource(R.string.gemini_voice_live_thinking)
                isSpeaking -> if (isUsingLocalTts) activeVoiceLabel else stringResource(R.string.gemini_voice_speaking_with, activeVoiceLabel)
                voiceModeError is VoiceModeError.PermissionDenied -> stringResource(R.string.gemini_voice_live_permission_title)
                voiceModeError is VoiceModeError.RecognitionFailed -> stringResource(R.string.gemini_voice_live_ready)
                else -> stringResource(R.string.gemini_voice_live_ready)
            }
            Text(
                text = statusText,
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                color = MaterialTheme.colorScheme.onBackground,
                textAlign = TextAlign.Center
            )

            // Live Waveform (Listening OR Speaking)
            if (isListeningAny) {
                Spacer(modifier = Modifier.height(12.dp))
                Row(
                    modifier = Modifier.height(34.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp, Alignment.CenterHorizontally)
                ) {
                    waveform.takeLast(20).forEach { amp ->
                        Box(
                            modifier = Modifier
                                .width(4.dp)
                                .height((6f + amp * 26f).dp)
                                .clip(RoundedCornerShape(3.dp))
                                .background(primaryColor)
                        )
                    }
                }
                if (isAudioRecordingFallback && isSilentWarning) {
                    Spacer(modifier = Modifier.height(8.dp))
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.tertiaryContainer
                    ) {
                        Text(
                            text = stringResource(R.string.voice_no_audio_warning),
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onTertiaryContainer,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                        )
                    }
                }
            } else if (isSpeaking) {
                Spacer(modifier = Modifier.height(12.dp))
                Row(
                    modifier = Modifier.height(30.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp, Alignment.CenterHorizontally)
                ) {
                    for (i in 0 until 14) {
                        val wave = 0.25f + 0.75f * ((sin(speakPhase + i * 0.55f) + 1f) / 2f)
                        Box(
                            modifier = Modifier
                                .width(4.dp)
                                .height((6f + wave * 22f).dp)
                                .clip(RoundedCornerShape(3.dp))
                                .background(if (i % 2 == 0) primaryColor else secondaryColor)
                        )
                    }
                }
            } else if (phase == VoicePhase.READY) {
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = stringResource(R.string.gemini_voice_live_ready_hint),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center
                )
            }

            // Inline Permission / Recognition Error Card
            if (voiceModeError != null && !isListeningAny) {
                Spacer(modifier = Modifier.height(14.dp))
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.55f),
                    modifier = Modifier
                        .fillMaxWidth()
                        .widthIn(max = 520.dp)
                        .border(1.dp, errorColor.copy(alpha = 0.35f), RoundedCornerShape(20.dp))
                        .testTag("voice_mode_error_card")
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        val errBody = when (voiceModeError) {
                            is VoiceModeError.PermissionDenied -> stringResource(
                                if (voiceModeError.permanentlyDenied) {
                                    R.string.gemini_voice_live_permission_denied_forever
                                } else {
                                    R.string.gemini_voice_live_permission_body
                                }
                            )
                            is VoiceModeError.RecognitionFailed -> voiceModeError.message
                        }
                        Text(
                            text = errBody,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                            textAlign = TextAlign.Center
                        )
                        if (voiceModeError is VoiceModeError.RecognitionFailed && voiceModeError.canFallbackToAudio) {
                            OutlinedButton(
                                onClick = onStartAudioFallback,
                                modifier = Modifier
                                    .heightIn(min = 48.dp)
                                    .testTag("voice_mode_audio_fallback_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.GraphicEq,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(stringResource(R.string.gemini_voice_live_record_fallback))
                            }
                        }
                    }
                }
            }

            // Live Transcript ("You said") Card
            if (userSpokenText.isNotBlank() && voiceModeError == null) {
                Spacer(modifier = Modifier.height(14.dp))
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.72f),
                    modifier = Modifier
                        .fillMaxWidth()
                        .widthIn(max = 560.dp)
                        .testTag("voice_mode_transcript_card")
                ) {
                    Column(modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)) {
                        Text(
                            text = stringResource(R.string.gemini_voice_live_you_said),
                            style = MaterialTheme.typography.labelSmall,
                            color = primaryColor
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = userSpokenText,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 3,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }

            // Assistant Live Streaming / Spoken Reply Card
            if (!isListeningAny && displayReplyText.isNotBlank() && voiceModeError == null) {
                Spacer(modifier = Modifier.height(10.dp))
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = MaterialTheme.colorScheme.surfaceContainer,
                    modifier = Modifier
                        .fillMaxWidth()
                        .widthIn(max = 560.dp)
                        .heightIn(max = 180.dp)
                        .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(20.dp))
                        .testTag("voice_mode_reply_card")
                ) {
                    Column(
                        modifier = Modifier
                            .verticalScroll(rememberScrollState())
                            .padding(16.dp)
                    ) {
                        FormattedMarkdownText(
                            content = displayReplyText,
                            textColor = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.weight(0.6f))

            // Bottom Action Row — Always easy to stop or continue
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 460.dp)
                    .padding(bottom = 12.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                when {
                    isListeningAny -> {
                        OutlinedButton(
                            onClick = onStopAll,
                            colors = ButtonDefaults.outlinedButtonColors(
                                contentColor = errorColor
                            ),
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 52.dp)
                                .testTag("live_voice_stop_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Stop,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(stringResource(R.string.chat_stop))
                        }
                        if (isAudioRecordingFallback || partialTranscript.isNotBlank()) {
                            Button(
                                onClick = {
                                    if (isAudioRecordingFallback) onSendAudioFallback() else onStopAndSend()
                                },
                                modifier = Modifier
                                    .weight(1.35f)
                                    .heightIn(min = 52.dp)
                                    .testTag("live_voice_send_button")
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Rounded.Send,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(stringResource(R.string.gemini_voice_live_send))
                            }
                        }
                    }
                    isProcessing -> {
                        OutlinedButton(
                            onClick = onStopAll,
                            colors = ButtonDefaults.outlinedButtonColors(
                                contentColor = errorColor
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 52.dp)
                                .testTag("live_voice_stop_processing_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Stop,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(stringResource(R.string.chat_stop))
                        }
                    }
                    isSpeaking -> {
                        OutlinedButton(
                            onClick = onStopAll,
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 52.dp)
                                .testTag("live_voice_stop_speaking_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Stop,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(stringResource(R.string.chat_stop))
                        }
                        Button(
                            onClick = {
                                onStopAll()
                                onStartListening()
                            },
                            modifier = Modifier
                                .weight(1.35f)
                                .heightIn(min = 52.dp)
                                .testTag("live_voice_interrupt_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Mic,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(stringResource(R.string.gemini_voice_live_interrupt))
                        }
                    }
                    voiceModeError is VoiceModeError.PermissionDenied -> {
                        Button(
                            onClick = {
                                if (voiceModeError.permanentlyDenied) onOpenSettings() else onStartListening()
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 52.dp)
                                .testTag("live_voice_permission_button")
                        ) {
                            Icon(
                                imageVector = if (voiceModeError.permanentlyDenied) {
                                    Icons.Rounded.Settings
                                } else {
                                    Icons.Rounded.Mic
                                },
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                stringResource(
                                    if (voiceModeError.permanentlyDenied) {
                                        R.string.gemini_voice_live_open_settings
                                    } else {
                                        R.string.gemini_voice_live_allow_mic
                                    }
                                )
                            )
                        }
                    }
                    else -> {
                        Button(
                            onClick = onStartListening,
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 52.dp)
                                .testTag("live_voice_start_button")
                        ) {
                            Icon(
                                imageVector = if (voiceModeError != null) Icons.Rounded.Refresh else Icons.Rounded.Mic,
                                contentDescription = null,
                                modifier = Modifier.size(20.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                stringResource(
                                    if (voiceModeError != null) {
                                        R.string.chat_retry
                                    } else {
                                        R.string.gemini_voice_live_ask_again
                                    }
                                )
                            )
                        }
                    }
                }
            }
        }
    }
}
