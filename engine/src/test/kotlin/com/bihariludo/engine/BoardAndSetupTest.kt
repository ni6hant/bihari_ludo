package com.bihariludo.engine

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class BoardAndSetupTest {
    @Test
    fun boardUsesDocumentedStandardTopology() {
        assertEquals(52, BoardTopology.ring.size)
        assertEquals(52, BoardTopology.ring.distinct().size)
        assertEquals(
            listOf(PlayerColor.RED, PlayerColor.BLUE, PlayerColor.YELLOW, PlayerColor.GREEN),
            BoardTopology.turnOrder,
        )
        val starts = BoardTopology.turnOrder.map(BoardTopology::startIndex)
        assertEquals(listOf(12, 25, 38, 51), starts)
        starts.zipWithNext().forEach { (a, b) -> assertEquals(13, (b - a + 52) % 52) }
        assertEquals(
            listOf(4, 17, 30, 43),
            BoardTopology.turnOrder.map(BoardTopology::pakkiIndex),
        )
        assertEquals(8, BoardTopology.safeRingIndices.size)
        assertEquals(8, BoardTopology.safeRingIndices.distinct().size)
        PlayerColor.entries.forEach { color ->
            assertEquals(6, BoardTopology.homeLane(color).size)
            assertEquals(4, BoardTopology.baseSlots(color).size)
            assertTrue(BoardTopology.homeLane(color).none { it in BoardTopology.ring })
        }
    }

    @Test
    fun gamesStartForTwoThreeAndFourPlayers() {
        for (count in 2..4) {
            val state = newTestState(playerCount = count)
            assertEquals(count, state.players.size)
            assertEquals(count, state.players.map { it.color }.distinct().size)
            assertTrue(state.players.all { it.pieces.size == 4 })
            assertTrue(state.players.all { player -> player.pieces.all { it.status == PieceStatus.BASE } })
            assertTrue(state.turn.openingAttemptActive)
            assertEquals(3, state.turn.openingAttemptsRemaining)
            assertEquals(GamePhase.PLAYING, state.phase)
            assertTrue(testEngine.validateState(state).isEmpty())
        }
    }

    @Test
    fun invalidPlayerCountsAreRejected() {
        val engine = GameEngine()
        val one = engine.newGame(
            NewGameConfig("one", 0, listOf(PlayerConfig("A", PlayerColor.RED))),
        )
        assertTrue(one is Transition.Rejected)
        val five = engine.newGame(
            NewGameConfig(
                "five",
                0,
                PlayerColor.entries.map { PlayerConfig(it.name, it) } + PlayerConfig("E", PlayerColor.RED),
            ),
        )
        assertTrue(five is Transition.Rejected)
    }

    @Test
    fun duplicateColoursAreRejected() {
        val result = GameEngine().newGame(
            NewGameConfig(
                "duplicate",
                0,
                listOf(
                    PlayerConfig("A", PlayerColor.RED),
                    PlayerConfig("B", PlayerColor.RED),
                ),
            ),
        )
        assertTrue(result is Transition.Rejected)
    }

    @Test
    fun hiddenAssignmentIsRequiredOnlyForHiddenProfile() {
        val hidden = HiddenAssignment(
            listOf(
                HiddenRoleEntry(0, HiddenRole.ADVANTAGED),
                HiddenRoleEntry(1, HiddenRole.DISADVANTAGED),
            ),
        )
        val hiddenSettings = RuleSettings(diceProfile = DiceProfile.HIDDEN_ADVANTAGE)
        val missing = GameEngine().newGame(
            NewGameConfig("hidden", 0, listOf(PlayerConfig("A", PlayerColor.RED), PlayerConfig("B", PlayerColor.GREEN)), hiddenSettings),
        )
        assertTrue(missing is Transition.Rejected)

        val state = newTestState(hiddenSettings, playerCount = 2, hiddenAssignment = hidden)
        assertEquals(HiddenRole.ADVANTAGED, state.hiddenAssignment!!.roleFor(0))
        assertEquals(HiddenRole.DISADVANTAGED, state.hiddenAssignment!!.roleFor(1))

        val forbidden = GameEngine().newGame(
            NewGameConfig(
                "visible",
                0,
                listOf(PlayerConfig("A", PlayerColor.RED), PlayerConfig("B", PlayerColor.GREEN)),
                RuleSettings(diceProfile = DiceProfile.BALANCED),
                hidden,
            ),
        )
        assertTrue(forbidden is Transition.Rejected)
    }

    @Test
    fun newGamesReceiveIndependentState() {
        val a = newTestState(playerCount = 2, gameId = "fresh-a")
        val b = newTestState(playerCount = 2, gameId = "fresh-b")
        assertNotEquals(a, b)
        assertNotEquals(a.players[0].pieces[0], a.players[0].pieces[1])
    }
}
