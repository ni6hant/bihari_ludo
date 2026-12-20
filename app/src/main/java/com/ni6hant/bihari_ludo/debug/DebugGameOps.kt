package com.ni6hant.bihari_ludo.debug

import com.bihariludo.engine.BoardTopology
import com.bihariludo.engine.GameState
import com.bihariludo.engine.PieceKey
import com.bihariludo.engine.PieceStatus
import com.bihariludo.engine.StackState

/**
 * Debug-build mutation helpers. These deliberately bypass the normal public
 * action surface, but keep the derived stack model self-consistent so the rest
 * of the engine can still be exercised. Debug changes are never persisted.
 */
object DebugGameOps {
    fun setPieceProgress(
        state: GameState,
        playerId: Int,
        pieceIndex: Int,
        progress: Int,
    ): GameState {
        require(progress in -1..BoardTopology.HOME_PROGRESS)
        val status = when {
            progress < 0 -> PieceStatus.BASE
            progress <= BoardTopology.LAST_RING_PROGRESS -> PieceStatus.TRACK
            progress < BoardTopology.HOME_PROGRESS -> PieceStatus.HOME_PATH
            else -> PieceStatus.HOME
        }
        val players = state.players.map { player ->
            if (player.id != playerId) player
            else player.copy(
                pieces = player.pieces.map { piece ->
                    if (piece.index != pieceIndex) piece
                    else piece.copy(progress = progress, status = status, stackId = null)
                },
            )
        }
        return rebuildStacks(state.copy(players = players))
    }

    /** Rebuilds stack ids/rank from pieces currently sharing a ring cell. */
    fun rebuildStacks(state: GameState): GameState {
        val groups = linkedMapOf<Pair<Int, Int>, MutableList<PieceKey>>()
        for (player in state.players) {
            for (piece in player.pieces) {
                if (piece.status != PieceStatus.TRACK) continue
                val cell = BoardTopology.ringIndexFor(player.color, piece.progress) ?: continue
                groups.getOrPut(player.id to cell) { mutableListOf() } += piece.key
            }
        }
        val stacks = mutableListOf<StackState>()
        val pieceToStack = mutableMapOf<PieceKey, Int>()
        var nextId = 1
        for ((ownerAndCell, keys) in groups.entries.sortedWith(compareBy({ it.key.first }, { it.key.second }))) {
            if (keys.size < 2 || keys.size > 4) continue
            val stack = StackState(
                id = nextId++,
                ownerId = ownerAndCell.first,
                cell = ownerAndCell.second,
                pieceKeys = keys.sortedBy { it.pieceIndex },
            )
            stacks += stack
            stack.pieceKeys.forEach { pieceToStack[it] = stack.id }
        }
        return state.copy(
            players = state.players.map { player ->
                player.copy(
                    pieces = player.pieces.map { piece ->
                        if (piece.status == PieceStatus.TRACK) {
                            piece.copy(stackId = pieceToStack[piece.key])
                        } else {
                            piece.copy(stackId = null)
                        }
                    },
                )
            },
            stacks = stacks,
        )
    }
}
