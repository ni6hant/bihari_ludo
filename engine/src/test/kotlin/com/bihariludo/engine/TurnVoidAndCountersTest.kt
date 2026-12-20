package com.bihariludo.engine

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Regressions for the fourth correction round: the "use every roll" option,
 * kill/death counters, locked home gottis, and roll-then-allocate sequences.
 */
class TurnVoidAndCountersTest {

    private fun stateWithTokens(state: GameState, vararg faces: Int, extraRolls: Int = 0): GameState =
        state.copy(
            turn = state.turn.copy(
                tokens = faces.mapIndexed { index, face -> DiceToken(index + 1, face) },
                nextTokenId = faces.size + 1,
                extraRollsAvailable = extraRolls,
                phase = TurnPhase.AWAITING_ALLOCATION,
                openingAttemptActive = false,
                openingAttemptsRemaining = 0,
            ),
        )

    @Test
    fun unusedValueForfeitsTurnWhenOptionIsOnButKeepsEarlierMoves() {
        var state = newTestState().startTurn(0).withPieces(Placement(0, 0, 55))
        state = stateWithTokens(state, 1, 2, extraRolls = 1)
        state = state.apply(state.actions().single { it.face == 1 && it.toProgress == 56 })
        assertEquals(PieceStatus.HOME, state.playerPiece(0, 0).status)

        // The 2 cannot be used (overshoot): the turn's rolling is forfeited,
        // but the home arrival stands and its Home-ee bonus still runs.
        assertEquals(0, state.activePlayerId)
        assertEquals(1, state.turn.extraRollsAvailable)
        assertTrue(state.turn.pendingBonuses.isEmpty())
        assertTrue(state.turn.message.contains("Home-ee"))
        assertEquals(PieceStatus.HOME, state.playerPiece(0, 0).status)
        assertTrue(state.events.any { it.message.contains("null and void") })

        // Once the bonus roll is also unusable, the turn finally passes.
        state = state.roll(1)
        assertEquals(1, state.activePlayerId)
        assertEquals(PieceStatus.HOME, state.playerPiece(0, 0).status)
    }

    @Test
    fun optionOffDiscardsUnusedValueAndKeepsExtraRoll() {
        val settings = RuleSettings(requireAllValuesUsed = false)
        var state = newTestState(settings).startTurn(0).withPieces(Placement(0, 0, 55))
        state = stateWithTokens(state, 1, 2, extraRolls = 1)
        state = state.apply(state.actions().single { it.face == 1 && it.toProgress == 56 })
        // Option OFF: the dead 2 stays while the extra roll can still be taken.
        assertEquals(0, state.activePlayerId)
        assertEquals(TurnPhase.AWAITING_ROLL, state.turn.phase)
        assertEquals(listOf(2), state.turn.tokens.map { it.face })
    }

    @Test
    fun optionOnForfeitsWhenTheOnlyGottiCannotUseTheValue() {
        // One gotti at 54 and every other gotti home; a 6 overshoots. With the
        // option ON the turn is forfeited instead of taking the extra six roll.
        fun onlyOneGotti(): GameState =
            newTestState().startTurn(0).withPieces(
                Placement(0, 0, 54),
                Placement(0, 1, 56),
                Placement(0, 2, 56),
                Placement(0, 3, 56),
            )
        val on = onlyOneGotti().roll(6)
        assertEquals(1, on.activePlayerId)

        val offState = newTestState(RuleSettings(requireAllValuesUsed = false)).startTurn(0)
            .withPieces(
                Placement(0, 0, 54),
                Placement(0, 1, 56),
                Placement(0, 2, 56),
                Placement(0, 3, 56),
            )
        val off = offState.roll(6)
        assertEquals(0, off.activePlayerId)
        assertEquals(TurnPhase.AWAITING_ROLL, off.turn.phase)
    }

    @Test
    fun killsAndDeathsCountersTrackEliminations() {
        val captureProgress = progressAtCell(
            PlayerColor.GREEN,
            (BoardTopology.startIndex(PlayerColor.RED) + 2) % BoardTopology.RING_SIZE,
        )
        var state = newTestState().startTurn(0).withPieces(
            Placement(0, 0, 0),
            Placement(1, 0, captureProgress),
        )
        state = state.roll(2)
        state = state.apply(state.actions().single { it.kind == LegalActionKind.MOVE })
        assertEquals(1, state.player(0).kills)
        assertEquals(0, state.player(0).deaths)
        assertEquals(1, state.player(1).deaths)
        assertEquals(0, state.player(1).kills)
    }

    @Test
    fun stackStampCountsEveryEliminatedGotti() {
        val captureCell = (BoardTopology.startIndex(PlayerColor.RED) + 22) % BoardTopology.RING_SIZE
        val greenProgress = progressAtCell(PlayerColor.GREEN, captureCell)
        var state = newTestState(RuleSettings(freezeKiller = false)).startTurn(0).withPieces(
            Placement(0, 0, 20),
            Placement(0, 1, 20),
            Placement(1, 0, greenProgress),
            Placement(1, 1, greenProgress),
        )
        state = state.roll(4)
        state = state.apply(state.actions().single { it.kind == LegalActionKind.MOVE })
        assertEquals(2, state.player(0).kills)
        assertEquals(2, state.player(1).deaths)
    }

    @Test
    fun homeGottiIsNeverATargetAgain() {
        var state = newTestState().startTurn(0).withPieces(Placement(0, 0, 55))
        state = stateWithTokens(state, 1)
        state = state.apply(state.actions().single())
        assertEquals(PieceStatus.HOME, state.playerPiece(0, 0).status)
        state = stateWithTokens(state, 1)
        assertFalse(
            state.actions().any { it.kind == LegalActionKind.MOVE && PieceKey(0, 0) in it.targetPieceKeys },
        )
    }

    @Test
    fun valuesAccumulateBeforeAllocation() {
        // Roll 6 (extra), roll 6, roll 4: all three values wait together and
        // can be allocated in any order, including the 4 before the sixes.
        var state = newTestState().startTurn(0).withPieces(Placement(0, 0, 10))
        state = state.roll(6)
        state = state.roll(6)
        state = state.roll(4)
        assertEquals(listOf(6, 6, 4), state.turn.tokens.map { it.face })
        val four = state.actions().single {
            it.face == 4 && it.kind == LegalActionKind.MOVE && it.targetPieceKeys.contains(PieceKey(0, 0))
        }
        assertEquals(14, four.toProgress)
        state = state.apply(four)
        assertEquals(14, state.playerPiece(0, 0).progress)
    }

    @Test
    fun threeSixesAfterAccumulationVoidsWithoutMoves() {
        var state = newTestState().startTurn(0).withPieces(Placement(0, 0, 10))
        state = state.roll(6)
        state = state.roll(6)
        state = state.roll(6)
        // No moves happened between the sixes, so nothing needed reverting.
        assertEquals(10, state.playerPiece(0, 0).progress)
        assertEquals(1, state.activePlayerId)
        assertTrue(state.rollHistory.all { it.voidedByThreeSixes })
        assertNull(state.turn.baseline)
    }
}
