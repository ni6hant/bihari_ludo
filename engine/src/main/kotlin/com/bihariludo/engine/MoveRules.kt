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
        if (formation.isStack &&
            !StackMovementPolicy.canMove(formation.rank, token.face, state.settings)
        ) return null
        val to = formation.progress + token.face
        if (to > BoardTopology.HOME_PROGRESS) return null
        if (formation.isStack && to > BoardTopology.LAST_RING_PROGRESS) return null
        if (pathBlocked(state, player, formation.progress, token.face, formation.rank)) return null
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
        face: Int,
        moverRank: Int,
    ): Boolean {
        if (fromProgress > BoardTopology.LAST_RING_PROGRESS) return false
        for (step in 1 until face) {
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
        if (toProgress > BoardTopology.LAST_RING_PROGRESS) return true
        val cell = BoardTopology.ringIndexFor(player.color, toProgress) ?: return false
        val safe = BoardTopology.isSafeRingIndex(cell)

        if (!safe) {
            val opponentRanks = opponentRanksAt(state, cell, player.id)
            if (opponentRanks.any { moverRank < it }) return false
        }

        val ownPiecesHere = state.players.filter { it.id == player.id }.flatMap { it.pieces }
            .count { piece ->
                piece.status == PieceStatus.TRACK &&
                    BoardTopology.ringIndexFor(player.color, piece.progress) == cell
            }
        val combined = moverRank + ownPiecesHere
        if (combined > 4) return false
        if (combined >= 2 && !state.settings.isStackSizeEnabled(combined)) return false
        return true
    }

    private fun opponentRanksAt(state: GameState, cell: Int, ownerId: Int): List<Int> {
        val ranks = mutableListOf<Int>()
        for (stack in state.stacks.filter { it.cell == cell && it.ownerId != ownerId }) {
            ranks += stack.rank
        }
        for (player in state.players.filter { it.id != ownerId }) {
            for (piece in player.pieces) {
                if (piece.status == PieceStatus.TRACK && piece.stackId == null &&
                    BoardTopology.ringIndexFor(player.color, piece.progress) == cell
                ) {
                    ranks += 1
                }
            }
        }
        return ranks
    }
}
