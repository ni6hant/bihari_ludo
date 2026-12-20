package com.ni6hant.bihari_ludo.debug

import com.ni6hant.bihari_ludo.dice.EntropySource
import com.ni6hant.bihari_ludo.dice.HiddenAssignmentFactory
import com.bihariludo.engine.BonusType
import com.bihariludo.engine.DiceProfile
import com.bihariludo.engine.BoardTopology
import com.bihariludo.engine.DiceToken
import com.bihariludo.engine.GameState
import com.bihariludo.engine.PendingBonus
import com.bihariludo.engine.PieceStatus
import com.bihariludo.engine.RuleSettings
import com.bihariludo.engine.TurnPhase
import com.bihariludo.engine.TurnState

/**
 * Pure debug-state transformations. The Android ViewModel owns the UI session
 * flags; this class owns the rule/board mutations and remains JVM-testable.
 */
class DebugGameSession(
    private val entropy: EntropySource,
) {
    data class Mutation(val state: GameState, val message: String)

    fun setActivePlayer(state: GameState, playerId: Int): Mutation {
        val player = state.players.first { it.id == playerId }
        val opening = !player.openingPrivilegeConsumed && player.pieces.all { it.status == PieceStatus.BASE }
        return Mutation(
            state.copy(
                activePlayerId = playerId,
                turn = TurnState(
                    playerId = playerId,
                    phase = TurnPhase.AWAITING_ROLL,
                    openingAttemptActive = opening,
                    openingAttemptsRemaining = if (opening) 3 else 0,
                    message = "${player.name}'s turn",
                ),
            ),
            "Active player: ${player.name}",
        )
    }

    fun nextPlayer(state: GameState): Mutation {
        val index = state.players.indexOfFirst { it.id == state.activePlayerId }
        return setActivePlayer(state, state.players[(index + 1) % state.players.size].id)
    }

    fun setPieceProgress(state: GameState, playerId: Int, pieceIndex: Int, progress: Int): Mutation {
        val actual = progress.coerceIn(-1, BoardTopology.HOME_PROGRESS)
        return Mutation(
            DebugGameOps.setPieceProgress(state, playerId, pieceIndex, actual),
            "Piece $pieceIndex of player $playerId set to ${progressLabel(actual)}",
        )
    }

    fun stepPiece(state: GameState, playerId: Int, pieceIndex: Int, delta: Int): Mutation {
        val piece = state.player(playerId).pieces.first { it.index == pieceIndex }
        val next = when {
            piece.progress < 0 && delta > 0 -> 0
            piece.progress < 0 -> -1
            else -> (piece.progress + delta).coerceIn(-1, BoardTopology.HOME_PROGRESS)
        }
        return setPieceProgress(state, playerId, pieceIndex, next)
    }

    fun updateSettings(state: GameState, transform: (RuleSettings) -> RuleSettings): Mutation {
        val settings = transform(state.settings)
        val assignment = when {
            settings.diceProfile != DiceProfile.HIDDEN_ADVANTAGE -> null
            state.hiddenAssignment != null -> state.hiddenAssignment
            else -> HiddenAssignmentFactory.create(
                state.players.map { it.id },
                DiceProfile.HIDDEN_ADVANTAGE,
                entropy,
            )
        }
        return Mutation(
            DebugGameOps.rebuildStacks(
                state.copy(
                    settings = settings,
                    hiddenAssignment = assignment,
                    turn = state.turn.copy(baseline = null, consecutiveSixes = 0),
                ),
            ),
            "Rule settings changed in debug mode.",
        )
    }

    fun addToken(state: GameState, face: Int): Mutation = Mutation(
        state.copy(
            turn = state.turn.copy(
                tokens = state.turn.tokens + DiceToken(state.turn.nextTokenId, face),
                nextTokenId = state.turn.nextTokenId + 1,
                phase = TurnPhase.AWAITING_ALLOCATION,
            ),
        ),
        "Added dice value $face.",
    )

    fun clearTokens(state: GameState): Mutation = Mutation(
        state.copy(turn = state.turn.copy(tokens = emptyList())),
        "Cleared dice values.",
    )

    fun grantExtraRoll(state: GameState): Mutation = Mutation(
        state.copy(turn = state.turn.copy(extraRollsAvailable = state.turn.extraRollsAvailable + 1)),
        "Granted an extra roll.",
    )

    fun queueBonus(state: GameState, type: BonusType): Mutation {
        val label = if (type == BonusType.HOME_EE) "Home-ee" else "Cut-tee"
        return Mutation(
            state.copy(
                turn = state.turn.copy(
                    pendingBonuses = state.turn.pendingBonuses + PendingBonus(
                        state.turn.nextBonusId,
                        type,
                        state.activePlayerId,
                    ),
                    nextBonusId = state.turn.nextBonusId + 1,
                ),
            ),
            "Queued a $label bonus.",
        )
    }

    fun clearFrozen(state: GameState): Mutation = Mutation(
        state.copy(turn = state.turn.copy(frozenPieceKeys = emptySet())),
        "Cleared frozen pieces.",
    )

    fun setOpeningAttempts(state: GameState, active: Boolean, attempts: Int): Mutation = Mutation(
        state.copy(
            players = state.players.map {
                if (it.id == state.activePlayerId) it.copy(openingPrivilegeConsumed = !active) else it
            },
            turn = state.turn.copy(
                openingAttemptActive = active,
                openingAttemptsRemaining = attempts.coerceIn(0, 3),
                phase = TurnPhase.AWAITING_ROLL,
            ),
        ),
        "Opening attempts: ${if (active) attempts else 0}.",
    )

    fun resetTurnPhase(state: GameState): Mutation = Mutation(
        state.copy(
            turn = state.turn.copy(
                phase = TurnPhase.AWAITING_ROLL,
                baseline = null,
                consecutiveSixes = 0,
            ),
        ),
        "Turn phase reset to roll.",
    )

    fun declareWinner(state: GameState, playerId: Int): Mutation {
        val winner = state.players.first { it.id == playerId }
        return Mutation(
            DebugGameOps.rebuildStacks(
                state.copy(
                    players = state.players.map { player ->
                        if (player.id != playerId) player
                        else player.copy(
                            pieces = player.pieces.map {
                                it.copy(status = PieceStatus.HOME, progress = BoardTopology.HOME_PROGRESS, stackId = null)
                            },
                        )
                    },
                    phase = com.bihariludo.engine.GamePhase.GAME_OVER,
                    winnerPlayerId = playerId,
                    turn = state.turn.copy(phase = TurnPhase.GAME_OVER, message = "${winner.name} wins!"),
                ),
            ),
            "Debug winner: ${winner.name}.",
        )
    }

    private fun progressLabel(progress: Int): String = when {
        progress < 0 -> "base"
        progress <= BoardTopology.LAST_RING_PROGRESS -> "track $progress"
        progress < BoardTopology.HOME_PROGRESS -> "home lane ${progress - BoardTopology.HOME_PATH_START + 1}"
        else -> "home"
    }
}
