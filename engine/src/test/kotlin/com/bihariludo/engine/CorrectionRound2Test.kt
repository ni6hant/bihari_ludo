package com.bihariludo.engine

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Regressions for the second correction round: opening rolls only until the
 * first gotti ever leaves, Home-ee surviving the six-continue roll, exact
 * home entry using all queued values, and single Cut-tee for stack kills.
 */
class CorrectionRound2Test {

    @Test
    fun homeWithSixThenUsableTwoKeepsHomeEeBonusRoll() {
        var state = newTestState().startTurn(0).withPieces(
            Placement(0, 0, 50),
            Placement(0, 1, 10),
        )
        state = state.roll(6)
        state = state.roll(2)
        state = state.apply(
            state.actions().single {
                it.face == 6 && it.kind == LegalActionKind.MOVE &&
                    it.targetPieceKeys.contains(PieceKey(0, 0))
            },
        )
        assertEquals(PieceStatus.HOME, state.playerPiece(0, 0).status)
        assertEquals(0, state.activePlayerId)
        // Home-ee is queued while the rolled 2 can still be used.
        assertEquals(1, state.turn.pendingBonuses.size)

        state = state.apply(
            state.actions().single {
                it.face == 2 && it.kind == LegalActionKind.MOVE &&
                    it.targetPieceKeys.contains(PieceKey(0, 1))
            },
        )
        assertEquals(12, state.playerPiece(0, 1).progress)
        // The Home-ee bonus roll must still be granted after the 2 is spent.
        assertEquals(0, state.activePlayerId)
        assertEquals(TurnPhase.AWAITING_ROLL, state.turn.phase)
        assertTrue(state.turn.pendingBonuses.isEmpty())
        assertEquals(1, state.turn.extraRollsAvailable)
        assertTrue(state.turn.message.contains("Home-ee"))
    }

    @Test
    fun homeWithSixWhileTwoStillQueuedKeepsBonusAfterTwoIsSpent() {
        var state = newTestState().startTurn(0).withPieces(
            Placement(0, 0, 50),
            Placement(0, 1, 10),
        )
        state = state.roll(6)
        state = state.roll(2)
        assertEquals(listOf(6, 2), state.turn.tokens.map { it.face })

        state = state.apply(
            state.actions().single {
                it.face == 6 && it.kind == LegalActionKind.MOVE &&
                    it.targetPieceKeys.contains(PieceKey(0, 0))
            },
        )
        assertEquals(PieceStatus.HOME, state.playerPiece(0, 0).status)
        state = state.apply(
            state.actions().single {
                it.face == 2 && it.kind == LegalActionKind.MOVE &&
                    it.targetPieceKeys.contains(PieceKey(0, 1))
            },
        )
        assertEquals(0, state.activePlayerId)
        assertEquals(1, state.turn.extraRollsAvailable)
        assertTrue(state.turn.message.contains("Home-ee"))
    }

    @Test
    fun exactHomeNeedsExactlyThreeAndRemainingSixCanStillEnter() {
        // Piece is three squares from home (progress 53). A 6 alone overshoots
        // and is not legal for it; the exact 3 takes it home, and the queued
        // 6 remains spendable to bring another gotti out.
        var state = newTestState().startTurn(0).withPieces(Placement(0, 0, 53))
        state = state.roll(6)
        state = state.roll(3)
        assertTrue(
            state.actions().none {
                it.face == 6 && it.kind == LegalActionKind.MOVE &&
                    it.targetPieceKeys.contains(PieceKey(0, 0))
            },
        )
        // Exactly 3 is required from here: a 4 would overshoot.
        assertTrue(
            state.actions().none {
                it.face == 4 && it.kind == LegalActionKind.MOVE &&
                    it.targetPieceKeys.contains(PieceKey(0, 0))
            },
        )
        assertTrue(
            state.actions().any {
                it.face == 3 && it.kind == LegalActionKind.MOVE &&
                    it.targetPieceKeys.contains(PieceKey(0, 0))
            },
        )
        state = state.apply(
            state.actions().single {
                it.face == 3 && it.kind == LegalActionKind.MOVE &&
                    it.targetPieceKeys.contains(PieceKey(0, 0))
            },
        )
        assertEquals(PieceStatus.HOME, state.playerPiece(0, 0).status)
        assertEquals(listOf(6), state.turn.tokens.map { it.face })
        state = state.apply(state.actions().single { it.face == 6 })
        assertEquals(PieceStatus.TRACK, state.playerPiece(0, 1).status)
        assertEquals(0, state.playerPiece(0, 1).progress)
    }

