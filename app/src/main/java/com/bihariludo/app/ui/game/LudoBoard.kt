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
import com.bihariludo.app.ui.MoveTrail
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
    moveTrail: MoveTrail? = null,
    baseConsole: @Composable (com.bihariludo.engine.PlayerColor, Modifier) -> Unit = { _, _ -> },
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
                            .size(tokenSize),
                    ) {
                        PieceToken(
                            token = token,
                            active = token.isGhost || token.owner == state.activePlayer.color,
                            onClick = { onPieceTapped(token.primary) },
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
            )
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
