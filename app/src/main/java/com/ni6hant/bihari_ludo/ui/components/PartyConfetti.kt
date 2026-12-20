package com.ni6hant.bihari_ludo.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import kotlin.math.cos
import kotlin.math.sin

/**
 * Purely decorative confetti burst with expanding rings. It has no pointer
 * input, so it can overlay a screen without ever blocking gameplay.
 */
@Composable
fun PartyConfetti(
    modifier: Modifier = Modifier,
    seed: Long = 0L,
    durationMillis: Int = 2_800,
    particleCount: Int = 26,
) {
    val progress = remember(seed) { Animatable(0f) }
    LaunchedEffect(seed) {
        progress.snapTo(0f)
        progress.animateTo(1f, tween(durationMillis = durationMillis))
    }
    Canvas(modifier) {
        val unit = size.minDimension / 3f
        val center = Offset(size.width / 2f, size.height / 2f)
        val t = progress.value
        repeat(3) { ringIndex ->
            val ringT = ((t + ringIndex * 0.28f) % 1f)
            drawCircle(
                color = Color(0xFFFFC107).copy(alpha = (1f - ringT) * 0.9f),
                radius = unit * (0.18f + ringT * 0.85f),
                center = center,
                style = Stroke(width = unit * 0.10f),
            )
        }
        val palette = listOf(
            Color(0xFFFFC107), Color(0xFF4CAF50), Color(0xFF2196F3),
            Color(0xFFE91E63), Color(0xFFFF5722), Color.White,
        )
        repeat(particleCount) { index ->
            val angle = index * 2.399f + seed * 0.7f
            val speed = 0.55f + (index % 5) * 0.12f
            val dx = cos(angle) * speed * t
            val dy = sin(angle) * speed * t + 1.1f * t * t
            drawCircle(
                color = palette[index % palette.size].copy(alpha = (1f - t).coerceAtLeast(0f)),
                radius = unit * 0.045f,
                center = Offset(center.x + unit * dx, center.y + unit * dy),
            )
        }
    }
}
