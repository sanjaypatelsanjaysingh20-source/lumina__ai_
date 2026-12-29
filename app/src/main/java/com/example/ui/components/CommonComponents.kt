package com.example.ui.components

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.ui.theme.LuminaViolet

/**
 * Unique bespoke Lumina AI geometric emblem — a faceted quantum crystal star
 * suspended inside an asymmetric luminous cyan/indigo orbital aperture ring.
 */
@Composable
fun LuminaSparkBadge(
    size: Dp = 32.dp,
    showGlow: Boolean = true,
    modifier: Modifier = Modifier
) {
    val primary = MaterialTheme.colorScheme.primary
    val secondary = MaterialTheme.colorScheme.secondary
    val bgTop = Color(0xFF0A1020)
    val bgBottom = Color(0xFF050811)

    Box(
        modifier = modifier
            .size(size)
            .clip(RoundedCornerShape(size * 0.32f))
            .background(
                Brush.linearGradient(
                    colors = listOf(bgTop, bgBottom)
                )
            )
            .border(
                width = (size * 0.03f).coerceIn(0.8.dp, 2.dp),
                brush = Brush.linearGradient(
                    colors = listOf(
                        primary.copy(alpha = 0.7f),
                        secondary.copy(alpha = 0.55f),
                        LuminaViolet.copy(alpha = 0.45f)
                    )
                ),
                shape = RoundedCornerShape(size * 0.32f)
            ),
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val w = this.size.width
            val h = this.size.height
            val cx = w / 2f
            val cy = h / 2f
            val r = minOf(w, h) * 0.37f

            if (showGlow) {
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            primary.copy(alpha = 0.32f),
                            secondary.copy(alpha = 0.14f),
                            Color.Transparent
                        ),
                        center = Offset(cx, cy),
                        radius = minOf(w, h) * 0.56f
                    ),
                    radius = minOf(w, h) * 0.56f,
                    center = Offset(cx, cy)
                )
            }

            // Asymmetric orbital glass aperture arcs
            rotate(degrees = -28f, pivot = Offset(cx, cy)) {
                drawArc(
                    brush = Brush.sweepGradient(
                        colors = listOf(
                            primary,
                            secondary,
                            LuminaViolet,
                            primary
                        ),
                        center = Offset(cx, cy)
                    ),
                    startAngle = 18f,
                    sweepAngle = 290f,
                    useCenter = false,
                    topLeft = Offset(cx - r, cy - r),
                    size = androidx.compose.ui.geometry.Size(r * 2f, r * 2f),
                    style = Stroke(width = (w * 0.068f).coerceAtLeast(1.4f), cap = StrokeCap.Round)
                )
            }
            rotate(degrees = 152f, pivot = Offset(cx, cy)) {
                drawArc(
                    color = primary.copy(alpha = 0.45f),
                    startAngle = 22f,
                    sweepAngle = 105f,
                    useCenter = false,
                    topLeft = Offset(cx - r * 0.78f, cy - r * 0.78f),
                    size = androidx.compose.ui.geometry.Size(r * 1.56f, r * 1.56f),
                    style = Stroke(width = (w * 0.032f).coerceAtLeast(0.9f), cap = StrokeCap.Round)
                )
            }

            // Faceted 4-point quantum crystal star
            val starOuter = r * 0.72f
            val starInner = r * 0.22f
            val starPath = Path().apply {
                moveTo(cx, cy - starOuter)
                quadraticTo(cx + starInner * 0.35f, cy - starInner * 0.35f, cx + starOuter, cy)
                quadraticTo(cx + starInner * 0.35f, cy + starInner * 0.35f, cx, cy + starOuter)
                quadraticTo(cx - starInner * 0.35f, cy + starInner * 0.35f, cx - starOuter, cy)
                quadraticTo(cx - starInner * 0.35f, cy - starInner * 0.35f, cx, cy - starOuter)
                close()
            }
            drawPath(
                path = starPath,
                brush = Brush.linearGradient(
                    colors = listOf(Color.White, Color(0xFFD6FAF2), primary),
                    start = Offset(cx - starOuter, cy - starOuter),
                    end = Offset(cx + starOuter, cy + starOuter)
                )
            )

            // Radiant violet core spark
            drawCircle(
                color = LuminaViolet,
                radius = (w * 0.06f).coerceAtLeast(1.6f),
                center = Offset(cx, cy)
            )
            drawCircle(
                color = Color.White,
                radius = (w * 0.028f).coerceAtLeast(0.9f),
                center = Offset(cx, cy)
            )
        }
    }
}

/**
 * Ambient aurora glass backdrop rendered behind main screens for depth & luxury atmosphere.
 */
