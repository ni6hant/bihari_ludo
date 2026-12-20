package com.ni6hant.bihari_ludo.ui.game

import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import com.ni6hant.bihari_ludo.ui.theme.ludoColor
import com.bihariludo.engine.BoardCell
import com.bihariludo.engine.BoardTopology
import com.bihariludo.engine.PlayerColor
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
internal fun DrawScope.drawBoard(
    activeColors: Set<PlayerColor>,
    activeColor: PlayerColor,
    dark: Boolean,
    surface: Color,
    surfaceVariant: Color,
    outline: Color,
    onSurfaceVariant: Color,
) {
    val cell = size.width / BoardTopology.GRID_SIZE
    drawRoundRect(
        color = surface,
        cornerRadius = CornerRadius(cell * 0.6f),
    )
    drawRoundRect(
        color = outline.copy(alpha = 0.35f),
        cornerRadius = CornerRadius(cell * 0.6f),
        style = Stroke(width = cell * 0.05f),
    )

    PlayerColor.entries.forEach { color ->
        val inGame = color in activeColors
        val current = color == activeColor
        val origin = BoardTopology.baseOrigin(color)
        val ludo = color.ludoColor(dark)
        val topLeft = Offset(origin.col * cell, origin.row * cell)
        val outerAlpha = when {
            current -> 0.32f
            inGame -> 0.20f
            else -> 0.14f
        }
        val innerAlpha = when {
            current -> 0.40f
            inGame -> 0.24f
            else -> 0.14f
        }
        drawRoundRect(
            color = if (inGame) ludo.copy(alpha = outerAlpha) else outline.copy(alpha = outerAlpha),
            topLeft = topLeft,
            size = Size(cell * 6, cell * 6),
            cornerRadius = CornerRadius(cell * 0.7f),
        )
        drawRoundRect(
            color = if (inGame) ludo.copy(alpha = innerAlpha) else outline.copy(alpha = innerAlpha),
            topLeft = topLeft + Offset(cell, cell),
            size = Size(cell * 4, cell * 4),
            cornerRadius = CornerRadius(cell * 0.5f),
        )
        if (current) {
            drawRoundRect(
                color = Color.White.copy(alpha = 0.30f),
                topLeft = topLeft + Offset(cell * 0.85f, cell * 0.85f),
                size = Size(cell * 4.3f, cell * 4.3f),
                cornerRadius = CornerRadius(cell * 0.6f),
                style = Stroke(width = cell * 0.20f),
            )
            drawRoundRect(
                color = Color.White.copy(alpha = 0.90f),
                topLeft = topLeft + Offset(cell, cell),
                size = Size(cell * 4, cell * 4),
                cornerRadius = CornerRadius(cell * 0.5f),
                style = Stroke(width = cell * 0.075f),
            )
        }
        BoardTopology.baseSlots(color).forEach { slot ->
            val center = Offset((slot.col + 0.5f) * cell, (slot.row + 0.5f) * cell)
            drawCircle(Color.White.copy(alpha = if (current) 0.95f else 0.75f), radius = cell * 0.34f, center = center)
            // Every slot of a colour in play carries that colour, occupied or
            // not, so no slot ever looks uncoloured.
            drawCircle(
                color = if (inGame) ludo.copy(alpha = if (current) 1f else 0.85f) else outline.copy(alpha = 0.4f),
                radius = cell * 0.26f,
                center = center,
            )
        }
    }

    BoardTopology.ring.forEachIndexed { index, ringCell ->
        val topLeft = Offset(ringCell.col * cell, ringCell.row * cell)
        val inset = cell * 0.055f
        val startOwner = PlayerColor.entries.firstOrNull { BoardTopology.startIndex(it) == index }
        val activeStartOwner = startOwner?.takeIf { it == activeColor }
        val fill = when {
            activeStartOwner != null -> activeStartOwner.ludoColor(dark).copy(alpha = 0.32f)
            startOwner != null -> startOwner.ludoColor(dark).copy(alpha = 0.10f)
            else -> surfaceVariant.copy(alpha = 0.55f)
        }
        drawRoundRect(
            color = fill,
            topLeft = topLeft + Offset(inset, inset),
            size = Size(cell - inset * 2, cell - inset * 2),
            cornerRadius = CornerRadius(cell * 0.16f),
        )
        drawRoundRect(
            color = outline.copy(alpha = 0.30f),
            topLeft = topLeft + Offset(inset, inset),
            size = Size(cell - inset * 2, cell - inset * 2),
            cornerRadius = CornerRadius(cell * 0.16f),
            style = Stroke(width = cell * 0.035f),
        )
        val center = Offset((ringCell.col + 0.5f) * cell, (ringCell.row + 0.5f) * cell)
        if (index in BoardTopology.safeRingIndices) {
            drawStar(
                center = center,
                outer = cell * 0.20f,
                inner = cell * 0.085f,
                color = activeStartOwner?.ludoColor(dark) ?: onSurfaceVariant.copy(alpha = 0.55f),
            )
        }
    }

    // Direction-of-travel arrows, mirrored for every colour:
    // 1. a diagonal arrow at the ring's inner-corner turn beside each base,
    // 2. a curved arrow at each arm tip turning from the ring into that
    //    colour's home lane (always a right turn off the clockwise ring).
    // Ordinary ring squares carry no per-square chevrons.
    PlayerColor.entries.forEach { color ->
        val alpha = when {
            color == activeColor -> 0.95f
            color in activeColors -> 0.60f
            else -> 0.28f
        }
        val arrowColor = color.ludoColor(dark).copy(alpha = alpha)
        val cornerIndex = BoardTopology.cornerTurnIndex(color)
        drawArrowLine(
            start = cellCenter(BoardTopology.ring[cornerIndex], cell),
            end = cellCenter(BoardTopology.ring[(cornerIndex + 1) % BoardTopology.RING_SIZE], cell),
            color = arrowColor,
            head = cell * 0.24f,
            stroke = cell * 0.06f,
        )
        val tipIndex = (BoardTopology.startIndex(color) + BoardTopology.LAST_RING_PROGRESS) %
            BoardTopology.RING_SIZE
        drawTurnArrow(
            incoming = cellCenter(BoardTopology.ring[(tipIndex - 1 + BoardTopology.RING_SIZE) % BoardTopology.RING_SIZE], cell),
            tip = cellCenter(BoardTopology.ring[tipIndex], cell),
            lane = cellCenter(BoardTopology.homeLane(color).first(), cell),
            color = arrowColor,
            head = cell * 0.24f,
            stroke = cell * 0.06f,
        )
    }

    PlayerColor.entries.forEach { color ->
        val inGame = color in activeColors
        val current = color == activeColor
        val ludo = color.ludoColor(dark)
        BoardTopology.homeLane(color).forEachIndexed { index, laneCell ->
            val topLeft = Offset(laneCell.col * cell, laneCell.row * cell)
            val inset = cell * 0.055f
            val laneAlpha = when {
                current -> 0.26f + index * 0.05f
                inGame -> 0.12f
                else -> 0.08f
            }
            // Index 0 is the white home-entry square (where stacks may still
            // exist); indices 1..5 are the final five coloured squares.
            val laneFill = when {
                index == 0 -> surfaceVariant.copy(alpha = 0.55f)
                inGame -> ludo.copy(alpha = laneAlpha)
                else -> outline.copy(alpha = laneAlpha)
            }
            drawRoundRect(
                color = laneFill,
                topLeft = topLeft + Offset(inset, inset),
                size = Size(cell - inset * 2, cell - inset * 2),
                cornerRadius = CornerRadius(cell * 0.16f),
            )
            drawRoundRect(
                color = outline.copy(alpha = 0.24f),
                topLeft = topLeft + Offset(inset, inset),
                size = Size(cell - inset * 2, cell - inset * 2),
                cornerRadius = CornerRadius(cell * 0.16f),
                style = Stroke(width = cell * 0.03f),
            )
        }
    }

    val center = Offset(7.5f * cell, 7.5f * cell)
    val topLeft = Offset(6f * cell, 6f * cell)
    val topRight = Offset(9f * cell, 6f * cell)
    val bottomRight = Offset(9f * cell, 9f * cell)
    val bottomLeft = Offset(6f * cell, 9f * cell)
    fun homeColor(color: PlayerColor): Color {
        val pale = androidx.compose.ui.graphics.lerp(color.ludoColor(dark), Color.White, 0.74f)
        return when {
            color == activeColor -> pale
            color in activeColors -> pale.copy(alpha = 0.82f)
            else -> pale.copy(alpha = 0.55f)
        }
    }
    // One triangle per seat, picked from the arm direction, so no colour has
    // its own drawing branch.
    val corners = listOf(topLeft, topRight, bottomRight, bottomLeft)
    BoardTopology.seats.forEach { seat ->
        val direction = Offset(seat.homeMarker.col - 7f, seat.homeMarker.row - 7f)
        val edge = corners.filter { corner ->
            val offset = corner - center
            offset.x * direction.x + offset.y * direction.y > 0f
        }
        if (edge.size == 2) {
            drawTriangle(edge[0], edge[1], center, homeColor(seat.color))
        }
    }
    drawRect(
        color = outline.copy(alpha = 0.4f),
        topLeft = topLeft,
        size = Size(cell * 3, cell * 3),
        style = Stroke(width = cell * 0.05f),
    )
}

