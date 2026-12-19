package com.bihariludo.app.ui.game

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import com.bihariludo.app.ui.BlockedPath
import com.bihariludo.app.ui.BoardCelebration
import com.bihariludo.app.ui.CelebrationType
import com.bihariludo.app.ui.MoveTrail
import com.bihariludo.app.ui.theme.ludoColor
import com.bihariludo.engine.BoardCell
import com.bihariludo.engine.BoardTopology
import com.bihariludo.engine.GameState
import com.bihariludo.engine.LegalAction
import com.bihariludo.engine.PieceKey
import com.bihariludo.engine.PlayerColor
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

private data class TokenHit(
    val rect: Rect,
    val primary: PieceKey,
    val actionable: Boolean,
)

/**
 * Renders the authoritative domain state. The board only highlights actions
 * supplied by the engine and never computes move legality itself. It does
 * resolve a dragged dice value's drop point to the gotti underneath it, and
 * draws the blocked-path and centre celebration overlays.
 */
@Composable
fun LudoBoard(
    state: GameState,
    legalActions: List<LegalAction>,
    selectedTokenId: Int?,
    onPieceTapped: (PieceKey) -> Unit,
    modifier: Modifier = Modifier,
    moveTrail: MoveTrail? = null,
    blockedPath: BlockedPath? = null,
    celebration: BoardCelebration? = null,
    onValueDropped: (tokenId: Int, pieceKey: PieceKey) -> Unit = { _, _ -> },
    baseConsole: @Composable (PlayerColor, Modifier, (Int, Offset) -> Unit) -> Unit = { _, _, _ -> },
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
    val tokens = boardTokens(state, highlightedActions, moveTrail)
    var tokenHits by remember { mutableStateOf<Map<PieceKey, TokenHit>>(emptyMap()) }

    fun resolveDrop(point: Offset): PieceKey? =
        tokenHits.values
            .filter { it.rect.contains(point) }
            .sortedWith(
                compareByDescending<TokenHit> { it.actionable }
                    .thenBy { it.rect.width * it.rect.height },
            )
            .firstOrNull()?.primary

    BoxWithConstraints(modifier) {
        val side = if (maxWidth < maxHeight) maxWidth else maxHeight
        val cell = side / BoardTopology.GRID_SIZE
        Box(modifier = Modifier.size(side).align(Alignment.Center)) {
            Canvas(Modifier.matchParentSize()) {
                drawBoard(
                    activeColors = activeColors,
                    activeColor = state.activePlayer.color,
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
                val allGhost = sorted.all { it.isGhost }
                val tokenSize = when {
                    allGhost -> cell * 0.62f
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
                            .size(tokenSize)
                            .onGloballyPositioned { coords ->
                                val origin = coords.positionInRoot()
                                val rect = Rect(
                                    origin.x,
                                    origin.y,
                                    origin.x + coords.size.width,
                                    origin.y + coords.size.height,
                                )
                                val hit = TokenHit(rect, token.primary, token.actionable)
                                if (tokenHits[token.primary] != hit) {
                                    tokenHits = tokenHits + (token.primary to hit)
                                }
                            },
                    ) {
                        PieceToken(
                            token = token,
                            active = token.isGhost || token.owner == state.activePlayer.color,
                            onClick = { onPieceTapped(token.primary) },
                        )
                    }
                }
            }

            blockedPath?.let { blocked ->
                Canvas(
                    Modifier
                        .matchParentSize()
                        .semantics { contentDescription = "Blocked path: ${blocked.reason}" },
                ) {
                    drawBlockedPath(blocked)
                }
            }

            celebration?.let { event ->
                Box(
                    Modifier
                        .offset(x = cell * 6, y = cell * 6)
                        .size(cell * 3)
                        .semantics {
                            contentDescription = if (event.type == CelebrationType.CAPTURE) {
                                "Gotti eliminated"
                            } else {
                                "Gotti reached home"
                            }
                        },
                ) {
                    CelebrationArt(event = event, dark = dark)
                }
            }

            val activeColor = state.activePlayer.color
            val origin = BoardTopology.baseOrigin(activeColor)
            baseConsole(
                activeColor,
                Modifier
                    .offset(x = cell * (origin.col + 1), y = cell * (origin.row + 1))
                    .size(cell * 4),
            ) { tokenId, point ->
                val target = resolveDrop(point)
                if (target != null) {
                    onValueDropped(tokenId, target)
                }
            }
        }
    }
}