    @Test
    fun allQueuedValuesCanCarryOnePieceExactlyHome() {
        // Nine squares from home with values 6 and 3: both must be usable on
        // the same gotti, in either order, landing exactly on home (56).
        var state = newTestState().startTurn(0).withPieces(Placement(0, 0, 47))
        state = state.roll(6)
        state = state.roll(3)
        state = state.apply(
            state.actions().single {
                it.face == 3 && it.kind == LegalActionKind.MOVE &&
                    it.targetPieceKeys.contains(PieceKey(0, 0))
            },
        )
        assertEquals(50, state.playerPiece(0, 0).progress)
        state = state.apply(
            state.actions().single {
                it.face == 6 && it.kind == LegalActionKind.MOVE &&
                    it.targetPieceKeys.contains(PieceKey(0, 0))
            },
        )
        assertEquals(PieceStatus.HOME, state.playerPiece(0, 0).status)
        assertEquals(BoardTopology.HOME_PROGRESS, state.playerPiece(0, 0).progress)
    }

    @Test
    fun overshootNeverEntersHome() {
        var state = newTestState().startTurn(0).withPieces(Placement(0, 0, 54))
        state = state.roll(4)
        assertTrue(
            state.actions().none {
                it.kind == LegalActionKind.MOVE && it.targetPieceKeys.contains(PieceKey(0, 0))
            },
        )
        assertEquals(PieceStatus.HOME_PATH, state.playerPiece(0, 0).status)
        assertEquals(54, state.playerPiece(0, 0).progress)
    }

    @Test
    fun eliminatedBackToBaseGetsOnlyOneRollNotOpeningThree() {
        // Simulate a player who already brought a gotti out (opening spent)
        // and then had every gotti eliminated back to base.
        var state = newTestState().startTurn(0).withPieces(Placement(0, 0, 20))
        state = state.copy(
            players = state.players.map { player ->
                if (player.id == 0) {
                    player.copy(pieces = player.pieces.map {
                        it.copy(status = PieceStatus.BASE, progress = -1, stackId = null)
                    })
                } else player
            },
        )
        assertFalse(ThreeIndividualOpeningAttempts.isEligible(state.player(0)))
        state = state.roll(2)
        // One normal roll only: no legal move from base, turn passes on.
        assertEquals(1, state.activePlayerId)
        assertFalse(state.turn.openingAttemptActive)
    }

    @Test
    fun tripleAndQuadStackKillsAlsoEarnExactlyOneCutTee() {
        // Triple attacker (progress 20, rolls 6 -> moves 2) stamps a triple.
        val captureCell = (BoardTopology.startIndex(PlayerColor.RED) + 22) % BoardTopology.RING_SIZE
        val greenProgress = progressAtCell(PlayerColor.GREEN, captureCell)
        var triple = newTestState(RuleSettings(freezeKiller = false)).startTurn(0).withPieces(
            Placement(0, 0, 20),
            Placement(0, 1, 20),
            Placement(0, 2, 20),
            Placement(1, 0, greenProgress),
            Placement(1, 1, greenProgress),
            Placement(1, 2, greenProgress),
        )
        triple = triple.roll(6)
        triple = triple.roll(3) // chain ends; the triple can still use the 3
        triple = triple.apply(
            triple.actions().single { it.kind == LegalActionKind.MOVE && it.face == 6 },
        )
        assertTrue(triple.player(1).pieces.take(3).all { it.status == PieceStatus.BASE })
        triple = triple.apply(
            triple.actions().single { it.kind == LegalActionKind.MOVE && it.face == 3 },
        )
        // Exactly one Cut-tee run, started once the values were spent.
        assertTrue(triple.turn.pendingBonuses.isEmpty())
        assertEquals(1, triple.turn.extraRollsAvailable)
        assertTrue(triple.turn.message.contains("Cut-tee"))

        // Quadruple attacker (progress 19, rolls 4 -> moves 1) stamps a quad one ahead.
        val quadCell = (BoardTopology.startIndex(PlayerColor.RED) + 20) % BoardTopology.RING_SIZE
        val quadGreenProgress = progressAtCell(PlayerColor.GREEN, quadCell)
        var quad = newTestState(RuleSettings(freezeKiller = false)).startTurn(0).withPieces(
            Placement(0, 0, 19),
            Placement(0, 1, 19),
            Placement(0, 2, 19),
            Placement(0, 3, 19),
            Placement(1, 0, quadGreenProgress),
            Placement(1, 1, quadGreenProgress),
            Placement(1, 2, quadGreenProgress),
            Placement(1, 3, quadGreenProgress),
        )
        quad = quad.roll(4)
        quad = quad.apply(quad.actions().single { it.kind == LegalActionKind.MOVE })
        assertTrue(quad.player(1).pieces.all { it.status == PieceStatus.BASE })
        assertTrue(quad.turn.pendingBonuses.isEmpty())
        assertEquals(1, quad.turn.extraRollsAvailable)
    }
}
