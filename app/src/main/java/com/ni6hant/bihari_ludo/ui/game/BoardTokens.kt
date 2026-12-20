package com.ni6hant.bihari_ludo.ui.game

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ni6hant.bihari_ludo.ui.MoveTrail
import com.ni6hant.bihari_ludo.ui.theme.displayName
import com.ni6hant.bihari_ludo.ui.theme.ludoColor
import com.bihariludo.engine.BoardCell
import com.bihariludo.engine.BoardTopology
import com.bihariludo.engine.GameState
import com.bihariludo.engine.LegalAction
import com.bihariludo.engine.LegalActionKind
import com.bihariludo.engine.PieceKey
import com.bihariludo.engine.PieceStatus
import com.bihariludo.engine.PlayerColor
internal data class BoardToken(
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
    val isGhost: Boolean = false,
    /** 0 none, 1 active player's piece while assigning, 2 legal for some value, 3 legal for the dragged value. */
    val highlightLevel: Int = 0,
    /** Tappable only to show the "roll again" reminder while a six chain is open. */
    val reminderTarget: Boolean = false,
)

/**
 * Renders the authoritative domain state. The board only highlights actions
 * supplied by the engine and never computes move legality itself.
 */
@Composable
internal fun PieceToken(token: BoardToken, active: Boolean, onClick: () -> Unit) {
    val dark = isSystemInDarkTheme()
    val color = token.owner.ludoColor(dark)
    val textColor = if (token.owner == PlayerColor.YELLOW) Color(0xFF2A2100) else Color.White
    val borderColor = when {
        token.highlightLevel >= 3 -> Color.White
        token.actionable -> MaterialTheme.colorScheme.onSurface
        token.highlightLevel == 1 -> Color.White.copy(alpha = 0.75f)
        else -> Color.White.copy(alpha = 0.8f)
    }
    val borderWidth = when {
        token.highlightLevel >= 3 -> 3.dp
        token.actionable -> 2.dp
        token.highlightLevel == 1 -> 2.dp
        else -> 1.dp
    }
    val elevation = when {
        token.highlightLevel >= 3 -> 10.dp
        token.actionable -> 6.dp
        token.highlightLevel == 1 -> 3.dp
        else -> 1.dp
    }
    val label = when {
        token.count > 1 -> "${token.owner.name.first()}${token.count}"
        else -> token.owner.name.first().toString()
    }
    Box(
        modifier = Modifier
            .fillMaxSize()
            .alpha(if (active) 1f else 0.45f)
            .shadow(elevation, CircleShape)
            .clip(CircleShape)
            .background(color)
            .border(borderWidth, borderColor, CircleShape)
            .testTag("piece_token_${token.primary.playerId}_${token.primary.pieceIndex}")
            .clickable(enabled = token.actionable || token.reminderTarget, onClick = onClick)
            .semantics {
                contentDescription = buildString {
                    append(token.owner.displayName())
                    append(" ")
                    append(
                        when {
                            token.isGhost && token.count > 1 -> "moving stack of ${token.count}"
                            token.isGhost -> "moving gotti"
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
            fontSize = if (token.count > 1) 10.sp else 12.sp,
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

internal fun boardTokens(
    state: GameState,
    actions: List<LegalAction>,
    moveTrail: MoveTrail? = null,
    hoverTokenId: Int? = null,
    returningKeys: Set<PieceKey> = emptySet(),
): List<BoardToken> {
    val tokens = mutableListOf<BoardToken>()
    val stacked = state.stacks.flatMap { it.pieceKeys }.toSet()
    val frozen = state.turn.frozenPieceKeys
    val hiddenKeys = (moveTrail?.pieceKeys ?: emptySet()) + returningKeys
    val assigning = state.turn.tokens.isNotEmpty()
    val chainOpen = state.turn.consecutiveSixes > 0
    fun highlightLevel(
        ownerId: Int,
        keys: Set<PieceKey>,
        actionable: Boolean,
        isHome: Boolean,
        canEnterBase: Boolean = false,
    ): Int {
        if (hoverTokenId != null && actions.any { action ->
                action.tokenId == hoverTokenId &&
                    (action.targetPieceKeys.any { it in keys } ||
                        (canEnterBase && action.kind == LegalActionKind.ENTER_BASE &&
                            action.primaryPieceKey.playerId == ownerId))
            }
        ) return 3
        if (actionable) return 2
        if (assigning && ownerId == state.activePlayerId && !isHome) return 1
        return 0
    }
    for (stack in state.stacks) {
        if (stack.pieceKeys.all { it in hiddenKeys }) continue
        val player = state.player(stack.ownerId)
        val stackActionable = actions.any { it.kind == LegalActionKind.MOVE && it.targetPieceKeys.any { key -> key in stack.pieceKeys } }
        tokens += BoardToken(
            // Ring stacks carry their ring cell; a stack on the home-entry
            // square carries cell -1 and sits on the first home-lane square.
            cell = if (stack.cell >= 0) BoardTopology.ring[stack.cell]
            else BoardTopology.homeLane(player.color).first(),
            owner = player.color,
            primary = stack.pieceKeys.minWith(compareBy({ it.playerId }, { it.pieceIndex })),
            keys = stack.pieceKeys.toSet(),
            count = stack.rank,
            frozen = stack.pieceKeys.any { it in frozen },
            actionable = stackActionable,
            isBase = false,
            inHomeLane = stack.cell < 0,
            highlightLevel = highlightLevel(stack.ownerId, stack.pieceKeys.toSet(), stackActionable, isHome = false),
        )
    }
    for (player in state.players) {
        for (piece in player.pieces) {
            if (piece.key in stacked) continue
            if (piece.key in hiddenKeys) continue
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
                        highlightLevel = 0,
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
                        reminderTarget = chainOpen && player.id == state.activePlayerId,
                        highlightLevel = highlightLevel(
                            player.id,
                            setOf(piece.key),
                            actions.any { action ->
                                action.kind == LegalActionKind.ENTER_BASE &&
                                    action.primaryPieceKey.playerId == player.id
                            },
                            isHome = false,
                            canEnterBase = true,
                        ),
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
                        reminderTarget = chainOpen && player.id == state.activePlayerId,
                        highlightLevel = highlightLevel(
                            player.id,
                            setOf(piece.key),
                            actions.any { it.kind == LegalActionKind.MOVE && piece.key in it.targetPieceKeys },
                            isHome = false,
                        ),
                    )
                }
                PieceStatus.HOME_PATH -> {
                    tokens += BoardToken(
                        cell = BoardTopology.homeLane(player.color)[
                            (piece.progress - BoardTopology.HOME_PATH_START)
                                .coerceIn(0, BoardTopology.homeLane(player.color).lastIndex)
                        ],
                        owner = player.color,
                        primary = piece.key,
                        keys = setOf(piece.key),
                        count = 1,
                        frozen = piece.key in frozen,
                        actionable = actions.any { it.kind == LegalActionKind.MOVE && piece.key in it.targetPieceKeys },
                        isBase = false,
                        inHomeLane = true,
                        reminderTarget = chainOpen && player.id == state.activePlayerId,
                        highlightLevel = highlightLevel(
                            player.id,
                            setOf(piece.key),
                            actions.any { it.kind == LegalActionKind.MOVE && piece.key in it.targetPieceKeys },
                            isHome = false,
                        ),
                    )
                }
            }
        }
    }
    if (moveTrail != null && moveTrail.cells.isNotEmpty()) {
        val cell = moveTrail.cells[(moveTrail.visibleSteps - 1).coerceIn(moveTrail.cells.indices)]
        tokens += BoardToken(
            cell = cell,
            owner = moveTrail.playerColor,
            primary = moveTrail.pieceKeys.minWith(compareBy({ it.playerId }, { it.pieceIndex })),
            keys = moveTrail.pieceKeys,
            count = moveTrail.pieceKeys.size,
            frozen = false,
            actionable = false,
            isBase = false,
            inHomeLane = false,
            isGhost = true,
        )
    }
    return tokens
}
