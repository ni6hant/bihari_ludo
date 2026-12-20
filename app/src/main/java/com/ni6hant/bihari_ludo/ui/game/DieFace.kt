package com.ni6hant.bihari_ludo.ui.game

import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import kotlin.math.min

/**
 * A vector die face used by the board, profile picker, value tokens and summary.
 * Pips are drawn rather than relying on an emoji font.
 */
@Composable
fun DieFace(
    face: Int?,
    highlightFace: Int?,
    modifier: Modifier = Modifier,
    background: Color = Color.White,
    pipColor: Color = Color(0xFF241C1A),
) {
    val accent = Color(0xFFD32F2F)
    Canvas(modifier) {
        val side = min(size.width, size.height)
        val origin = Offset((size.width - side) / 2f, (size.height - side) / 2f)
        drawRoundRect(
            color = background,
            topLeft = origin,
            size = Size(side, side),
            cornerRadius = CornerRadius(side * 0.18f),
        )
        if (face == null) {
            return@Canvas
        }
        val pipRadius = side * 0.075f
        val low = side * 0.27f
        val mid = side * 0.5f
        val high = side * 0.73f
        val positions = when (face) {
            1 -> listOf(mid to mid)
            2 -> listOf(low to low, high to high)
            3 -> listOf(low to low, mid to mid, high to high)
            4 -> listOf(low to low, high to low, low to high, high to high)
            5 -> listOf(low to low, high to low, mid to mid, low to high, high to high)
            else -> listOf(
                low to low, low to mid, low to high,
                high to low, high to mid, high to high,
            )
        }
        val color = if (highlightFace == face) accent else pipColor
        positions.forEach { (x, y) ->
            drawCircle(color, pipRadius, origin + Offset(x, y))
        }
    }
}
