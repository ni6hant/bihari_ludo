package com.ni6hant.bihari_ludo.ui

import com.bihariludo.engine.DiceProfile
import com.bihariludo.engine.DiceRollRecord
import com.bihariludo.engine.GameEngine
import com.bihariludo.engine.GamePhase
import com.bihariludo.engine.GameState
import com.bihariludo.engine.HiddenAssignment
import com.bihariludo.engine.HiddenRole
import com.bihariludo.engine.HiddenRoleEntry
import com.bihariludo.engine.NewGameConfig
import com.bihariludo.engine.PieceStatus
import com.bihariludo.engine.PlayerColor
import com.bihariludo.engine.PlayerConfig
import com.bihariludo.engine.RuleSettings
import com.bihariludo.engine.Transition
import com.bihariludo.engine.TurnPhase
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

class GameSummaryFactoryTest {
    @Test
    fun hiddenAssignmentIsIncludedOnlyInCompletedGameSummary() {
        val state = finishedHiddenGame()
        val summary = GameSummaryFactory.build(state)
        assertTrue(summary.hiddenProfileUsed)
        assertEquals(2, summary.hiddenDisclosure.size)
        assertEquals(HiddenRole.ADVANTAGED, summary.hiddenDisclosure.first { it.playerId == 0 }.role)
        assertEquals(HiddenRole.DISADVANTAGED, summary.hiddenDisclosure.first { it.playerId == 1 }.role)
        assertEquals(2, summary.totalRolls)
        assertEquals(1, summary.voidedRolls)
        assertEquals(1, summary.faceCounts[5])
    }

    @Test
    fun summaryFactoryRefusesToExposeHiddenDataBeforeGameOver() {
        val state = finishedHiddenGame().copy(
            phase = GamePhase.PLAYING,
            winnerPlayerId = null,
            turn = finishedHiddenGame().turn.copy(phase = TurnPhase.AWAITING_ROLL),
        )
        assertThrows(IllegalArgumentException::class.java) {
            GameSummaryFactory.build(state)
        }
    }

    private fun finishedHiddenGame(): GameState {
        val hidden = HiddenAssignment(
            listOf(
                HiddenRoleEntry(0, HiddenRole.ADVANTAGED),
                HiddenRoleEntry(1, HiddenRole.DISADVANTAGED),
            ),
        )
        val started = (GameEngine().newGame(
            NewGameConfig(
                gameId = "summary",
                createdAtEpochMillis = 1,
                players = listOf(
                    PlayerConfig("Red", PlayerColor.RED),
                    PlayerConfig("Blue", PlayerColor.BLUE),
                ),
                settings = RuleSettings(diceProfile = DiceProfile.HIDDEN_ADVANTAGE),
                hiddenAssignment = hidden,
            ),
        ) as Transition.Applied).state
        return started.copy(
            players = started.players.map { player ->
                player.copy(pieces = player.pieces.map { piece ->
                    piece.copy(status = PieceStatus.HOME, progress = 56, stackId = null)
                })
            },
            activePlayerId = 0,
            phase = GamePhase.GAME_OVER,
            winnerPlayerId = 0,
            turn = started.turn.copy(phase = TurnPhase.GAME_OVER),
            rollHistory = listOf(
                DiceRollRecord(1, 0, 6, DiceProfile.HIDDEN_ADVANTAGE, 0.5, 200, "a"),
                DiceRollRecord(2, 1, 3, DiceProfile.HIDDEN_ADVANTAGE, 0.5, 200, "b", voidedByThreeSixes = true),
            ),
        )
    }
}
