package com.bihariludo.engine

import kotlin.random.Random
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class FullGameSimulationTest {
    @Test
    fun aCompleteLocalGameReachesAValidWinnerWithoutIllegalState() {
        val finalState = play(seed = 20261219)
        assertEquals(GamePhase.GAME_OVER, finalState.phase)
        assertNotNull(finalState.winnerPlayerId)
        val winner = finalState.player(finalState.winnerPlayerId!!)
        assertTrue(winner.pieces.all { it.status == PieceStatus.HOME })
        assertTrue(testEngine.validateState(finalState).isEmpty())
    }

    private fun play(seed: Int): GameState {
        val random = Random(seed)
        var state = newTestState(playerCount = 2, gameId = "sim-$seed")
        var steps = 0
        while (state.phase == GamePhase.PLAYING && steps < 80_000) {
            steps++
            val actions = testEngine.legalActions(state)
            if (state.turn.tokens.isNotEmpty() && actions.isNotEmpty()) {
                // Prefer real progress over repeatedly entering new pieces.
                val action = actions.maxWithOrNull(
                    compareBy<LegalAction>(
                        { if (it.kind == LegalActionKind.MOVE) 1 else 0 },
                        { it.toProgress },
                        { it.face },
                    ),
                ) ?: actions[random.nextInt(actions.size)]
                val transition = testEngine.applyAction(state, action)
                assertTrue("action should apply at step $steps", transition is Transition.Applied)
                state = (transition as Transition.Applied).state
                continue
            }
            val canRoll = state.turn.phase == TurnPhase.AWAITING_ROLL ||
                (state.turn.phase == TurnPhase.AWAITING_ALLOCATION && state.turn.extraRollsAvailable > 0)
            if (canRoll) {
                val transition = testEngine.roll(state, random.nextInt(1, 7))
                assertTrue("roll should apply at step $steps", transition is Transition.Applied)
                state = (transition as Transition.Applied).state
                continue
            }
            error("Stuck at step $steps: phase=${state.turn.phase}, tokens=${state.turn.tokens}, extra=${state.turn.extraRollsAvailable}")
        }
        assertTrue("simulation exceeded step budget", steps < 80_000)
        return state
    }
}
