package com.bihariludo.engine

/**
 * Rebuilds the derived stack model from piece positions.
 *
 * A stack (double/triple/quadruple) may only exist:
 * - on a non-star ring square, or
 * - on the first home-entry square (progress 51, the white arrow square).
 *
 * Stacks never form on star/rest squares (home-spawn or Pakki) and break
 * automatically when a formation enters the final five coloured home-lane
 * squares (progress 52..56). Pieces sharing such a square stay there as
 * singles, each movable on its own. Any pre-existing stack that lands on a
 * star or in the final five therefore dissolves here.
 */
internal object StackNormalizer {
    fun normalize(state: GameState): GameState {
        // Key: owner to (ring cell, or -1 for the home-entry square).
        val groups = linkedMapOf<Pair<Int, Int>, MutableList<PieceKey>>()
        for (player in state.players) {
            for (piece in player.pieces) {
                val cell = stackCellFor(player.color, piece) ?: continue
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
                    // stackId only ever points at a stack rebuilt above;
                    // every other piece (including home-lane singles on
                    // progress 52..56 and star co-tenants) is unstacked.
                    piece.copy(stackId = pieceToStack[piece.key])
                },
            )
        }
        return state.copy(players = players, stacks = stacks)
    }

    /** Ring cell for stack grouping, -1 on the home-entry square, null where stacks cannot form. */
    private fun stackCellFor(color: PlayerColor, piece: PieceState): Int? = when (piece.status) {
        PieceStatus.TRACK -> {
            val cell = BoardTopology.ringIndexFor(color, piece.progress) ?: return null
            if (BoardTopology.isSafeRingIndex(cell)) null else cell
        }
        // The first home-lane square is still stackable; the final five
        // coloured squares always split formations into singles.
        PieceStatus.HOME_PATH ->
            if (piece.progress == BoardTopology.HOME_PATH_START) -1 else null
        else -> null
    }
}
