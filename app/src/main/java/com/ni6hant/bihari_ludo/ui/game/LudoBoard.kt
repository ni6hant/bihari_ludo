package com.ni6hant.bihari_ludo.ui.game

import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ni6hant.bihari_ludo.ui.FadedLastRoll
import com.ni6hant.bihari_ludo.ui.RollReminder
import com.ni6hant.bihari_ludo.ui.BlockedPath
import com.ni6hant.bihari_ludo.ui.BoardCelebration
import com.ni6hant.bihari_ludo.ui.CelebrationType
import com.ni6hant.bihari_ludo.ui.MoveTrail
import com.ni6hant.bihari_ludo.ui.ReturningGotti
import com.ni6hant.bihari_ludo.ui.ThreeSixesNotice
import com.ni6hant.bihari_ludo.ui.theme.ludoColor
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
    returningGottis: List<ReturningGotti> = emptyList(),
    threeSixesNotice: ThreeSixesNotice? = null,
    fadedLastRoll: FadedLastRoll? = null,
    rollReminder: RollReminder? = null,
    onValueDropped: (tokenId: Int, pieceKey: PieceKey) -> Unit = { _, _ -> },
    baseConsole: @Composable (PlayerColor, Modifier, (Int, Offset) -> Unit, (Int?) -> Unit) -> Unit = { _, _, _, _ -> },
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
    var draggingTokenId by remember { mutableStateOf<Int?>(null) }
    val tokens = boardTokens(
        state,
        highlightedActions,
        moveTrail,
        hoverTokenId = draggingTokenId,
        returningKeys = returningGottis.map { it.key }.toSet(),
    )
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
                // Largest size that still fits the square: a lone gotti can
                // nearly fill it, while gottis sharing a square are limited by
                // their spread offsets (half-size + offset <= half a cell).
                val tokenSize = when {
                    allGhost -> cell * 0.78f
                    allHome && sorted.size == 1 -> cell * 0.64f
                    allHome && sorted.size == 2 -> cell * 0.56f
                    allHome && sorted.size == 3 -> cell * 0.50f
                    allHome -> cell * 0.46f
                    sorted.size == 1 -> cell * 0.94f
                    sorted.size == 2 -> cell * 0.64f
                    sorted.size == 3 -> cell * 0.62f
                    sorted.size == 4 -> cell * 0.62f
                    else -> cell * 0.60f
                }
                sorted.forEachIndexed { index, token ->
                    val (rawFractionX, rawFractionY) = offsetFraction(index, sorted.size)
                    // Home gottis cluster inside a smaller rectangle near the
                    // centre of their triangle, never out on the edge cell.
                    val fractionScale = if (token.isHome) 0.55f else 1f
                    val fractionX = rawFractionX * fractionScale
                    val fractionY = rawFractionY * fractionScale
                    val anchorCol = if (token.isHome) {
                        7.5f + ((token.cell.col + 0.5f) - 7.5f) * 0.45f
                    } else {
                        token.cell.col + 0.5f
                    }
                    val anchorRow = if (token.isHome) {
                        7.5f + ((token.cell.row + 0.5f) - 7.5f) * 0.45f
                    } else {
                        token.cell.row + 0.5f
                    }
                    val left = cell * anchorCol - tokenSize * 0.5f + cell * fractionX
                    val top = cell * anchorRow - tokenSize * 0.5f + cell * fractionY
                    Box(
                        modifier = Modifier
                            .offset(x = left, y = top)
                            .size(tokenSize)
                            .onGloballyPositioned { coords ->
                                val origin = coords.positionInRoot()
                                // Generous drop zones: home-lane gottis get the
                                // largest zone, everything else a modest pad.
                                val padX = coords.size.width * if (token.inHomeLane) 0.85f else 0.30f
                                val padY = coords.size.height * if (token.inHomeLane) 0.85f else 0.30f
                                val rect = Rect(
                                    origin.x - padX,
                                    origin.y - padY,
                                    origin.x + coords.size.width + padX,
                                    origin.y + coords.size.height + padY,
                                )
                                val hit = TokenHit(rect, token.primary, token.actionable)
                                if (tokenHits[token.primary] != hit) {
                                    tokenHits = tokenHits + (token.primary to hit)
                                }
                            },
                    ) {
                        if (rollReminder != null && rollReminder.pieceKey in token.keys) {
                            RemindedPiece(
                                token = token,
                                active = token.isGhost || token.owner == state.activePlayer.color,
                                onClick = { onPieceTapped(token.primary) },
                            )
                        } else {
                            PieceToken(
                                token = token,
                                active = token.isGhost || token.owner == state.activePlayer.color,
                                onClick = { onPieceTapped(token.primary) },
                            )
                        }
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

            // Faded reminder of the last value when a roll had nothing to run.
            fadedLastRoll?.let { faded ->
                val fadedOrigin = BoardTopology.baseOrigin(faded.playerColor)
                androidx.compose.foundation.layout.Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(4.dp),
                    modifier = Modifier
                        .offset(
                            x = cell * (fadedOrigin.col + 1),
                            y = cell * (fadedOrigin.row + 1),
                        )
                        .size(cell * 4)
                        .semantics { contentDescription = "Last roll ${faded.face}" },
                ) {
                    androidx.compose.foundation.layout.Spacer(
                        Modifier
                            .weight(1f)
                            .fillMaxWidth(),
                    )
                    androidx.compose.foundation.layout.Box(
                        Modifier
                            .size(38.dp)
                            .alpha(0.35f),
                    ) {
                        DieFace(
                            face = faded.face,
                            highlightFace = null,
                            modifier = Modifier.fillMaxSize(),
                            background = Color(0xFFF3E9D6),
                            pipColor = Color(0xFF2A211B),
                        )
                    }
                    androidx.compose.foundation.layout.Box(
                        Modifier
                            .size(28.dp)
                            .alpha(0.35f)
                            .background(Color(0xFFF3E9D6), RoundedCornerShape(8.dp))
                            .border(1.dp, Color(0xFF2A211B), RoundedCornerShape(8.dp)),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            faded.face.toString(),
                            color = Color(0xFF241C1A),
                            fontWeight = FontWeight.Black,
                            textDecoration = androidx.compose.ui.text.style.TextDecoration.Underline,
                        )
                    }
                    androidx.compose.foundation.layout.Spacer(
                        Modifier
                            .weight(1f)
                            .fillMaxWidth(),
                    )
                }
            }

            // Eliminated gottis fly back to their own base square.
            returningGottis.forEach { returning ->
                val t = returning.fraction.coerceIn(0f, 1f)
                val centreCol = (returning.fromCell.col + 0.5f) +
                    ((returning.toCell.col + 0.5f) - (returning.fromCell.col + 0.5f)) * t
                val centreRow = (returning.fromCell.row + 0.5f) +
                    ((returning.toCell.row + 0.5f) - (returning.fromCell.row + 0.5f)) * t -
                    sin(t * PI.toFloat()) * 0.7f
                val returnSize = cell * (0.62f + sin(t * PI.toFloat()) * 0.10f)
                Box(
                    Modifier
                        .offset(
                            x = cell * centreCol - returnSize * 0.5f,
                            y = cell * centreRow - returnSize * 0.5f,
                        )
                        .size(returnSize)
                        .semantics {
                            contentDescription = "${returning.playerColor.name.lowercase()} gotti returning home"
                        },
                ) {
                    PieceToken(
                        token = BoardToken(
                            cell = returning.toCell,
                            owner = returning.playerColor,
                            primary = returning.key,
                            keys = setOf(returning.key),
                            count = 1,
                            frozen = false,
                            actionable = false,
                            isBase = false,
                            inHomeLane = false,
                            isGhost = true,
                        ),
                        active = true,
                        onClick = {},
                    )
                }
            }

            threeSixesNotice?.let { notice ->
                val noticeOrigin = BoardTopology.baseOrigin(notice.playerColor)
                Box(
                    Modifier
                        .offset(x = cell * (noticeOrigin.col + 1), y = cell * (noticeOrigin.row + 1))
                        .size(cell * 4)
                        .background(Color(0xFF7F1D1D).copy(alpha = 0.88f), RoundedCornerShape(10.dp))
                        .border(2.dp, Color(0xFFF87171), RoundedCornerShape(10.dp))
                        .semantics { contentDescription = "Three sixes. Turn forfeited." },
                    contentAlignment = Alignment.Center,
                ) {
                    androidx.compose.foundation.layout.Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Text(
                            "6  6  6  ✕",
                            color = Color.White,
                            fontWeight = FontWeight.Black,
                            fontSize = 20.sp,
                        )
                        Text(
                            "Three sixes — turn lost",
                            color = Color.White.copy(alpha = 0.9f),
                            fontWeight = FontWeight.Bold,
                            fontSize = 10.sp,
                        )
                    }
                }
            }

            val activeColor = state.activePlayer.color
            val origin = BoardTopology.baseOrigin(activeColor)
            baseConsole(
                activeColor,
                Modifier
                    .offset(x = cell * (origin.col + 1), y = cell * (origin.row + 1))
                    .size(cell * 4),
                { tokenId, point ->
                    val target = resolveDrop(point)
                    if (target != null) {
                        onValueDropped(tokenId, target)
                    }
                },
                { tokenId -> draggingTokenId = tokenId },
            )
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
    val duration = if (event.type == CelebrationType.HOME) 2_800 else 950
    LaunchedEffect(event.id) {
        progress.snapTo(0f)
        progress.animateTo(1f, tween(durationMillis = duration))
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
            // Home party: staggered rings plus confetti bursting from the centre.
            repeat(3) { ringIndex ->
                val ringT = ((t + ringIndex * 0.28f) % 1f)
                drawCircle(
                    color = Color(0xFFFFC107).copy(alpha = (1f - ringT) * 0.9f),
                    radius = cellSize * (0.18f + ringT * 0.85f),
                    center = center,
                    style = Stroke(width = cellSize * 0.10f),
                )
            }
            val palette = listOf(
                Color(0xFFFFC107), Color(0xFF4CAF50), Color(0xFF2196F3),
                Color(0xFFE91E63), Color(0xFFFF5722), Color.White,
            )
            repeat(26) { index ->
                val angle = index * 2.399f + event.id * 0.7f
                val speed = 0.55f + (index % 5) * 0.12f
                val dx = kotlin.math.cos(angle) * speed * t
                val dy = kotlin.math.sin(angle) * speed * t + 1.1f * t * t
                drawCircle(
                    color = palette[index % palette.size].copy(alpha = (1f - t).coerceAtLeast(0f)),
                    radius = cellSize * 0.045f,
                    center = Offset(center.x + cellSize * dx, center.y + cellSize * dy),
                )
            }
            drawCircle(
                color = actor.copy(alpha = (1f - t).coerceAtLeast(0f)),
                radius = cellSize * (0.22f - t * 0.12f),
                center = center,
            )
        }
    }
}

