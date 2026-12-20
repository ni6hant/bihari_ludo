package com.ni6hant.bihari_ludo.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import com.ni6hant.bihari_ludo.ui.defaultColors
import com.ni6hant.bihari_ludo.ui.theme.LudoBlue
import com.ni6hant.bihari_ludo.ui.theme.LudoGreen
import com.ni6hant.bihari_ludo.ui.theme.LudoRed
import com.ni6hant.bihari_ludo.ui.theme.LudoYellow
import com.ni6hant.bihari_ludo.ui.theme.ludoColor
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

enum class RuleIcon {
    BASE_ENTRY,
    STACK_DOUBLE,
    STACK_TRIPLE,
    STACK_QUAD,
    PASS,
    THREE_SIXES,
    HOME_EE,
    CUT_TEE,
    FREEZE,
    USE_ALL,
    SOUND,
    HAPTICS,
    PLAY,
}

/**
 * Small vector pictograms that visually explain a rule next to its label. They are
 * decorative: the adjacent text remains the accessible description.
 */
@Composable
fun RulePictogram(
    icon: RuleIcon,
    modifier: Modifier = Modifier,
    tint: Color = MaterialTheme.colorScheme.primary,
) {
    val outline = MaterialTheme.colorScheme.outline
    Canvas(modifier) {
        val s = size.minDimension
        val o = { x: Float, y: Float -> Offset(x * s, y * s) }
        when (icon) {
            RuleIcon.BASE_ENTRY -> {
                miniDie(o(0.06f, 0.30f), s * 0.38f, sixPips(), outline)
                gotti(o(0.80f, 0.52f), LudoRed, s * 0.14f, outline)
                arrow(o(0.48f, 0.52f), o(0.64f, 0.52f), tint, s * 0.045f)
            }
            RuleIcon.STACK_DOUBLE -> {
                stackCell(o, s, outline)
                gotti(o(0.35f, 0.50f), LudoYellow, s * 0.13f, outline)
                gotti(o(0.65f, 0.50f), LudoYellow, s * 0.13f, outline)
            }
            RuleIcon.STACK_TRIPLE -> {
                stackCell(o, s, outline)
                gotti(o(0.50f, 0.32f), LudoGreen, s * 0.12f, outline)
                gotti(o(0.32f, 0.68f), LudoGreen, s * 0.12f, outline)
                gotti(o(0.68f, 0.68f), LudoGreen, s * 0.12f, outline)
            }
            RuleIcon.STACK_QUAD -> {
                stackCell(o, s, outline)
                gotti(o(0.34f, 0.34f), LudoBlue, s * 0.11f, outline)
                gotti(o(0.66f, 0.34f), LudoBlue, s * 0.11f, outline)
                gotti(o(0.34f, 0.68f), LudoBlue, s * 0.11f, outline)
                gotti(o(0.66f, 0.68f), LudoBlue, s * 0.11f, outline)
            }
            RuleIcon.PASS -> {
                gotti(o(0.22f, 0.65f), LudoRed, s * 0.11f, outline)
                gotti(o(0.22f, 0.84f), LudoRed, s * 0.11f, outline)
                gotti(o(0.56f, 0.60f), LudoBlue, s * 0.14f, outline)
                gotti(o(0.56f, 0.82f), LudoBlue, s * 0.14f, outline)
                val path = Path().apply {
                    moveTo(0.15f * s, 0.46f * s)
                    cubicTo(0.35f * s, 0.06f * s, 0.70f * s, 0.08f * s, 0.86f * s, 0.40f * s)
                }
                drawPath(path, tint, style = Stroke(width = s * 0.045f, cap = StrokeCap.Round))
                arrowHead(o(0.86f, 0.40f), o(0.78f, 0.30f), tint, s * 0.05f)
            }
            RuleIcon.THREE_SIXES -> {
                miniDie(o(0.27f, 0.22f), s * 0.46f, sixPips(), outline)
                val path = Path().apply {
                    moveTo(0.78f * s, 0.22f * s)
                    cubicTo(1.04f * s, 0.55f * s, 0.70f * s, 0.92f * s, 0.30f * s, 0.84f * s)
                }
                drawPath(path, LudoRed, style = Stroke(width = s * 0.045f, cap = StrokeCap.Round))
                arrowHead(o(0.30f, 0.84f), o(0.40f, 0.74f), LudoRed, s * 0.05f)
            }
            RuleIcon.HOME_EE -> {
                val home = Path().apply {
                    moveTo(0.58f * s, 0.16f * s)
                    lineTo(0.94f * s, 0.50f * s)
                    lineTo(0.58f * s, 0.84f * s)
                    close()
                }
                drawPath(home, LudoGreen.copy(alpha = 0.45f))
                drawPath(home, LudoGreen, style = Stroke(width = s * 0.035f))
                gotti(o(0.30f, 0.50f), LudoRed, s * 0.13f, outline)
                arrow(o(0.44f, 0.50f), o(0.57f, 0.50f), tint, s * 0.04f)
            }
            RuleIcon.CUT_TEE -> {
                gotti(o(0.27f, 0.36f), LudoBlue, s * 0.12f, outline)
                gotti(o(0.27f, 0.64f), LudoBlue, s * 0.12f, outline)
                gotti(o(0.74f, 0.50f), LudoRed, s * 0.16f, outline)
                drawLine(LudoRed, o(0.43f, 0.34f), o(0.57f, 0.66f), strokeWidth = s * 0.05f, cap = StrokeCap.Round)
                drawLine(LudoRed, o(0.57f, 0.34f), o(0.43f, 0.66f), strokeWidth = s * 0.05f, cap = StrokeCap.Round)
            }
            RuleIcon.USE_ALL -> {
                // Three earned values with a check: every roll must be used.
                repeat(3) { index ->
                    val x = (0.10f + index * 0.22f) * s
                    drawRoundRect(
                        color = Color(0xFFF3E9D6),
                        topLeft = Offset(x, s * 0.16f),
                        size = Size(s * 0.17f, s * 0.17f),
                        cornerRadius = CornerRadius(s * 0.03f),
                    )
                    drawRoundRect(
                        color = outline,
                        topLeft = Offset(x, s * 0.16f),
                        size = Size(s * 0.17f, s * 0.17f),
                        cornerRadius = CornerRadius(s * 0.03f),
                        style = Stroke(width = s * 0.015f),
                    )
                }
                val check = Path().apply {
                    moveTo(0.14f * s, 0.62f * s)
                    lineTo(0.40f * s, 0.86f * s)
                    lineTo(0.88f * s, 0.30f * s)
                }
                drawPath(check, LudoGreen, style = Stroke(width = s * 0.06f, cap = StrokeCap.Round))
            }
            RuleIcon.FREEZE -> {
                val center = o(0.50f, 0.50f)
                for (index in 0 until 6) {
                    val angle = index * PI / 3
                    val end = Offset(
                        center.x + cos(angle).toFloat() * s * 0.36f,
                        center.y + sin(angle).toFloat() * s * 0.36f,
                    )
                    drawLine(
                        Color(0xFF64B5F6),
                        center,
                        end,
                        strokeWidth = s * 0.055f,
                        cap = StrokeCap.Round,
                    )
                }
            }
            RuleIcon.SOUND -> {
                val speaker = Path().apply {
                    moveTo(0.10f * s, 0.36f * s)
                    lineTo(0.27f * s, 0.36f * s)
                    lineTo(0.46f * s, 0.18f * s)
                    lineTo(0.46f * s, 0.82f * s)
                    lineTo(0.27f * s, 0.64f * s)
                    lineTo(0.10f * s, 0.64f * s)
                    close()
                }
                drawPath(speaker, tint)
                drawArc(
                    color = tint,
                    startAngle = -55f,
                    sweepAngle = 110f,
                    useCenter = false,
                    topLeft = o(0.40f, 0.30f),
                    size = Size(0.25f * s, 0.40f * s),
                    style = Stroke(width = s * 0.045f, cap = StrokeCap.Round),
                )
                drawArc(
                    color = tint,
                    startAngle = -55f,
                    sweepAngle = 110f,
                    useCenter = false,
                    topLeft = o(0.42f, 0.18f),
                    size = Size(0.40f * s, 0.64f * s),
                    style = Stroke(width = s * 0.045f, cap = StrokeCap.Round),
                )
            }
            RuleIcon.HAPTICS -> {
                drawRoundRect(
                    color = outline,
                    topLeft = o(0.37f, 0.16f),
                    size = Size(0.26f * s, 0.68f * s),
                    cornerRadius = CornerRadius(s * 0.06f),
                    style = Stroke(width = s * 0.045f),
                )
                drawCircle(tint, s * 0.035f, o(0.50f, 0.74f))
                drawArc(
                    color = tint,
                    startAngle = -55f,
                    sweepAngle = 110f,
                    useCenter = false,
                    topLeft = o(0.08f, 0.32f),
                    size = Size(0.18f * s, 0.36f * s),
                    style = Stroke(width = s * 0.045f, cap = StrokeCap.Round),
                )
                drawArc(
                    color = tint,
                    startAngle = 125f,
                    sweepAngle = 110f,
                    useCenter = false,
                    topLeft = o(0.74f, 0.32f),
                    size = Size(0.18f * s, 0.36f * s),
                    style = Stroke(width = s * 0.045f, cap = StrokeCap.Round),
                )
            }
            RuleIcon.PLAY -> {
                val path = Path().apply {
                    moveTo(0.30f * s, 0.18f * s)
                    lineTo(0.84f * s, 0.50f * s)
                    lineTo(0.30f * s, 0.82f * s)
                    close()
                }
                drawPath(path, tint)
            }
        }
    }
}

