package com.ni6hant.bihari_ludo.ui.game

import com.bihariludo.engine.BoardCell
import com.bihariludo.engine.BoardTopology
import com.bihariludo.engine.GameState
import com.bihariludo.engine.PieceKey
import com.bihariludo.engine.PieceStatus
import com.bihariludo.engine.PlayerColor

/**
 * Explains, in board squares, why dragging a value onto a gotti (or tapping
 * it) cannot work. The board draws this as a red line along the attempted
 * path with a red cross on the blocking square. Purely presentational: the
 * engine remains the only authority on legality.
 */
object BlockedPathDetector {
    fun detect(state: GameState, tokenFace: Int, pieceKey: PieceKey, id: Long): BlockedPathData? {
        val player = state.activePlayer
        val piece = state.players.flatMap { it.pieces }.firstOrNull { it.key == pieceKey }
            ?: return null
        if (piece.ownerId != player.id) {
            // The blocked square is the opponent's own gotti square, so map
            // it with the owner's colour - never the active player's (that
            // put the cross on an unrelated square).
            val ownerColor = state.player(piece.ownerId).color
            val cell = BoardTopology.cellFor(ownerColor, piece)
            return BlockedPathData(
                id = id,
                cells = listOf(cell),
                blockerCell = cell,
                reason = "That is not ${player.color.name.lowercase()}’s gotti.",
            )
        }
        if (piece.status == PieceStatus.HOME) {
            val cell = BoardTopology.homeMarkerCell(player.color)
            return BlockedPathData(
                id,
                listOf(cell),
                cell,
                "That gotti has reached home and cannot move again.",
            )
        }
        if (piece.status == PieceStatus.BASE) {
            if (tokenFace != 6) {
                val cell = BoardTopology.baseSlots(player.color)[piece.index]
                return BlockedPathData(id, listOf(cell), cell, "Only a 6 brings a gotti out.")
            }
            return null
        }
        val stack = state.stacks.firstOrNull { piece.key in it.pieceKeys }
        val rank = stack?.rank ?: 1
        val from = piece.progress
        val fromCell = BoardTopology.cellFor(player.color, piece)

        if (piece.key in state.turn.frozenPieceKeys) {
            return BlockedPathData(id, listOf(fromCell), fromCell, "That gotti is frozen this turn.")
        }
        if (rank > 1 && tokenFace % rank != 0) {
            return BlockedPathData(
                id,
                listOf(fromCell),
                fromCell,
                "A stack of $rank needs a value divisible by $rank (got $tokenFace).",
            )
        }
        val distance = if (rank > 1) tokenFace / rank else tokenFace
        val to = from + distance
        if (to > BoardTopology.HOME_PROGRESS) {
            val cells = ((from + 1).coerceAtMost(BoardTopology.HOME_PROGRESS)..BoardTopology.HOME_PROGRESS)
                .map { BoardTopology.cellForProgress(player.color, it) }
                .ifEmpty { listOf(fromCell) }
            return BlockedPathData(
                id,
                cells,
                cells.last(),
                "Overshoot - an exact roll is needed to reach home.",
            )
        }

        // An opposing higher stack square anywhere strictly ahead blocks the
        // whole move (exact landing on it, by contrast, is legal).
        for (step in 1 until distance) {
            val progress = from + step
            if (progress > BoardTopology.LAST_RING_PROGRESS) break
            val cell = BoardTopology.ringIndexFor(player.color, progress) ?: break
            val blocker = state.stacks.firstOrNull {
                it.cell == cell && it.ownerId != player.id &&
                    it.rank > rank && !state.settings.allowLowerRankPass
            } ?: continue
            val owner = state.player(blocker.ownerId)
            val cells = (from + 1..progress).map { BoardTopology.cellForProgress(player.color, it) }
            return BlockedPathData(
                id,
                cells,
                BoardTopology.ring[cell],
                "Blocked by ${owner.color.name.lowercase()} stack of ${blocker.rank}.",
            )
        }

        val destCell = BoardTopology.cellForProgress(player.color, to)
        return BlockedPathData(
            id,
            (from + 1..to).map { BoardTopology.cellForProgress(player.color, it) },
            destCell,
            "That ${player.color.name.lowercase()} gotti cannot use $tokenFace.",
        )
    }

    data class BlockedPathData(
        val id: Long,
        val cells: List<BoardCell>,
        val blockerCell: BoardCell,
        val reason: String,
    )
}
