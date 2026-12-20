package com.bihariludo.engine

/** Structural and persisted-state validation. */
internal object GameStateValidator {
    fun validate(state: GameState): List<String> {
        val errors = mutableListOf<String>()
        if (state.stateVersion != 7) errors += "Unsupported state version ${state.stateVersion}"
        if (state.players.size !in 2..4) errors += "Player count must be 2..4"
        if (state.players.map { it.id }.distinct().size != state.players.size) errors += "Duplicate player ids"
        if (state.players.map { it.color }.distinct().size != state.players.size) errors += "Duplicate player colours"
        if (state.players.none { it.id == state.activePlayerId }) errors += "Unknown active player"
        if (state.turn.playerId != state.activePlayerId) errors += "Turn player is not active player"

        val allKeys = mutableSetOf<PieceKey>()
        for (player in state.players) {
            if (player.pieces.size != BoardTopology.PIECES_PER_PLAYER) {
                errors += "Player ${player.id} must have four pieces"
            }
            if (player.achievements.distinct().size != player.achievements.size) {
                errors += "Player ${player.id} has duplicate achievements"
            }
            for (piece in player.pieces) {
                if (piece.ownerId != player.id) errors += "Piece owner mismatch for ${piece.key}"
                if (!allKeys.add(piece.key)) errors += "Duplicate piece ${piece.key}"
                when (piece.status) {
                    PieceStatus.BASE -> if (piece.progress != -1) errors += "Base piece has progress"
                    PieceStatus.TRACK -> if (piece.progress !in 0..BoardTopology.LAST_RING_PROGRESS) errors += "Track piece progress out of range"
                    PieceStatus.HOME_PATH -> if (piece.progress !in BoardTopology.HOME_PATH_START until BoardTopology.HOME_PROGRESS) errors += "Home-path progress out of range"
                    PieceStatus.HOME -> if (piece.progress != BoardTopology.HOME_PROGRESS) errors += "Home piece progress is wrong"
                }
            }
        }

        val stackMembers = mutableSetOf<PieceKey>()
        for (stack in state.stacks) {
            if (stack.rank !in 2..4) errors += "Invalid stack rank ${stack.rank}"
            if (!state.settings.isStackSizeEnabled(stack.rank)) errors += "Disabled stack size ${stack.rank}"
            for (key in stack.pieceKeys) {
                if (!stackMembers.add(key)) errors += "Piece $key is in more than one stack"
                val piece = state.players.firstOrNull { it.id == key.playerId }
                    ?.pieces?.firstOrNull { it.index == key.pieceIndex }
                if (piece == null) {
                    errors += "Stack references unknown piece $key"
                } else {
                    if (piece.status != PieceStatus.TRACK) {
                        errors += "Stacked piece $key is not on the ring"
                    } else {
                        val cell = BoardTopology.ringIndexFor(state.player(piece.ownerId).color, piece.progress)
                        if (cell != stack.cell) errors += "Stacked piece $key is on the wrong cell"
                        if (cell != null && BoardTopology.isSafeRingIndex(cell)) {
                            errors += "Stacked piece $key is on a star square"
                        }
                    }
                    if (piece.stackId != stack.id) errors += "Stacked piece $key has stale stack id"
                }
            }
        }
        for (player in state.players) {
            for (piece in player.pieces) {
                if (piece.stackId != null && piece.key !in stackMembers) {
                    errors += "Piece ${piece.key} points to a missing stack"
                }
                // Stacks only exist on the ring; the home lane always splits.
                if (piece.status == PieceStatus.HOME_PATH && piece.stackId != null) {
                    errors += "Piece ${piece.key} is stacked in the home lane"
                }
                // A gotti that reached home can never move again.
                if (piece.status == PieceStatus.HOME && piece.stackId != null) {
                    errors += "Home piece ${piece.key} belongs to a stack"
                }
            }
        }

        if (state.turn.tokens.map { it.id }.distinct().size != state.turn.tokens.size) {
            errors += "Duplicate dice token ids"
        }
        if (state.turn.tokens.any { it.face !in 1..6 }) errors += "Invalid dice token face"
        if (state.settings.diceProfile == DiceProfile.HIDDEN_ADVANTAGE) {
            val assignment = state.hiddenAssignment
            if (assignment == null) {
                errors += "Hidden profile has no assignment"
            } else if (assignment.entries.map { it.playerId }.sorted() != state.players.map { it.id }.sorted()) {
                errors += "Hidden assignment does not cover every player exactly once"
            }
        } else if (state.hiddenAssignment != null) {
            errors += "Hidden assignment exists for a non-hidden profile"
        }

        if (state.ranking.distinct().size != state.ranking.size) errors += "Duplicate ranking entries"
        if (state.ranking.any { id -> state.players.none { it.id == id } }) {
            errors += "Ranking references an unknown player"
        }
        state.ranking.forEachIndexed { index, id ->
            val isLastPlace = state.phase == GamePhase.GAME_OVER && index == state.ranking.lastIndex
            if (!isLastPlace && state.player(id).pieces.any { it.status != PieceStatus.HOME }) {
                errors += "Ranked player $id has not finished"
            }
        }
        if (state.phase == GamePhase.PLAYING && state.activePlayerId in state.ranking) {
            errors += "Active player has already finished"
        }

        if (state.phase == GamePhase.GAME_OVER) {
            val winner = state.winnerPlayerId
            if (winner == null || state.players.none { it.id == winner }) {
                errors += "Finished game has no valid winner"
            } else if (state.player(winner).pieces.any { it.status != PieceStatus.HOME }) {
                errors += "Winner has not brought every piece home"
            }
            if (state.ranking.sorted() != state.players.map { it.id }.sorted()) {
                errors += "Finished game ranking does not cover every player"
            }
            if (winner != null && state.ranking.firstOrNull() != winner) {
                errors += "Winner is not the first place"
            }
        } else if (state.winnerPlayerId != null) {
            errors += "Winner set while game is still playing"
        }
        return errors
    }
}
