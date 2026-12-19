package com.bihariludo.engine

/** Rebuilds the derived stack model from piece positions on the ring. */
internal object StackNormalizer {
    fun normalize(state: GameState): GameState {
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
        for ((ownerAndCell, keys) in groups.entries.sortedWith(
            compareBy({ it.key.first }, { it.key.second }),
        )) {
            if (keys.size < 2) continue
            if (!state.settings.isStackSizeEnabled(keys.size)) continue
            val stack = StackState(
                id = nextId++,
                ownerId = ownerAndCell.first,
                cell = ownerAndCell.second,
                pieceKeys = keys.sortedBy { it.pieceIndex },
            )
            stacks += stack
            stack.pieceKeys.forEach { pieceToStack[it] = stack.id }
        }
        val players = state.players.map { player ->
            player.copy(
                pieces = player.pieces.map { piece ->
                    if (piece.status == PieceStatus.TRACK) {
                        piece.copy(stackId = pieceToStack[piece.key])
                    } else {
                        piece.copy(stackId = null)
                    }
                },
            )
        }
        return state.copy(players = players, stacks = stacks)
    }
}
