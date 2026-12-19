package com.bihariludo.engine

/** Owns turn hand-off, opening-privilege consumption and bonus settlement. */
internal class TurnManager(
    private val openingPolicy: OpeningAttemptPolicy,
) {
    fun consumeOpeningPrivilege(state: GameState): GameState {
        val playerId = state.turn.playerId
        return state.copy(
            players = state.players.map {
                if (it.id == playerId) it.copy(openingPrivilegeConsumed = true) else it
            },
            turn = state.turn.copy(openingAttemptActive = false, openingAttemptsRemaining = 0),
        )
    }

    fun passTurn(state: GameState): GameState {
        if (state.phase == GamePhase.GAME_OVER) return state
        // Failing the three opening rolls does not consume the opening phase:
        // it lasts until a gotti first leaves the yard (opening six), which
        // is the only path that calls consumeOpeningPrivilege.
        var players = state.players
        val currentIndex = players.indexOfFirst { it.id == state.turn.playerId }
        val next = players[(currentIndex + 1) % players.size]
        val opening = openingPolicy.isEligible(next)
        val attempts = if (opening) openingPolicy.attemptCount else 0
        val message = "${next.name}'s turn" + if (opening) " - three opening attempts" else ""
        val nextTurn = TurnState(
            playerId = next.id,
            phase = TurnPhase.AWAITING_ROLL,
            openingAttemptsRemaining = attempts,
            openingAttemptActive = opening,
            message = message,
        )
        val passed = state.copy(players = players, activePlayerId = next.id, turn = nextTurn)
        return GameEvents.append(passed, GameEventType.TURN_PASSED, next.id, message)
    }

    fun settleSequence(
        input: GameState,
        legalActions: (GameState) -> List<LegalAction>,
    ): GameState {
        if (input.phase == GamePhase.GAME_OVER) return input
        var state = input
        val actions = legalActions(state)
        if (state.turn.tokens.isNotEmpty()) {
            if (actions.isNotEmpty()) {
                return state.copy(turn = state.turn.copy(phase = TurnPhase.AWAITING_ALLOCATION))
            }
            if (state.turn.extraRollsAvailable > 0) {
                return state.copy(
                    turn = state.turn.copy(
                        phase = TurnPhase.AWAITING_ROLL,
                        message = "No legal move for the remaining value. Roll again.",
                    ),
                )
            }
            state = state.copy(turn = state.turn.copy(tokens = emptyList()))
            state = GameEvents.append(
                state,
                GameEventType.INFO,
                state.turn.playerId,
                "No legal move. Remaining values discarded.",
            )
        }
        if (state.turn.extraRollsAvailable > 0) {
            return state.copy(
                turn = state.turn.copy(phase = TurnPhase.AWAITING_ROLL, message = "Extra roll."),
            )
        }
        if (state.turn.pendingBonuses.isNotEmpty()) {
            val bonus = state.turn.pendingBonuses.first()
            val label = if (bonus.type == BonusType.HOME_EE) "Home-ee" else "Cut-tee"
            state = state.copy(
                turn = state.turn.copy(
                    pendingBonuses = state.turn.pendingBonuses.drop(1),
                    extraRollsAvailable = 1,
                    phase = TurnPhase.AWAITING_ROLL,
                    message = "$label bonus run!",
                ),
            )
            return GameEvents.append(state, GameEventType.BONUS_STARTED, state.turn.playerId, "$label bonus run!")
        }
        return passTurn(state)
    }
}
