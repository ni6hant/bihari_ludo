package com.bihariludo.engine

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AchievementsTest {
    @Test
    fun earlyBirdGoesToTheFirstGottiOut() {
        var state = newTestState().startTurn(0)
        state = state.roll(6)
        state = state.roll(1)
        state = state.apply(state.actions().first { it.kind == LegalActionKind.ENTER_BASE })
        assertTrue(Achievement.EARLY_BIRD in state.player(0).achievements)
    }

    @Test
    fun firstBloodGoesToTheFirstKiller() {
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
        assertTrue(Achievement.FIRST_BLOOD in state.player(0).achievements)
        assertFalse(Achievement.FIRST_BLOOD in state.player(1).achievements)
    }

    @Test
    fun firstHomieGoesToTheFirstHomeArrival() {
        var state = newTestState().startTurn(0).withPieces(Placement(0, 0, 55))
        state = state.roll(1)
        state = state.apply(state.actions().single())
        assertTrue(Achievement.FIRST_HOMIE in state.player(0).achievements)
    }

    @Test
    fun highRollerNeedsASixSixFiveSequence() {
        var state = newTestState().startTurn(0)
        state = state.roll(6)
        state = state.roll(6)
        state = state.roll(5)
        assertTrue(Achievement.HIGH_ROLLER in state.player(0).achievements)
    }

    @Test
    fun badLuckOnlyOnAOneDuringABonusRun() {
        // A one right after a six is a continue roll, not a bonus: no medal.
        var sixThenOne = newTestState().startTurn(0)
        sixThenOne = sixThenOne.roll(6)
        sixThenOne = sixThenOne.roll(1)
        assertFalse(Achievement.BAD_LUCK in sixThenOne.player(0).achievements)

        // A one on a Cut-tee bonus roll does earn it.
        val captureProgress = progressAtCell(
            PlayerColor.GREEN,
            (BoardTopology.startIndex(PlayerColor.RED) + 2) % BoardTopology.RING_SIZE,
        )
        var state = newTestState(RuleSettings(freezeKiller = false)).startTurn(0).withPieces(
            Placement(0, 0, 0),
            Placement(1, 0, captureProgress),
        )
        state = state.roll(2)
        state = state.apply(state.actions().single { it.kind == LegalActionKind.MOVE })
        assertTrue(state.turn.pendingBonuses.isEmpty())
        assertEquals(1, state.turn.extraRollsAvailable)
        state = state.roll(1)
        assertTrue(Achievement.BAD_LUCK in state.player(0).achievements)
    }

    @Test
    fun tripleTroubleSurvivesTheThreeSixesRollback() {
        var state = newTestState().startTurn(0)
        state = state.roll(6)
        state = state.roll(6)
        state = state.roll(6)
        assertTrue(Achievement.TRIPLE_TROUBLE in state.player(0).achievements)
        assertFalse(Achievement.SIX_ADDICT in state.player(0).achievements)
    }

    @Test
    fun savablePieceKeysListsGottisTheActivePlayerCouldCut() {
        val captureProgress = progressAtCell(
            PlayerColor.GREEN,
            (BoardTopology.startIndex(PlayerColor.RED) + 2) % BoardTopology.RING_SIZE,
        )
        var state = newTestState().startTurn(0).withPieces(
            Placement(0, 0, 0),
            Placement(1, 0, captureProgress),
        )
        state = state.roll(2)
        assertEquals(setOf(PieceKey(1, 0)), testEngine.savablePieceKeys(state))
    }

    @Test
    fun savedWhenACaptureIsSkipped() {
        val captureProgress = progressAtCell(
            PlayerColor.GREEN,
            (BoardTopology.startIndex(PlayerColor.RED) + 2) % BoardTopology.RING_SIZE,
        )
        var state = newTestState().startTurn(0).withPieces(
            Placement(0, 0, 0),
            Placement(0, 1, 10),
            Placement(1, 0, captureProgress),
        )
        state = state.roll(2)
        // A capture was available on gotti 0 but gotti 1 was moved instead.
        state = state.apply(state.actions().single { PieceKey(0, 1) in it.targetPieceKeys })
        assertTrue(Achievement.SAVED in state.player(1).achievements)
    }
}
