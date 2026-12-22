package com.bihariludo.engine

import org.junit.Assert.assertTrue
import org.junit.Test

/** Trigger tests for the second batch of achievements. */
class AchievementBatchTest {
    /** Moves the active player's only token where it can be used, so no turn voids. */
    private fun playOne(state: GameState): GameState {
        val action = state.actions().first()
        return state.apply(action)
    }

    private fun nextTurn(state: GameState, playerId: Int = 0): GameState =
        state.copy(
            activePlayerId = playerId,
            turn = state.turn.copy(
                playerId = playerId,
                phase = TurnPhase.AWAITING_ROLL,
                tokens = emptyList(),
                consecutiveSixes = 0,
            ),
        )

    @Test
    fun hattrickOnThreeSameNumbers() {
        var state = newTestState().startTurn(0).withPieces(Placement(0, 0, 10))
        repeat(3) {
            state = state.roll(2)
            state = playOne(state)
            state = nextTurn(state)
        }
        assertTrue(Achievement.HATTRICK in state.player(0).achievements)
    }

    @Test
    fun zeroAfterFiveOnes() {
        var state = newTestState().startTurn(0).withPieces(Placement(0, 0, 10))
        repeat(5) {
            state = state.roll(1)
            state = playOne(state)
            state = nextTurn(state)
        }
        assertTrue(Achievement.ZERO in state.player(0).achievements)
    }

    @Test
    fun khelKhelMeinWhenEveryNumberWasRolled() {
        var state = newTestState().startTurn(0).withPieces(Placement(0, 0, 10))
        listOf(1, 2, 3, 4, 5).forEach { face ->
            state = state.roll(face)
            state = playOne(state)
            state = nextTurn(state)
        }
        // The sixth grants a chain, but the full set is already recorded.
        state = state.roll(6)
        assertTrue(Achievement.KHEL_KHEL_MEIN in state.player(0).achievements)
    }

    @Test
    fun swadesAndGharWapsi() {
        var state = newTestState().startTurn(0).withPieces(
            Placement(0, 0, 5),
            Placement(0, 1, 10),
            Placement(0, 2, 15),
            Placement(0, 3, 54),
        )
        state = state.roll(2)
        state = state.apply(state.actions().single { it.toProgress == BoardTopology.HOME_PROGRESS })
        assertTrue(Achievement.SWADES in state.player(0).achievements)

        state = state.startTurn(0).withPieces(Placement(0, 2, 55))
        state = state.roll(1)
        state = state.apply(state.actions().single { it.toProgress == BoardTopology.HOME_PROGRESS })
        assertTrue(Achievement.GHAR_WAPSI in state.player(0).achievements)
    }

    @Test
    fun ekVillainWhenTheLastGottiOfAnOpponentFalls() {
        val captureProgress = progressAtCell(
            PlayerColor.GREEN,
            (BoardTopology.startIndex(PlayerColor.RED) + 2) % BoardTopology.RING_SIZE,
        )
        var state = newTestState().startTurn(0).withPieces(
            Placement(0, 0, 0),
            Placement(1, 0, captureProgress),
        )
        // Three earlier losses for Green, so this cut is the fourth.
        state = state.copy(
            players = state.players.map {
                if (it.id == 1) it.copy(deaths = 3) else it
            },
        )
        state = state.roll(2)
        state = state.apply(state.actions().single { it.kind == LegalActionKind.MOVE })
        assertTrue(state.player(1).deaths >= 4)
        assertTrue(Achievement.EK_VILLAIN in state.player(0).achievements)
    }
}
