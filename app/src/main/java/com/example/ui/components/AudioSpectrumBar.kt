package com.example.ui.components

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import kotlin.math.abs
import kotlin.math.sin

@Composable
fun AudioSpectrumBar(
    isPlaying: Boolean,
    progressFraction: Float,
    accentColor: Color,
    secondaryColor: Color,
    seedKey: String,
    modifier: Modifier = Modifier
) {
    val amplitudeScale by animateFloatAsState(
        targetValue = if (isPlaying) 1.0f else 0.16f,
        animationSpec = tween(durationMillis = 360),
        label = "spectrum_amp"
    )

    val infiniteTransition = rememberInfiniteTransition(label = "spectrum_phase")
    val phase by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = (Math.PI * 2.0).toFloat(),
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1900, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "spectrum_wave"
    )

    val seedOffset = (seedKey.hashCode() and 0xFF) * 0.05f

    Canvas(
        modifier = modifier
            .fillMaxWidth()
            .height(34.dp)
    ) {
        val barCount = 36
        val totalWidth = size.width
        val slotWidth = totalWidth / barCount
        val barWidth = (slotWidth * 0.48f).coerceAtLeast(3f)
        val maxHeight = size.height
        val centerY = maxHeight / 2f

        for (i in 0 until barCount) {
            val normIdx = i.toFloat() / (barCount - 1).coerceAtLeast(1)
            val bellMask = sin(normIdx * Math.PI).toFloat().coerceIn(0.25f, 1f)
            val wave1 = abs(sin(phase + i * 0.48f + seedOffset))
            val wave2 = abs(sin(phase * 1.7f - i * 0.31f + seedOffset * 2f))
            val rawHeight = (0.18f + 0.82f * (wave1 * 0.62f + wave2 * 0.38f)) * bellMask
            val animatedHeight = (maxHeight * rawHeight * amplitudeScale).coerceAtLeast(4f)

            val x = i * slotWidth + (slotWidth - barWidth) / 2f
            val y = centerY - animatedHeight / 2f
            val isElapsed = normIdx <= progressFraction

            val barBrush = if (isElapsed) {
                Brush.verticalGradient(
                    colors = listOf(accentColor, secondaryColor)
                )
            } else {
                Brush.verticalGradient(
                    colors = listOf(
                        Color.White.copy(alpha = 0.22f),
                        Color.White.copy(alpha = 0.12f)
                    )
                )
            }

            drawRoundRect(
                brush = barBrush,
                topLeft = Offset(x, y),
                size = Size(barWidth, animatedHeight),
                cornerRadius = CornerRadius(barWidth / 2f, barWidth / 2f)
            )
        }
    }
}
