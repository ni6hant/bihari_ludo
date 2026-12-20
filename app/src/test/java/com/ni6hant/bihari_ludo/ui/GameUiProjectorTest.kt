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
    fun canKeepRollingWhileASixSequenceHasExtraRolls() {
        val initial = newState()
        assertTrue(projector.canRoll(initial))

        val rolled = (engine.roll(initial, 6) as Transition.Applied).state
        // The six grants an extra roll, and values may be accumulated first:
        // the player can either allocate the 6 or roll again.
        assertTrue(rolled.turn.extraRollsAvailable > 0)
        assertTrue(rolled.turn.tokens.isNotEmpty())
        assertTrue(projector.canRoll(rolled))
    }

    @Test
    fun cannotRollWhileAValueWaitsWithoutExtraRoll() {
        val initial = newState()
        var state = (engine.roll(initial, 6) as Transition.Applied).state
        state = (engine.roll(state, 1) as Transition.Applied).state
        state = (engine.applyAction(state, engine.legalActions(state).first { it.face == 6 }) as Transition.Applied).state
        // The remaining 1 is usable by the entered gotti and no extra roll is left.
        assertTrue(state.turn.tokens.isNotEmpty())
        assertTrue(state.turn.extraRollsAvailable == 0)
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