private fun DrawScope.drawTriangle(a: Offset, b: Offset, c: Offset, color: Color) {
    val path = Path().apply {
        moveTo(a.x, a.y)
        lineTo(b.x, b.y)
        lineTo(c.x, c.y)
        close()
    }
    drawPath(path, color)
}

private fun DrawScope.cellCenter(boardCell: BoardCell, cell: Float): Offset =
    Offset((boardCell.col + 0.5f) * cell, (boardCell.row + 0.5f) * cell)

private fun DrawScope.drawArrowHead(tip: Offset, from: Offset, color: Color, head: Float) {
    val dx = tip.x - from.x
    val dy = tip.y - from.y
    val length = kotlin.math.sqrt(dx * dx + dy * dy).coerceAtLeast(0.001f)
    val ux = dx / length
    val uy = dy / length
    val px = -uy
    val py = ux
    val path = Path().apply {
        moveTo(tip.x, tip.y)
        lineTo(tip.x - ux * head + px * head * 0.62f, tip.y - uy * head + py * head * 0.62f)
        lineTo(tip.x - ux * head - px * head * 0.62f, tip.y - uy * head - py * head * 0.62f)
        close()
    }
    drawPath(path, color)
}

/** Straight travel arrow between two ring squares. */
private fun DrawScope.drawArrowLine(
    start: Offset,
    end: Offset,
    color: Color,
    head: Float,
    stroke: Float,
) {
    val dx = end.x - start.x
    val dy = end.y - start.y
    val length = kotlin.math.sqrt(dx * dx + dy * dy).coerceAtLeast(0.001f)
    val unit = Offset(dx / length, dy / length)
    drawLine(color, start, end - unit * head * 0.75f, stroke, StrokeCap.Round)
    drawArrowHead(end, start, color, head)
}

