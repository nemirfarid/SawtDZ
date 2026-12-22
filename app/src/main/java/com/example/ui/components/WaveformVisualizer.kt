package com.example.ui.components

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.sin

@Composable
fun InteractiveWaveform(
    bars: List<Float>,
    progress: Float,
    modifier: Modifier = Modifier,
    height: Dp = 44.dp,
    activeColor: Color = MaterialTheme.colorScheme.primary,
    inactiveColor: Color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.28f),
    onSeek: ((Float) -> Unit)? = null
) {
    val safeBars = if (bars.isEmpty()) List(32) { 0.25f } else bars
    val clampedProgress = progress.coerceIn(0f, 1f)

    Canvas(
        modifier = modifier
            .fillMaxWidth()
            .height(height)
            .semantics { contentDescription = "Forme d’onde audio interactive" }
            .then(
                if (onSeek != null) {
                    Modifier.pointerInput(Unit) {
                        detectTapGestures { offset ->
                            if (size.width > 0) {
                                onSeek((offset.x / size.width.toFloat()).coerceIn(0f, 1f))
                            }
                        }
                    }
                } else {
                    Modifier
                }
            )
    ) {
        val count = safeBars.size
        val slotWidth = size.width / count.toFloat()
        val barWidth = (slotWidth * 0.56f).coerceAtLeast(2.dp.toPx())
        val radius = CornerRadius(barWidth / 2f, barWidth / 2f)
        val centerY = size.height / 2f

        for (i in 0 until count) {
            val amplitude = safeBars[i].coerceIn(0.10f, 1f)
            val barHeight = (amplitude * size.height * 0.88f).coerceAtLeast(4.dp.toPx())
            val x = i * slotWidth + (slotWidth - barWidth) / 2f
            val y = centerY - barHeight / 2f
            val barFraction = i.toFloat() / count.toFloat()
            val color = if (barFraction <= clampedProgress && clampedProgress > 0f) {
                activeColor
            } else {
                inactiveColor
            }

            drawRoundRect(
                color = color,
                topLeft = Offset(x, y),
                size = Size(barWidth, barHeight),
                cornerRadius = radius
            )
        }
    }
}

@Composable
fun AnimatedGeneratingWaveform(
    modifier: Modifier = Modifier,
    height: Dp = 38.dp,
    barCount: Int = 28,
    primaryColor: Color = MaterialTheme.colorScheme.primary,
    secondaryColor: Color = MaterialTheme.colorScheme.secondary
) {
    val transition = rememberInfiniteTransition(label = "waveform_pulse")
    val phase by transition.animateFloat(
        initialValue = 0f,
        targetValue = (2f * PI).toFloat(),
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1200, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "waveform_phase"
    )

    Canvas(
        modifier = modifier
            .fillMaxWidth()
            .height(height)
            .semantics { contentDescription = "Génération vocale en cours" }
    ) {
        val slotWidth = size.width / barCount.toFloat()
        val barWidth = (slotWidth * 0.52f).coerceAtLeast(2.5.dp.toPx())
        val radius = CornerRadius(barWidth / 2f, barWidth / 2f)
        val centerY = size.height / 2f

        for (i in 0 until barCount) {
            val norm = i.toFloat() / barCount.toFloat()
            val wave = 0.25f + 0.70f * abs(sin(phase + norm * 3.8f)).toFloat()
            val envelope = 0.45f + 0.55f * sin(norm * PI).toFloat()
            val barHeight = (wave * envelope * size.height).coerceAtLeast(4.dp.toPx())
            val x = i * slotWidth + (slotWidth - barWidth) / 2f
            val y = centerY - barHeight / 2f
            val blended = Color(
                red = primaryColor.red * (1f - norm) + secondaryColor.red * norm,
                green = primaryColor.green * (1f - norm) + secondaryColor.green * norm,
                blue = primaryColor.blue * (1f - norm) + secondaryColor.blue * norm,
                alpha = 0.92f
            )
            drawRoundRect(
                color = blended,
                topLeft = Offset(x, y),
                size = Size(barWidth, barHeight),
                cornerRadius = radius
            )
        }
    }
}
