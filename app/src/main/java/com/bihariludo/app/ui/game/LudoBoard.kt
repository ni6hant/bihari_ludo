package com.bihariludo.app.ui.game

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.bihariludo.app.ui.theme.displayName
import com.bihariludo.app.ui.theme.ludoColor
import com.bihariludo.engine.BoardCell
import com.bihariludo.engine.BoardTopology
import com.bihariludo.engine.GameState
import com.bihariludo.engine.LegalAction
import com.bihariludo.engine.LegalActionKind
import com.bihariludo.engine.PieceKey
import com.bihariludo.engine.PieceStatus
import com.bihariludo.engine.PlayerColor
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

private data class BoardToken(
    val cell: BoardCell,
    val owner: PlayerColor,
    val primary: PieceKey,
    val keys: Set<PieceKey>,
    val count: Int,
    val frozen: Boolean,
    val actionable: Boolean,
    val isBase: Boolean,
    val inHomeLane: Boolean,
    val isHome: Boolean = false,
)

/**
 * Renders the authoritative domain state. The board only highlights actions
 * supplied by the engine and never computes move legality itself.
 */
@Composable
fun LudoBoard(
    state: GameState,
    legalActions: List<LegalAction>,
    selectedTokenId: Int?,
    onPieceTapped: (PieceKey) -> Unit,
    modifier: Modifier = Modifier,
) {
    val dark = isSystemInDarkTheme()
    val surface = MaterialTheme.colorScheme.surface
    val surfaceVariant = MaterialTheme.colorScheme.surfaceVariant
    val outline = MaterialTheme.colorScheme.outline
    val onSurfaceVariant = MaterialTheme.colorScheme.onSurfaceVariant
    val activeColors = state.players.map { it.color }.toSet()
    val highlightedActions = if (selectedTokenId == null) {
        legalActions
    } else {
        legalActions.filter { it.tokenId == selectedTokenId }
    }
    val tokens = boardTokens(state, highlightedActions)

    BoxWithConstraints(modifier) {
        val side = if (maxWidth < maxHeight) maxWidth else maxHeight
        val cell = side / BoardTopology.GRID_SIZE
        Box(modifier = Modifier.size(side).align(Alignment.Center)) {
            Canvas(Modifier.matchParentSize()) {
                drawBoard(
                    activeColors = activeColors,
                    dark = dark,
                    surface = surface,
                    surfaceVariant = surfaceVariant,
                    outline = outline,
                    onSurfaceVariant = onSurfaceVariant,
                )
            }
            tokens.groupBy { it.cell }.forEach { (cellPosition, group) ->
                val sorted = group.sortedWith(
                    compareBy({ it.owner.ordinal }, { it.isBase }, { it.primary.pieceIndex }),
                )
                val allHome = sorted.all { it.isHome }
                val tokenSize = when {
                    allHome && sorted.size == 1 -> cell * 0.58f
                    allHome && sorted.size == 2 -> cell * 0.52f
                    allHome && sorted.size == 3 -> cell * 0.46f
                    allHome -> cell * 0.42f
                    sorted.size == 1 -> cell * 0.76f
                    sorted.size == 2 -> cell * 0.56f
                    sorted.size <= 4 -> cell * 0.48f
                    else -> cell * 0.38f
                }
                sorted.forEachIndexed { index, token ->
                    val (fractionX, fractionY) = offsetFraction(index, sorted.size)
                    val left = cell * (token.cell.col + 0.5f) - tokenSize * 0.5f + cell * fractionX
                    val top = cell * (token.cell.row + 0.5f) - tokenSize * 0.5f + cell * fractionY
                    Box(
                        modifier = Modifier
                            .offset(x = left, y = top)
                            .size(tokenSize),
                    ) {
                        PieceToken(token = token, onClick = { onPieceTapped(token.primary) })
                    }
                }
            }
        }
    }
}