@Composable
fun PlayerCountGlyph(count: Int, modifier: Modifier = Modifier) {
    val dark = isSystemInDarkTheme()
    Canvas(modifier) {
        val colors = defaultColors(count).map { it.ludoColor(dark) }
        val radius = size.minDimension * 0.18f
        val spacing = size.minDimension * 0.26f
        val startX = size.width / 2f - spacing * (colors.size - 1) / 2f
        colors.forEachIndexed { index, color ->
            drawCircle(Color.White, radius * 1.18f, Offset(startX + index * spacing, size.height / 2f))
            drawCircle(color, radius, Offset(startX + index * spacing, size.height / 2f))
        }
    }
}

private fun DrawScope.stackCell(
    o: (Float, Float) -> Offset,
    s: Float,
    outline: Color,
) {
    drawRoundRect(
        color = outline.copy(alpha = 0.45f),
        topLeft = o(0.10f, 0.10f),
        size = Size(s * 0.80f, s * 0.80f),
        cornerRadius = CornerRadius(s * 0.14f),
        style = Stroke(width = s * 0.045f),
    )
}

private fun DrawScope.gotti(center: Offset, color: Color, radius: Float, outline: Color) {
    drawCircle(Color.White, radius * 1.20f, center)
    drawCircle(color, radius, center)
    drawCircle(outline.copy(alpha = 0.45f), radius, center, style = Stroke(width = radius * 0.18f))
}

