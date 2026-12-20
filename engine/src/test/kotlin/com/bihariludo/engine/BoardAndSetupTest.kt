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
        assertEquals(listOf(39, 26, 13, 0), starts)
        assertEquals(setOf(0, 13, 26, 39), starts.toSet())
        assertEquals(
            listOf(47, 34, 21, 8),
            BoardTopology.turnOrder.map(BoardTopology::pakkiIndex),
        )
        assertEquals(8, BoardTopology.safeRingIndices.size)
        assertEquals(8, BoardTopology.safeRingIndices.distinct().size)
        PlayerColor.entries.forEach { color ->
            assertEquals(5, BoardTopology.homeLane(color).size)
            assertEquals(4, BoardTopology.baseSlots(color).size)
            assertTrue(BoardTopology.homeLane(color).none { it in BoardTopology.ring })
        }
    }

    @Test
    fun cornerTurnArrowsSitBesideEachBaseAndHomeTurnIsAtTheArmTip() {
        // Each base has exactly one diagonal ring turn next to it, and the
        // arrow points clockwise from ring[index] to ring[index + 1].
        val expected = mapOf(
            PlayerColor.GREEN to 4,
            PlayerColor.YELLOW to 17,
            PlayerColor.BLUE to 30,
            PlayerColor.RED to 43,
        )
        expected.forEach { (color, index) ->
            assertEquals(color.name, index, BoardTopology.cornerTurnIndex(color))
            val before = BoardTopology.ring[index]
            val after = BoardTopology.ring[(index + 1) % BoardTopology.RING_SIZE]
            assertTrue(before.row != after.row && before.col != after.col)
        }
        // The turn-in arrow at the arm tip leads directly into the home lane.
        PlayerColor.entries.forEach { color ->
            val tipIndex = (BoardTopology.startIndex(color) + BoardTopology.LAST_RING_PROGRESS) %
                BoardTopology.RING_SIZE
            val tip = BoardTopology.ring[tipIndex]
            val lane = BoardTopology.homeLane(color).first()
            val manhattan = kotlin.math.abs(tip.row - lane.row) + kotlin.math.abs(tip.col - lane.col)
            assertEquals(color.name, 1, manhattan)
        }
    }

    @Test
    fun everyColourUsesTheSameSeatBlueprint() {
        assertEquals(BoardTopology.turnOrder.toSet(), BoardTopology.seats.map { it.color }.toSet())
        BoardTopology.seats.forEach { seat ->
            // Every colour has the same lane length and the lane starts next
            // to its arm-tip ring square.
            assertEquals(5, seat.homeLane.size)
            val tip = BoardTopology.ring[seat.homeEntryRingIndex]
            val entrance = seat.homeLane.first()
            assertEquals(
                1,
                kotlin.math.abs(tip.row - entrance.row) + kotlin.math.abs(tip.col - entrance.col),
            )
            // Spawn is 50 ring cells before the tip on the clockwise ring.
            assertEquals(
                tip,
                BoardTopology.ring[(seat.startIndex + BoardTopology.LAST_RING_PROGRESS) % BoardTopology.RING_SIZE],
            )
            // The home marker sits inside the centre square.
            assertTrue(seat.homeMarker.row in 6..8 && seat.homeMarker.col in 6..8)
            // Yard slots stay inside that colour's 6x6 base.
            BoardTopology.baseSlots(seat.color).forEach { slot ->
                assertTrue(slot.row in seat.baseOrigin.row..seat.baseOrigin.row + 5)
                assertTrue(slot.col in seat.baseOrigin.col..seat.baseOrigin.col + 5)
            }
        }
        // Starts are evenly spaced around the ring.
        assertEquals(listOf(0, 13, 26, 39), BoardTopology.seats.map { it.startIndex }.sorted())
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
