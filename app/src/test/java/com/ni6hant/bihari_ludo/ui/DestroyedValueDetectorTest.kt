package com.ni6hant.bihari_ludo.ui

import com.bihariludo.engine.DiceRollRecord
import com.bihariludo.engine.DiceToken
import com.bihariludo.engine.DiceProfile
import com.bihariludo.engine.GameEngine
import com.bihariludo.engine.NewGameConfig
import com.bihariludo.engine.PlayerColor
import com.bihariludo.engine.PlayerConfig
import com.bihariludo.engine.Transition
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class DestroyedValueDetectorTest {
    private val base = (GameEngine().newGame(
        NewGameConfig(
            gameId = "destroyed",
            createdAtEpochMillis = 1,
            players = listOf(
                PlayerConfig("Red", PlayerColor.RED),
                PlayerConfig("Blue", PlayerColor.BLUE),
            ),
        ),
    ) as Transition.Applied).state

    @Test
    fun reportsUnusedValuesLostAfterAnAction() {
        val before = base.copy(turn = base.turn.copy(tokens = listOf(DiceToken(1, 6), DiceToken(2, 5))))
        val after = base.copy(turn = base.turn.copy(tokens = listOf(DiceToken(1, 6))))
        val result = DestroyedValueDetector.detect(before, after)
        assertEquals(DestroyedDiceValues(0, listOf(5)), result)
    }

    @Test
    fun usedValueIsNotReportedAsDestroyed() {
        val before = base.copy(turn = base.turn.copy(tokens = listOf(DiceToken(1, 6))))
        val after = base.copy(turn = base.turn.copy(tokens = emptyList()))
        assertNull(DestroyedValueDetector.detect(before, after, usedTokenId = 1))
    }

    @Test
    fun threeSixRollbackTakesPrecedence() {
        val before = base.copy(turn = base.turn.copy(tokens = listOf(DiceToken(1, 5))))
        val after = base.copy(
            rollHistory = listOf(
                DiceRollRecord(1, 0, 6, DiceProfile.BALANCED, 0.5, 100, "a", true),
                DiceRollRecord(2, 0, 6, DiceProfile.BALANCED, 0.5, 100, "b", true),
                DiceRollRecord(3, 0, 6, DiceProfile.BALANCED, 0.5, 100, "c", true),
            ),
            turn = base.turn.copy(tokens = emptyList()),
        )
        assertEquals(DestroyedDiceValues(0, listOf(6, 6, 6)), DestroyedValueDetector.detect(before, after))
    }
}