private fun DrawScope.arrow(start: Offset, end: Offset, color: Color, width: Float) {
    drawLine(color, start, end, strokeWidth = width, cap = StrokeCap.Round)
    arrowHead(end, start, color, width * 1.7f)
}

private fun DrawScope.arrowHead(tip: Offset, from: Offset, color: Color, size: Float) {
    val dx = tip.x - from.x
    val dy = tip.y - from.y
    val length = kotlin.math.hypot(dx, dy).coerceAtLeast(0.001f)
    val ux = dx / length
    val uy = dy / length
    val px = -uy
    val py = ux
    val base = Offset(tip.x - ux * size, tip.y - uy * size)
    val path = Path().apply {
        moveTo(tip.x, tip.y)
        lineTo(base.x + px * size * 0.55f, base.y + py * size * 0.55f)
        lineTo(base.x - px * size * 0.55f, base.y - py * size * 0.55f)
        close()
    }
    drawPath(path, color)
}

private fun DrawScope.miniDie(
    topLeft: Offset,
    side: Float,
    pips: List<Pair<Float, Float>>,
    outline: Color,
) {
    drawRoundRect(
        color = Color.White,
        topLeft = topLeft,
        size = Size(side, side),
        cornerRadius = CornerRadius(side * 0.18f),
    )
    drawRoundRect(
        color = outline.copy(alpha = 0.55f),
        topLeft = topLeft,
        size = Size(side, side),
        cornerRadius = CornerRadius(side * 0.18f),
        style = Stroke(width = side * 0.06f),
    )
    pips.forEach { (x, y) ->
        drawCircle(
            color = Color(0xFF241C1A),
            radius = side * 0.075f,
            center = Offset(topLeft.x + x * side, topLeft.y + y * side),
        )
    }
}

private fun sixPips(): List<Pair<Float, Float>> = listOf(
    0.28f to 0.25f, 0.72f to 0.25f,
    0.28f to 0.50f, 0.72f to 0.50f,
    0.28f to 0.75f, 0.72f to 0.75f,
)

/** Compact gear symbol for the in-game settings button. */
@Composable
fun SettingsGearIcon(
    modifier: Modifier = Modifier,
    tint: Color = MaterialTheme.colorScheme.onSurface,
) {
    Canvas(modifier) {
        val s = size.minDimension
        val c = Offset(s / 2f, s / 2f)
        val teeth = 8
        val outer = s * 0.46f
        val inner = s * 0.28f
        repeat(teeth) { index ->
            val angle = (index * 2.0 * PI / teeth).toFloat()
            val dx = cos(angle)
            val dy = sin(angle)
            drawLine(
                color = tint,
                start = c + Offset(dx * inner, dy * inner),
                end = c + Offset(dx * outer, dy * outer),
                strokeWidth = s * 0.16f,
                cap = StrokeCap.Round,
            )
        }
        drawCircle(tint, radius = inner, center = c, style = Stroke(width = s * 0.11f))
        drawCircle(tint, radius = s * 0.09f, center = c)
    }
}