private fun androidx.compose.ui.graphics.drawscope.DrawScope.drawBlockedPath(blocked: BlockedPath) {
    val cellSize = size.width / BoardTopology.GRID_SIZE
    val red = Color(0xFFD32F2F)
    fun centerOf(boardCell: BoardCell) =
        Offset((boardCell.col + 0.5f) * cellSize, (boardCell.row + 0.5f) * cellSize)
    val centers = blocked.cells.map(::centerOf)
    for (index in 1 until centers.size) {
        drawLine(
            color = red,
            start = centers[index - 1],
            end = centers[index],
            strokeWidth = cellSize * 0.16f,
            cap = StrokeCap.Round,
        )
    }
    centers.forEach { center ->
        drawCircle(color = red.copy(alpha = 0.35f), radius = cellSize * 0.30f, center = center)
    }
    val cross = centerOf(blocked.blockerCell)
    val half = cellSize * 0.34f
    drawLine(red, Offset(cross.x - half, cross.y - half), Offset(cross.x + half, cross.y + half), cellSize * 0.14f, StrokeCap.Round)
    drawLine(red, Offset(cross.x + half, cross.y - half), Offset(cross.x - half, cross.y + half), cellSize * 0.14f, StrokeCap.Round)
    drawCircle(color = red, radius = cellSize * 0.10f, center = cross)
}

@Composable
private fun CelebrationArt(event: BoardCelebration, dark: Boolean) {
    val progress = remember(event.id) { Animatable(0f) }
    LaunchedEffect(event.id) {
        progress.snapTo(0f)
        progress.animateTo(1f, tween(durationMillis = 950))
    }
    val actor = event.playerColor.ludoColor(dark)
    Canvas(Modifier.fillMaxSize()) {
        val cellSize = size.width / 3f
        val center = Offset(size.width / 2f, size.height / 2f)
        val t = progress.value
        val fade = 1f - t * t
        if (event.type == CelebrationType.CAPTURE) {
            // Expanding ring with a knife slash across the centre squares.
            drawCircle(
                color = Color(0xFFD32F2F).copy(alpha = fade),
                radius = cellSize * (0.35f + t * 0.95f),
                center = center,
                style = Stroke(width = cellSize * 0.12f),
            )
            val slashLen = cellSize * (0.45f + t * 0.75f)
            drawLine(
                color = Color.White.copy(alpha = fade),
                start = Offset(center.x - slashLen, center.y + slashLen * 0.7f),
                end = Offset(center.x + slashLen, center.y - slashLen * 0.7f),
                strokeWidth = cellSize * 0.16f,
                cap = StrokeCap.Round,
            )
            drawLine(
                color = Color(0xFFD32F2F).copy(alpha = fade),
                start = Offset(center.x - slashLen * 0.8f, center.y - slashLen * 0.55f),
                end = Offset(center.x + slashLen * 0.8f, center.y + slashLen * 0.55f),
                strokeWidth = cellSize * 0.12f,
                cap = StrokeCap.Round,
            )
        } else {
            // Rising gold ring with a home check mark.
            drawCircle(
                color = Color(0xFFFFC107).copy(alpha = fade),
                radius = cellSize * (0.30f + t * 0.85f),
                center = center,
                style = Stroke(width = cellSize * 0.12f),
            )
            drawCircle(
                color = actor.copy(alpha = 0.85f * fade),
                radius = cellSize * 0.34f,
                center = center,
            )
            val checkMid = Offset(center.x - cellSize * 0.08f, center.y + cellSize * 0.06f)
            val checkStart = Offset(center.x - cellSize * 0.28f, center.y - cellSize * 0.02f)
            val checkEnd = Offset(center.x + cellSize * 0.30f, center.y - cellSize * 0.26f)
            drawLine(Color.White.copy(alpha = fade), checkStart, checkMid, cellSize * 0.13f, StrokeCap.Round)
            drawLine(Color.White.copy(alpha = fade), checkMid, checkEnd, cellSize * 0.13f, StrokeCap.Round)
        }
    }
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
