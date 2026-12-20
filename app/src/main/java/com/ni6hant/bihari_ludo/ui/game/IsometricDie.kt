package com.ni6hant.bihari_ludo.ui.game

import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

private val DieTop = Color(0xFFF7EFE2)
private val DieLeft = Color(0xFFB9AB98)
private val DieRight = Color(0xFFD9CCB8)
private val DieEdge = Color(0xFF2A211B)

/**
 * Isometric die for the turn console. While it is the player's turn to roll it
 * shivers violently; the "?" (or the last settled face) is drawn on its top.
 * Rotation follows the seat so the die still reads from that player's side.
 */
@Composable
fun IsometricDie(
    face: Int?,
    shivering: Boolean,
    modifier: Modifier = Modifier,
    rotationZ: Float = 0f,
    highlightFace: Int? = null,
) {
    val density = LocalDensity.current
    var jitterX = 0f
    var jitterY = 0f
    var tilt = 0f
    if (shivering) {
        val transition = rememberInfiniteTransition(label = "die-shiver")
        val jx by transition.animateFloat(
            initialValue = -1.3f,
            targetValue = 1.3f,
            animationSpec = infiniteRepeatable(tween(durationMillis = 45), repeatMode = RepeatMode.Reverse),
            label = "shiver-x",
        )
        val jy by transition.animateFloat(
            initialValue = 1.1f,
            targetValue = -1.1f,
            animationSpec = infiniteRepeatable(tween(durationMillis = 38), repeatMode = RepeatMode.Reverse),
            label = "shiver-y",
        )
        val jt by transition.animateFloat(
            initialValue = -3.5f,
            targetValue = 3.5f,
            animationSpec = infiniteRepeatable(tween(durationMillis = 55), repeatMode = RepeatMode.Reverse),
            label = "shiver-tilt",
        )
        jitterX = jx
        jitterY = jy
        tilt = jt
    }
    Box(
        modifier = modifier.graphicsLayer {
            translationX = with(density) { jitterX.dp.toPx() }
            translationY = with(density) { jitterY.dp.toPx() }
            this.rotationZ = rotationZ + tilt
        },
        contentAlignment = Alignment.Center,
    ) {
        Canvas(Modifier.fillMaxSize()) {
            val s = size.minDimension
            val top = Offset(0.50f * s, 0.05f * s)
            val right = Offset(0.95f * s, 0.30f * s)
            val middle = Offset(0.50f * s, 0.55f * s)
            val left = Offset(0.05f * s, 0.30f * s)
            val bottomRight = Offset(0.95f * s, 0.74f * s)
            val bottomLeft = Offset(0.05f * s, 0.74f * s)
            val bottom = Offset(0.50f * s, 0.99f * s)

            fun poly(points: List<Offset>): Path = Path().apply {
                moveTo(points[0].x, points[0].y)
                points.drop(1).forEach { lineTo(it.x, it.y) }
                close()
            }

            val topFace = poly(listOf(top, right, middle, left))
            val leftFace = poly(listOf(left, middle, bottom, bottomLeft))
            val rightFace = poly(listOf(right, middle, bottom, bottomRight))
            drawPath(leftFace, DieLeft)
            drawPath(rightFace, DieRight)
            drawPath(topFace, DieTop)
            listOf(topFace, leftFace, rightFace).forEach { facePath ->
                drawPath(facePath, DieEdge.copy(alpha = 0.65f), style = Stroke(width = s * 0.025f))
            }

            if (face != null) {
                val centre = Offset(0.50f * s, 0.30f * s)
                val u = Offset(0.44f * s, 0f)
                val v = Offset(0f, -0.24f * s)
                val pipColor = if (highlightFace == face) Color(0xFFD32F2F) else DieEdge
                val spots = when (face) {
                    1 -> listOf(0 to 0)
                    2 -> listOf(-1 to -1, 1 to 1)
                    3 -> listOf(-1 to -1, 0 to 0, 1 to 1)
                    4 -> listOf(-1 to -1, 1 to -1, -1 to 1, 1 to 1)
                    5 -> listOf(-1 to -1, 1 to -1, 0 to 0, -1 to 1, 1 to 1)
                    else -> listOf(-1 to -1, -1 to 0, -1 to 1, 1 to -1, 1 to 0, 1 to 1)
                }
                spots.forEach { (x, y) ->
                    drawCircle(
                        pipColor,
                        radius = s * 0.034f,
                        center = centre + u * (x * 0.5f) + v * (y * 0.5f),
                    )
                }
            }
        }
        if (face == null) {
            Text(
                "?",
                color = DieEdge,
                fontWeight = FontWeight.Black,
                fontSize = 15.sp,
            )
        }
    }
}
