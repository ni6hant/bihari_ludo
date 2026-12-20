package com.ni6hant.bihari_ludo.ui

import com.bihariludo.engine.GameEngine
import com.bihariludo.engine.GamePhase
import com.bihariludo.engine.GameState
import com.bihariludo.engine.LegalAction
import com.bihariludo.engine.TurnPhase

/** Immutable projection of authoritative state for rendering and interaction. */
data class GameProjection(
    val playerSafeState: GameState,
    val legalActions: List<LegalAction>,
    val canRoll: Boolean,
    val summary: GameSummary?,
)

/**
 * The single UI-boundary mapper. It strips the Hidden Advantage assignment and
 * derives all display-only facts from the engine rather than from composables.
 */
class GameUiProjector(
    private val engine: GameEngine,
) {
    fun project(state: GameState): GameProjection = GameProjection(
        playerSafeState = state.copy(hiddenAssignment = null),
        legalActions = engine.legalActions(state),
        canRoll = canRoll(state),
        summary = if (state.phase == GamePhase.GAME_OVER) GameSummaryFactory.build(state) else null,
    )

    /**
     * A roll is allowed when the turn awaits a roll, or while extra rolls
     * remain so a six sequence can accumulate values (6, 6, 4) that are then
     * allocated in any order. Bonus rolls still wait for pending values.
     */
    fun canRoll(state: GameState): Boolean =
        state.phase == GamePhase.PLAYING &&
            (state.turn.phase == TurnPhase.AWAITING_ROLL ||
                (state.turn.phase == TurnPhase.AWAITING_ALLOCATION &&
                    state.turn.extraRollsAvailable > 0))
}
