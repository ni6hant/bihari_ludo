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
    fun savedAlsoTriggersOnCornerSquares() {
        // Blue (player 3 in the test setup) is one step behind the corner
        // square ring[18]; Green (player 1) stands on it. Yellow is present
        // too. Blue rolls 1 and moves another gotti instead of capturing.
        val cornerCell = 18
        val blueStart = BoardTopology.startIndex(PlayerColor.BLUE)
        val blueBehind = (cornerCell - 1 - blueStart + BoardTopology.RING_SIZE) % BoardTopology.RING_SIZE
        val greenProgress = progressAtCell(PlayerColor.GREEN, cornerCell)
        var state = newTestState().startTurn(3).withPieces(
            Placement(3, 0, blueBehind),
            Placement(3, 1, 10),
            Placement(1, 0, greenProgress),
        )
        state = state.roll(1)
        assertEquals(setOf(PieceKey(1, 0)), testEngine.savablePieceKeys(state))
        state = state.apply(
            state.actions().single { PieceKey(3, 1) in it.targetPieceKeys },
        )
        assertTrue(Achievement.SAVED in state.player(1).achievements)
    }

    @Test
    fun lowerFormationCannotCutAHigherStack() {
        val cell = (BoardTopology.startIndex(PlayerColor.RED) + 22) % BoardTopology.RING_SIZE
        val greenProgress = progressAtCell(PlayerColor.GREEN, cell)
        // A single Red gotti can only coexist with a Green double, not cut it.
        var single = newTestState().startTurn(0).withPieces(
            Placement(0, 0, 20),
            Placement(1, 0, greenProgress),
            Placement(1, 1, greenProgress),
        )
        single = single.roll(2)
        assertTrue(
            "single must not threaten a double: ${testEngine.savablePieceKeys(single)}",
            testEngine.savablePieceKeys(single).isEmpty(),
        )

        // A Red double of equal rank can cut it.
        var double = newTestState().startTurn(0).withPieces(
            Placement(0, 0, 20),
            Placement(0, 1, 20),
            Placement(1, 0, greenProgress),
            Placement(1, 1, greenProgress),
        )
        double = double.roll(4) // double moves 2
        assertEquals(setOf(PieceKey(1, 0), PieceKey(1, 1)), testEngine.savablePieceKeys(double))
    }

    @Test
    fun sparedGottiGetsThankYouWhenAnotherGottiWasCaptured() {
        // Blue at 10 can cut Green with a 6 (to 16) or Yellow with a 2 (to
        // 12). Blue takes the 2, so Green survives and deserves Saved.
        var state = newTestState().startTurn(3).withPieces(
            Placement(3, 0, 10),
            Placement(1, 0, progressAtCell(PlayerColor.GREEN, 42)),
            Placement(2, 0, progressAtCell(PlayerColor.YELLOW, 38)),
        )
        state = state.roll(6)
        state = state.roll(2)
        assertEquals(setOf(PieceKey(1, 0), PieceKey(2, 0)), testEngine.savablePieceKeys(state))
        state = state.apply(
            state.actions().single { it.face == 2 && it.toProgress == 12 },
        )
        assertEquals(PieceStatus.BASE, state.playerPiece(2, 0).status)
        // The spared gotti was not cut, but the player did cut one: Thank You.
        assertTrue(Achievement.THANK_YOU in state.player(1).achievements)
        assertFalse(Achievement.SAVED in state.player(1).achievements)
    }
    @Test
    fun eliminatedGottiDoesNotGetSaved() {
        // Red captures Green's gotti: Green must not be "saved" - he lost it.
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
        assertEquals(PieceStatus.BASE, state.playerPiece(1, 0).status)
        assertFalse(Achievement.SAVED in state.player(1).achievements)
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
