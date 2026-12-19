package com.bihariludo.engine

internal data class Formation(
    val ownerId: Int,
    val progress: Int,
    val stackId: Int?,
    val pieceKeys: List<PieceKey>,
) {
    val rank: Int get() = pieceKeys.size
    val isStack: Boolean get() = stackId != null
}

/** Pure legality calculations for base entry and ring/home movement. */
internal object MoveRules {
    /**
     * Squares a token actually moves a formation. Singles move the full face.
     * A stack divides the face by its rank (double: half, triple: third,
     * quadruple: quarter) and still requires the face to be divisible by the
     * rank, so e.g. a double showing 4 moves 2 squares and a triple showing
     * 4 cannot move at all.
     */
    fun movementDistance(rank: Int, face: Int, settings: RuleSettings): Int? {
        if (rank == 1) return face
        if (!StackMovementPolicy.canMove(rank, face, settings)) return null
        return face / rank
    }

    fun enterBaseAction(state: GameState, player: PlayerState, token: DiceToken): LegalAction? {
        if (token.face != 6) return null
        val basePieces = player.pieces.filter { it.status == PieceStatus.BASE }
        if (basePieces.isEmpty()) return null
        if (!canLandOn(state, player, moverRank = 1, toProgress = 0)) return null
        val representative = basePieces.minBy { it.index }
        return LegalAction(
            tokenId = token.id,
            face = token.face,
            kind = LegalActionKind.ENTER_BASE,
            targetPieceKeys = setOf(representative.key),
            fromProgress = -1,
            toProgress = 0,
        )
    }

    fun moveAction(
        state: GameState,
        player: PlayerState,
        formation: Formation,
        token: DiceToken,
    ): LegalAction? {
        if (state.turn.frozenPieceKeys.any { it in formation.pieceKeys }) return null
        val distance = movementDistance(formation.rank, token.face, state.settings) ?: return null
        val to = formation.progress + distance
        if (to > BoardTopology.HOME_PROGRESS) return null
        if (pathBlocked(state, player, formation.progress, distance, formation.rank)) return null
        if (!canLandOn(state, player, formation.rank, to)) return null
        return LegalAction(
            tokenId = token.id,
            face = token.face,
            kind = LegalActionKind.MOVE,
            targetPieceKeys = formation.pieceKeys.toSet(),
            stackId = formation.stackId,
            fromProgress = formation.progress,
            toProgress = to,
        )
    }

    fun formations(state: GameState): List<Formation> {
        val result = mutableListOf<Formation>()
        val stackedKeys = state.stacks.flatMap { it.pieceKeys }.toSet()
        for (stack in state.stacks) {
            val firstPiece = state.players.first { it.id == stack.ownerId }
                .pieces.first { it.key == stack.pieceKeys.first() }
            result += Formation(stack.ownerId, firstPiece.progress, stack.id, stack.pieceKeys)
        }
        for (player in state.players) {
            for (piece in player.pieces) {
                if (piece.key in stackedKeys) continue
                if (piece.status == PieceStatus.TRACK || piece.status == PieceStatus.HOME_PATH) {
                    result += Formation(player.id, piece.progress, null, listOf(piece.key))
                }
            }
        }
        return result
    }

    private fun pathBlocked(
        state: GameState,
        player: PlayerState,
        fromProgress: Int,
        distance: Int,
        moverRank: Int,
    ): Boolean {
        if (fromProgress > BoardTopology.LAST_RING_PROGRESS) return false
        // Only intermediate squares block. Landing exactly on a stack is
        // handled by canLandOn/capture, and passing over own stacks is free.
        for (step in 1 until distance) {
            val progress = fromProgress + step
            if (progress > BoardTopology.LAST_RING_PROGRESS) break
            val cell = BoardTopology.ringIndexFor(player.color, progress) ?: break
            val blockers = state.stacks.filter { it.cell == cell && it.ownerId != player.id }
            if (blockers.any { StackBlockingPolicy.blocksPath(moverRank, it.rank, state.settings) }) {
                return true
            }
        }
        return false
    }

    private fun canLandOn(
        state: GameState,
        player: PlayerState,
        moverRank: Int,
        toProgress: Int,
    ): Boolean {
        if (toProgress > BoardTopology.HOME_PROGRESS) return false
        if (toProgress == BoardTopology.HOME_PROGRESS) return true

        if (toProgress > BoardTopology.LAST_RING_PROGRESS) {
            // Home lane. Stacks may land on the entry square (51) but break
            // into singles on the final five coloured squares (52..56), so a
            // disabled stack size never blocks those landings.
            val ownHere = state.players.filter { it.id == player.id }.flatMap { it.pieces }
                .count { it.status == PieceStatus.HOME_PATH && it.progress == toProgress }
            val combined = moverRank + ownHere
            if (combined > 4) return false
            if (toProgress >= 52 && combined >= 2 && !state.settings.isStackSizeEnabled(combined)) {
                // Breaking into singles is allowed regardless of the setting.
                return true
            }
            if (combined >= 2 && toProgress == BoardTopology.HOME_PATH_START &&
                !state.settings.isStackSizeEnabled(combined)
            ) return false
            return true
        }

        val cell = BoardTopology.ringIndexFor(player.color, toProgress) ?: return false
        val safe = BoardTopology.isSafeRingIndex(cell)
        val ownPiecesHere = state.players.filter { it.id == player.id }.flatMap { it.pieces }
            .count { piece ->
                piece.status == PieceStatus.TRACK &&
                    BoardTopology.ringIndexFor(player.color, piece.progress) == cell
            }
        val combined = moverRank + ownPiecesHere
        if (combined > 4) return false
        if (safe) {
            // Star/rest squares (spawn and Pakki) are safe and never form a
            // stack: gottis may share the square as singles, whatever the
            // stack-size settings.
            return true
        }
        // Exact landing on an opposing stack is allowed (capture/stamp or
        // co-existence is decided by the capture resolver); passing over
        // one is blocked in pathBlocked.
        if (combined >= 2 && !state.settings.isStackSizeEnabled(combined)) return false
        return true
    }
}
