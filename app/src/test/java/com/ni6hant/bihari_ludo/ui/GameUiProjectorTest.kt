package com.ni6hant.bihari_ludo.ui

import com.bihariludo.engine.GameEngine
import com.bihariludo.engine.GameState
import com.bihariludo.engine.NewGameConfig
import com.bihariludo.engine.PlayerColor
import com.bihariludo.engine.PlayerConfig
import com.bihariludo.engine.RuleSettings
import com.bihariludo.engine.Transition
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class GameUiProjectorTest {
    private val engine = GameEngine()
    private val projector = GameUiProjector(engine)

    @Test
    fun cannotRollWhileAnEarnedValueWaitsForAllocation() {
        val initial = newState()
        assertTrue(projector.canRoll(initial))

        val rolled = (engine.roll(initial, 6) as Transition.Applied).state
        // A 6 grants an extra roll, but it must be used on a gotti first.
        assertTrue(rolled.turn.extraRollsAvailable > 0)
        assertTrue(rolled.turn.tokens.isNotEmpty())
        assertFalse(projector.canRoll(rolled))
    }

    @Test
    fun canRollAgainOnceTheEarnedSixHasBeenUsed() {
        val initial = newState()
        val rolled = (engine.roll(initial, 6) as Transition.Applied).state
        val action = engine.legalActions(rolled).first()
        val used = (engine.applyAction(rolled, action) as Transition.Applied).state
        assertTrue(used.turn.tokens.isEmpty())
        assertTrue(projector.canRoll(used))
    }

    @Test
    fun cannotRollWhileAValueWaitsEvenWithoutExtraRoll() {
        val initial = newState()
        var state = (engine.roll(initial, 6) as Transition.Applied).state
        state = (engine.applyAction(state, engine.legalActions(state).first()) as Transition.Applied).state
        state = (engine.roll(state, 4) as Transition.Applied).state
        assertTrue(state.turn.tokens.isNotEmpty())
        assertFalse(projector.canRoll(state))
    }

    private fun newState(): GameState = (engine.newGame(
        NewGameConfig(
            gameId = "projector-test",
            createdAtEpochMillis = 1,
            players = listOf(
                PlayerConfig("Red", PlayerColor.RED),
                PlayerConfig("Yellow", PlayerColor.YELLOW),
            ),
            settings = RuleSettings(),
        ),
    ) as Transition.Applied).state
}