/** Curved arrow from the incoming ring square, turning at the tip into the home lane. */
private fun DrawScope.drawTurnArrow(
    incoming: Offset,
    tip: Offset,
    lane: Offset,
    color: Color,
    head: Float,
    stroke: Float,
) {
    val start = incoming + (tip - incoming) * 0.20f
    val end = tip + (lane - tip) * 0.68f
    val path = Path().apply {
        moveTo(start.x, start.y)
        quadraticTo(tip.x, tip.y, end.x, end.y)
    }
    drawPath(path, color, style = Stroke(width = stroke, cap = StrokeCap.Round))
    val tangent = end - tip
    val length = tangent.getDistance().coerceAtLeast(0.001f)
    val unit = Offset(tangent.x / length, tangent.y / length)
    drawArrowHead(end + unit * head * 0.6f, tip, color, head)
}

private fun DrawScope.drawStar(center: Offset, outer: Float, inner: Float, color: Color) {
    val path = Path()
    for (point in 0 until 10) {
        val radius = if (point % 2 == 0) outer else inner
        val angle = -PI / 2 + point * PI / 5
        val x = center.x + (cos(angle) * radius).toFloat()
        val y = center.y + (sin(angle) * radius).toFloat()
        if (point == 0) path.moveTo(x, y) else path.lineTo(x, y)
    }
    path.close()
    drawPath(path, color)
}