private fun offsetFraction(index: Int, count: Int): Pair<Float, Float> = when (count) {    1 -> 0f to 0f
    2 -> if (index == 0) -0.17f to -0.17f else 0.17f to 0.17f
    3 -> listOf(0f to -0.18f, -0.18f to 0.15f, 0.18f to 0.15f)[index]
    4 -> listOf(-0.17f to -0.17f, 0.17f to -0.17f, -0.17f to 0.17f, 0.17f to 0.17f)[index]
    else -> {
        val angle = (2 * PI * index / count).toFloat()
        (cos(angle) * 0.18f) to (sin(angle) * 0.18f)
    }
}

/**
 * The gotti the player tried to use while a six chain is open: it wiggles and
 * carries a pulsing roll icon until they roll again.
 */
@Composable
private fun RemindedPiece(token: BoardToken, active: Boolean, onClick: () -> Unit) {
    val transition = rememberInfiniteTransition(label = "roll-reminder")
    val angle by transition.animateFloat(
        initialValue = -14f,
        targetValue = 14f,
        animationSpec = infiniteRepeatable(tween(durationMillis = 110), repeatMode = RepeatMode.Reverse),
        label = "roll-reminder-wiggle",
    )
    val pulse by transition.animateFloat(
        initialValue = 0.35f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(durationMillis = 420), repeatMode = RepeatMode.Reverse),
        label = "roll-reminder-pulse",
    )
    Box(Modifier.fillMaxSize().graphicsLayer { rotationZ = angle }) {
        PieceToken(token = token, active = active, onClick = onClick)
        Box(
            Modifier
                .align(Alignment.TopEnd)
                .offset(x = 7.dp, y = (-9).dp)
                .alpha(pulse)
                .size(15.dp)
                .clip(CircleShape)
                .background(Color(0xFFF3E9D6))
                .border(1.dp, Color(0xFF2A211B), CircleShape)
                .semantics { contentDescription = "Roll again before moving" },
            contentAlignment = Alignment.Center,
        ) {
            Text(
                "\u21BB",
                fontSize = 10.sp,
                fontWeight = FontWeight.Black,
                color = Color(0xFF2A211B),
            )
        }
    }
}