@Composable
fun AmbientAuroraBackdrop(
    isDarkTheme: Boolean,
    modifier: Modifier = Modifier,
    content: @Composable BoxScope.() -> Unit
) {
    val primary = MaterialTheme.colorScheme.primary
    val secondary = MaterialTheme.colorScheme.secondary
    val bg = MaterialTheme.colorScheme.background

    val transition = rememberInfiniteTransition(label = "aurora_drift")
    val drift by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 12_000, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "aurora_shift"
    )

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(bg)
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val w = size.width
            val h = size.height
            val alphaBoost = if (isDarkTheme) 1f else 0.48f

            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        primary.copy(alpha = 0.14f * alphaBoost),
                        Color.Transparent
                    ),
                    center = Offset(w * (0.15f + 0.14f * drift), h * (0.10f + 0.05f * drift)),
                    radius = w * 0.72f
                ),
                radius = w * 0.72f,
                center = Offset(w * (0.15f + 0.14f * drift), h * (0.10f + 0.05f * drift))
            )
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        secondary.copy(alpha = 0.15f * alphaBoost),
                        Color.Transparent
                    ),
                    center = Offset(w * (0.88f - 0.12f * drift), h * (0.28f + 0.08f * drift)),
                    radius = w * 0.68f
                ),
                radius = w * 0.68f,
                center = Offset(w * (0.88f - 0.12f * drift), h * (0.28f + 0.08f * drift))
            )
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        LuminaViolet.copy(alpha = 0.09f * alphaBoost),
                        Color.Transparent
                    ),
                    center = Offset(w * (0.50f + 0.10f * drift), h * 0.85f),
                    radius = w * 0.62f
                ),
                radius = w * 0.62f,
                center = Offset(w * (0.50f + 0.10f * drift), h * 0.85f)
            )
        }
        content()
    }
}

@Composable
fun ThinkingPulseIndicator(
    label: String = stringResource(R.string.chat_thinking),
    modifier: Modifier = Modifier
) {
    val transition = rememberInfiniteTransition(label = "thinking_aurora")
    val spin by transition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(1400, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "spinner_arc"
    )
    val dot1 by transition.animateFloat(
        initialValue = 0.3f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(550, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "dot1"
    )
    val dot2 by transition.animateFloat(
        initialValue = 0.3f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(550, delayMillis = 150, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "dot2"
    )
    val dot3 by transition.animateFloat(
        initialValue = 0.3f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(550, delayMillis = 300, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "dot3"
    )

    val primary = MaterialTheme.colorScheme.primary
    val secondary = MaterialTheme.colorScheme.secondary

    Surface(
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.68f),
        modifier = modifier.border(
            width = 1.dp,
            brush = Brush.linearGradient(
                colors = listOf(primary.copy(alpha = 0.35f), secondary.copy(alpha = 0.25f))
            ),
            shape = RoundedCornerShape(18.dp)
        )
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Canvas(modifier = Modifier.size(16.dp)) {
                drawArc(
                    brush = Brush.sweepGradient(
                        colors = listOf(Color.Transparent, primary, secondary, LuminaViolet)
                    ),
                    startAngle = spin,
                    sweepAngle = 250f,
                    useCenter = false,
                    style = Stroke(width = 2.2.dp.toPx(), cap = StrokeCap.Round)
                )
            }
            Text(
                text = label,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurface
            )
            Row(horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                Box(
                    modifier = Modifier
                        .size(5.dp)
                        .alpha(dot1)
                        .clip(CircleShape)
                        .background(primary)
                )
                Box(
                    modifier = Modifier
                        .size(5.dp)
                        .alpha(dot2)
                        .clip(CircleShape)
                        .background(secondary)
                )
                Box(
                    modifier = Modifier
                        .size(5.dp)
                        .alpha(dot3)
                        .clip(CircleShape)
                        .background(LuminaViolet)
                )
            }
        }
    }
}

@Composable
fun ErrorBanner(
    message: String,
    onRetry: (() -> Unit)? = null,
    onDismiss: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier.border(
            width = 1.dp,
            color = MaterialTheme.colorScheme.error.copy(alpha = 0.4f),
            shape = RoundedCornerShape(18.dp)
        ),
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.85f),
        contentColor = MaterialTheme.colorScheme.onErrorContainer
    ) {
        Row(
            modifier = Modifier.padding(start = 14.dp, end = 6.dp, top = 8.dp, bottom = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(32.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.error.copy(alpha = 0.16f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Rounded.ErrorOutline,
                    contentDescription = "Error",
                    tint = MaterialTheme.colorScheme.error,
                    modifier = Modifier.size(18.dp)
                )
            }
            Spacer(modifier = Modifier.width(10.dp))
            Text(
                text = message,
                style = MaterialTheme.typography.bodySmall,
                modifier = Modifier.weight(1f)
            )
            if (onRetry != null) {
                TextButton(
                    onClick = onRetry,
                    colors = ButtonDefaults.textButtonColors(
                        contentColor = MaterialTheme.colorScheme.onErrorContainer
                    ),
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("error_retry_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Refresh,
                        contentDescription = null,
                        modifier = Modifier.size(15.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(stringResource(R.string.chat_retry))
                }
            }
            if (onDismiss != null) {
                IconButton(
                    onClick = onDismiss,
                    modifier = Modifier.testTag("error_dismiss_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = "Dismiss error",
                        tint = MaterialTheme.colorScheme.onErrorContainer,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
        }
    }
}