@Composable
private fun PieceToken(token: BoardToken, onClick: () -> Unit) {
    val dark = isSystemInDarkTheme()
    val color = token.owner.ludoColor(dark)
    val textColor = if (token.owner == PlayerColor.YELLOW) Color(0xFF2A2100) else Color.White
    val borderColor = if (token.actionable) {
        MaterialTheme.colorScheme.onSurface
    } else {
        Color.White.copy(alpha = 0.8f)
    }
    val label = when {
        token.count > 1 -> "${token.owner.name.first()}${token.count}"
        else -> token.owner.name.first().toString()
    }
    Box(
        modifier = Modifier
            .fillMaxSize()
            .shadow(if (token.actionable) 6.dp else 1.dp, CircleShape)
            .clip(CircleShape)
            .background(color)
            .border(if (token.actionable) 2.dp else 1.dp, borderColor, CircleShape)
            .testTag("piece_token_${token.primary.playerId}_${token.primary.pieceIndex}")
            .clickable(enabled = token.actionable, onClick = onClick)
            .semantics {
                contentDescription = buildString {
                    append(token.owner.displayName())
                    append(" ")
                    append(
                        when {
                            token.isHome -> "gotti home"
                            token.isBase -> "piece in base"
                            token.count > 1 -> "stack of ${token.count}"
                            token.inHomeLane -> "piece in home lane"
                            else -> "piece on track"
                        },
                    )
                    if (token.frozen) append(", frozen")
                    if (token.actionable) append(", movable")
                }
                if (token.actionable) role = Role.Button
            },
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = label,
            color = textColor,
            fontWeight = FontWeight.Bold,
            fontSize = if (token.count > 1) 8.sp else 9.sp,
            maxLines = 1,
        )
        if (token.frozen) {
            Box(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .size(9.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.surface)
                    .border(1.dp, MaterialTheme.colorScheme.onSurface, CircleShape),
                contentAlignment = Alignment.Center,
            ) {
                Text("F", fontSize = 6.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurface)
            }
        }
    }
}

private fun boardTokens(state: GameState, actions: List<LegalAction>): List<BoardToken> {
    val tokens = mutableListOf<BoardToken>()
    val stacked = state.stacks.flatMap { it.pieceKeys }.toSet()
    val frozen = state.turn.frozenPieceKeys
    for (stack in state.stacks) {
        val player = state.player(stack.ownerId)
        tokens += BoardToken(
            cell = BoardTopology.ring[stack.cell],
            owner = player.color,
            primary = stack.pieceKeys.minWith(compareBy({ it.playerId }, { it.pieceIndex })),
            keys = stack.pieceKeys.toSet(),
            count = stack.rank,
            frozen = stack.pieceKeys.any { it in frozen },
            actionable = actions.any { it.kind == LegalActionKind.MOVE && it.targetPieceKeys.any { key -> key in stack.pieceKeys } },
            isBase = false,
            inHomeLane = false,
        )
    }
    for (player in state.players) {
        for (piece in player.pieces) {
            if (piece.key in stacked) continue
            when (piece.status) {
                PieceStatus.HOME -> {
                    tokens += BoardToken(
                        cell = BoardTopology.homeMarkerCell(player.color),
                        owner = player.color,
                        primary = piece.key,
                        keys = setOf(piece.key),
                        count = 1,
                        frozen = false,
                        actionable = false,
                        isBase = false,
                        inHomeLane = false,
                        isHome = true,
                    )
                }
                PieceStatus.BASE -> {
                    tokens += BoardToken(
                        cell = BoardTopology.baseSlots(player.color)[piece.index],
                        owner = player.color,
                        primary = piece.key,
                        keys = setOf(piece.key),
                        count = 1,
                        frozen = false,
                        actionable = actions.any { action ->
                            action.kind == LegalActionKind.ENTER_BASE &&
                                action.primaryPieceKey.playerId == player.id
                        },
                        isBase = true,
                        inHomeLane = false,
                    )
                }
                PieceStatus.TRACK -> {
                    tokens += BoardToken(
                        cell = BoardTopology.ring[BoardTopology.ringIndexFor(player.color, piece.progress)!!],
                        owner = player.color,
                        primary = piece.key,
                        keys = setOf(piece.key),
                        count = 1,
                        frozen = piece.key in frozen,
                        actionable = actions.any { it.kind == LegalActionKind.MOVE && piece.key in it.targetPieceKeys },
                        isBase = false,
                        inHomeLane = false,
                    )
                }
                PieceStatus.HOME_PATH -> {
                    tokens += BoardToken(
                        cell = BoardTopology.homeLane(player.color)[piece.progress - BoardTopology.HOME_PATH_START],
                        owner = player.color,
                        primary = piece.key,
                        keys = setOf(piece.key),
                        count = 1,
                        frozen = piece.key in frozen,
                        actionable = actions.any { it.kind == LegalActionKind.MOVE && piece.key in it.targetPieceKeys },
                        isBase = false,
                        inHomeLane = true,
                    )
                }
            }
        }
    }
    return tokens
}

