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
        // Skip players who already finished (ranked) and are waiting for the
        // remaining places to be decided.
        var next = players.first { it.id !in state.ranking }
        if (currentIndex >= 0) {
            for (offset in 1..players.size) {
                val candidate = players[(currentIndex + offset) % players.size]
                if (candidate.id !in state.ranking) {
                    next = candidate
                    break
                }
            }
        }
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

    /**
     * "Use every roll" option: a remaining value with no legal move ends the
     * turn's rolling. Earlier moves stand; unused values and extra rolls are
     * forfeited. Bonus runs already earned (Home-ee/Cut-tee) still settle,
     * because they are rewards, not unused rolls.
     */
    fun voidTurn(state: GameState): GameState {
        var current = state.copy(
            turn = state.turn.copy(
                tokens = emptyList(),
                extraRollsAvailable = 0,
                baseline = null,
            ),
        )
        current = GameEvents.append(
            current,
            GameEventType.INFO,
            state.turn.playerId,
            "An earned value cannot be used. The turn is null and void.",
        )
        if (current.turn.pendingBonuses.isNotEmpty()) return startNextBonus(current)
        return passTurn(current)
    }

    private fun startNextBonus(state: GameState): GameState {
        val bonus = state.turn.pendingBonuses.first()
        val label = if (bonus.type == BonusType.HOME_EE) "Home-ee" else "Cut-tee"
        val started = state.copy(
            turn = state.turn.copy(
                pendingBonuses = state.turn.pendingBonuses.drop(1),
                extraRollsAvailable = 1,
                phase = TurnPhase.AWAITING_ROLL,
                message = "$label bonus run!",
            ),
        )
        return GameEvents.append(started, GameEventType.BONUS_STARTED, state.turn.playerId, "$label bonus run!")
    }

    fun settleSequence(
        input: GameState,
        legalActions: (GameState) -> List<LegalAction>,
    ): GameState {
        if (input.phase == GamePhase.GAME_OVER) return input
        var state = input
        if (state.turn.tokens.isNotEmpty() && state.turn.consecutiveSixes > 0) {
            // Sixes must be rolled out first: allocation is locked until a
            // non-6 ends the chain (or the third six voids it).
            return state.copy(
                turn = state.turn.copy(
                    phase = TurnPhase.AWAITING_ROLL,
                    message = "Six! Roll again before using any value.",
                ),
            )
        }
        val actions = legalActions(state)
        if (state.turn.tokens.isNotEmpty()) {
            if (actions.isNotEmpty()) {
                return state.copy(turn = state.turn.copy(phase = TurnPhase.AWAITING_ALLOCATION))
            }
            if (state.settings.requireAllValuesUsed) {
                // Every earned value must be used; an unusable one voids the
                // whole turn, like three sixes (option ON by default).
                return voidTurn(state)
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
            return startNextBonus(state)
        }
        return passTurn(state)
    }
}