private fun offsetFraction(index: Int, count: Int): Pair<Float, Float> = when (count) {
    1 -> 0f to 0f
    2 -> if (index == 0) -0.17f to -0.17f else 0.17f to 0.17f
    3 -> listOf(0f to -0.18f, -0.18f to 0.15f, 0.18f to 0.15f)[index]
    4 -> listOf(-0.17f to -0.17f, 0.17f to -0.17f, -0.17f to 0.17f, 0.17f to 0.17f)[index]
    else -> {
        val angle = (2 * PI * index / count).toFloat()
        (cos(angle) * 0.18f) to (sin(angle) * 0.18f)
    }
}

private fun DrawScope.drawBoard(
    activeColors: Set<PlayerColor>,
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
        val active = color in activeColors
        val origin = BoardTopology.baseOrigin(color)
        val ludo = color.ludoColor(dark)
        val topLeft = Offset(origin.col * cell, origin.row * cell)
        drawRoundRect(
            color = if (active) ludo.copy(alpha = 0.22f) else outline.copy(alpha = 0.08f),
            topLeft = topLeft,
            size = Size(cell * 6, cell * 6),
            cornerRadius = CornerRadius(cell * 0.7f),
        )
        drawRoundRect(
            color = if (active) ludo.copy(alpha = 0.30f) else outline.copy(alpha = 0.08f),
            topLeft = topLeft + Offset(cell, cell),
            size = Size(cell * 4, cell * 4),
            cornerRadius = CornerRadius(cell * 0.5f),
        )
        BoardTopology.baseSlots(color).forEach { slot ->
            val center = Offset((slot.col + 0.5f) * cell, (slot.row + 0.5f) * cell)
            drawCircle(Color.White.copy(alpha = 0.85f), radius = cell * 0.34f, center = center)
            drawCircle(
                color = if (active) ludo else outline.copy(alpha = 0.4f),
                radius = cell * 0.25f,
                center = center,
            )
        }
    }

    BoardTopology.ring.forEachIndexed { index, ringCell ->
        val topLeft = Offset(ringCell.col * cell, ringCell.row * cell)
        val inset = cell * 0.055f
        val startOwner = PlayerColor.entries.firstOrNull { BoardTopology.startIndex(it) == index }
        val activeStartOwner = startOwner?.takeIf { it in activeColors }
        val fill = when {
            activeStartOwner != null -> activeStartOwner.ludoColor(dark).copy(alpha = 0.28f)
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
                color = activeStartOwner?.ludoColor(dark) ?: onSurfaceVariant,
            )
        }
        val next = BoardTopology.ring[(index + 1) % BoardTopology.RING_SIZE]
        val nextCenter = Offset((next.col + 0.5f) * cell, (next.row + 0.5f) * cell)
        val dx = nextCenter.x - center.x
        val dy = nextCenter.y - center.y
        val length = kotlin.math.sqrt(dx * dx + dy * dy).coerceAtLeast(0.001f)
        val ux = dx / length
        val uy = dy / length
        val px = -uy
        val py = ux
        val tip = Offset(center.x + ux * cell * 0.20f, center.y + uy * cell * 0.20f)
        val base = Offset(center.x + ux * cell * 0.03f, center.y + uy * cell * 0.03f)
        val chevron = Path().apply {
            moveTo(tip.x, tip.y)
            lineTo(base.x + px * cell * 0.09f, base.y + py * cell * 0.09f)
            lineTo(base.x - px * cell * 0.09f, base.y - py * cell * 0.09f)
            close()
        }
        drawPath(chevron, onSurfaceVariant.copy(alpha = 0.28f))
    }

    PlayerColor.entries.forEach { color ->
        val active = color in activeColors
        val ludo = color.ludoColor(dark)
        BoardTopology.homeLane(color).forEachIndexed { index, laneCell ->
            val topLeft = Offset(laneCell.col * cell, laneCell.row * cell)
            val inset = cell * 0.055f
            drawRoundRect(
                color = if (active) ludo.copy(alpha = 0.24f + index * 0.045f) else outline.copy(alpha = 0.07f),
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
    fun homeColor(color: PlayerColor): Color =
        if (color in activeColors) color.ludoColor(dark).copy(alpha = 0.85f) else outline.copy(alpha = 0.12f)
    drawTriangle(topLeft, topRight, center, homeColor(PlayerColor.GREEN))
    drawTriangle(topRight, bottomRight, center, homeColor(PlayerColor.YELLOW))
    drawTriangle(bottomRight, bottomLeft, center, homeColor(PlayerColor.BLUE))
    drawTriangle(bottomLeft, topLeft, center, homeColor(PlayerColor.RED))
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
