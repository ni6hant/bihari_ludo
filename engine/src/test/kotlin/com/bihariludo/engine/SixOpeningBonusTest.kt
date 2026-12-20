package com.bihariludo.engine

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SixOpeningBonusTest {
    @Test
    fun threeConsecutiveSixesRollBackMovementAndForfeitTurn() {
        var state = newTestState()
        state = state.roll(6)
        assertTrue(state.player(0).openingPrivilegeConsumed)
        state = state.apply(state.actions().first { it.kind == LegalActionKind.ENTER_BASE })
        state = state.roll(6)
        state = state.apply(
            state.actions().first { it.kind == LegalActionKind.MOVE && it.targetPieceKeys.contains(PieceKey(0, 0)) },
        )
        assertTrue(state.player(0).pieces.any { it.progress > 0 })
        state = state.roll(6)

        assertEquals(1, state.activePlayerId)
        assertTrue(state.player(0).pieces.all { it.status == PieceStatus.BASE })
        assertTrue(state.player(0).openingPrivilegeConsumed)
        assertTrue(state.turn.tokens.isEmpty())
        assertNull(state.turn.baseline)
        assertEquals(0, state.turn.consecutiveSixes)
        assertEquals(3, state.rollHistory.size)
        assertTrue(state.rollHistory.all { it.voidedByThreeSixes })
    }

    @Test
    fun threeSixesRollsBackCaptureAndCancelsCutTeeBonus() {
        val settings = RuleSettings(freezeKiller = false)
        val captureCell = (BoardTopology.startIndex(PlayerColor.RED) + 6) % BoardTopology.RING_SIZE
        var state = newTestState(settings).startTurn(0).withPieces(
            Placement(0, 0, 0),
            Placement(1, 0, progressAtCell(PlayerColor.GREEN, captureCell)),
        )
        state = state.roll(6)
        state = state.apply(state.actions().first { it.kind == LegalActionKind.MOVE })
        assertEquals(PieceStatus.BASE, state.playerPiece(1, 0).status)

        state = state.roll(6)
        state = state.apply(
            state.actions().first { it.kind == LegalActionKind.MOVE && it.targetPieceKeys.contains(PieceKey(0, 0)) },
        )
        state = state.roll(6)

        assertEquals(progressAtCell(PlayerColor.GREEN, captureCell), state.playerPiece(1, 0).progress)
        assertEquals(0, state.playerPiece(0, 0).progress)
        assertTrue(state.turn.pendingBonuses.isEmpty())
        assertEquals(1, state.activePlayerId)
    }

    @Test
    fun nonSixBreaksSixStreakAndBaseline() {
        var state = newTestState().startTurn(0).withPieces(Placement(0, 0, 0))
        state = state.roll(6)
        state = state.apply(state.actions().first { it.kind == LegalActionKind.MOVE })
        state = state.roll(6)
        state = state.apply(state.actions().first { it.kind == LegalActionKind.MOVE })
        state = state.roll(5)

        assertEquals(0, state.turn.consecutiveSixes)
        assertNull(state.turn.baseline)
        assertEquals(0, state.activePlayerId)
        assertEquals(3, state.rollHistory.count { !it.voidedByThreeSixes })
    }

    @Test
    fun threeSixesSettingOffKeepsTheSequence() {
        val settings = RuleSettings(threeSixesEnabled = false)
        var state = newTestState(settings).startTurn(0)
        state = state.roll(6)
        state = state.roll(6)
        state = state.roll(6)
        assertEquals(0, state.activePlayerId)
        assertEquals(3, state.turn.consecutiveSixes)
        assertEquals(3, state.turn.tokens.size)
        assertTrue(state.turn.extraRollsAvailable > 0)
        assertNull(state.turn.baseline)
    }

    @Test
    fun openingGivesThreeAttemptsEachTurnUntilFirstGottiEverLeaves() {
        var state = newTestState()
        assertTrue(state.turn.openingAttemptActive)
        assertEquals(3, state.turn.openingAttemptsRemaining)

        state = state.roll(1)
        assertEquals(2, state.turn.openingAttemptsRemaining)
        assertEquals(0, state.activePlayerId)
        state = state.roll(2)
        assertEquals(1, state.turn.openingAttemptsRemaining)
        state = state.roll(3)
        assertEquals(1, state.activePlayerId)
        // No gotti has ever left the yard, so the opening phase is not consumed.
        assertFalse(state.player(0).openingPrivilegeConsumed)
        assertTrue(state.turn.openingAttemptActive)
        assertEquals(3, state.turn.openingAttemptsRemaining)

        val p0 = state.player(0)
        assertTrue(ThreeIndividualOpeningAttempts.isEligible(p0))
        assertTrue(p0.pieces.all { it.status == PieceStatus.BASE })
    }

    @Test
    fun openingSixNeverRestoresThreeAttemptsAfterPiecesReturnToBase() {
        var state = newTestState().roll(6)
        assertFalse(state.turn.openingAttemptActive)
        assertTrue(state.player(0).openingPrivilegeConsumed)
        assertEquals(listOf(6), state.turn.tokens.map { it.face })
        state = state.apply(state.actions().first { it.kind == LegalActionKind.ENTER_BASE })

        val reset = state.copy(
            players = state.players.map { player ->
                if (player.id == 0) {
                    player.copy(pieces = player.pieces.map { it.copy(status = PieceStatus.BASE, progress = -1, stackId = null) })
                } else player
            },
        )
        // The opening six was already spent bringing a gotti out: even with
        // every gotti back in base the player only gets the normal one roll.
        assertFalse(ThreeIndividualOpeningAttempts.isEligible(reset.player(0)))
    }

    @Test
    fun homeWithSixKeepsSequenceThenStartsHomeEeBonus() {
        var state = newTestState().startTurn(0).withPieces(Placement(0, 0, 50))
        state = state.roll(6)
        state = state.apply(state.actions().single { it.kind == LegalActionKind.MOVE })
        assertEquals(PieceStatus.HOME, state.playerPiece(0, 0).status)
        assertEquals(1, state.turn.pendingBonuses.size)
        assertEquals(1, state.turn.extraRollsAvailable)

        state = state.roll(1)
        assertTrue(state.turn.pendingBonuses.isEmpty())
        assertEquals(1, state.turn.extraRollsAvailable)
        assertTrue(state.turn.message.contains("Home-ee"))
    }

    @Test
    fun homeWithNonSixStartsOneHomeEeBonus() {
        var state = newTestState().startTurn(0).withPieces(Placement(0, 0, 55))
        state = state.roll(1)
        state = state.apply(state.actions().single())
        assertTrue(state.turn.pendingBonuses.isEmpty())
        assertEquals(1, state.turn.extraRollsAvailable)
        assertTrue(state.turn.message.contains("Home-ee"))
    }

    @Test
    fun captureQueuesOneCutTeeAndFreezesKillerWhenEnabled() {
        val captureProgress = progressAtCell(
            PlayerColor.GREEN,
            (BoardTopology.startIndex(PlayerColor.RED) + 2) % BoardTopology.RING_SIZE,
        )
        var state = newTestState(RuleSettings(freezeKiller = true)).startTurn(0).withPieces(
            Placement(0, 0, 0),
            Placement(1, 0, captureProgress),
        )
        state = state.roll(2)
        state = state.apply(state.actions().single { it.kind == LegalActionKind.MOVE })
        assertTrue(state.turn.frozenPieceKeys.contains(PieceKey(0, 0)))
        assertEquals(1, state.turn.extraRollsAvailable)
        assertTrue(state.turn.message.contains("Cut-tee"))
        assertEquals(PieceStatus.BASE, state.playerPiece(1, 0).status)
    }

    @Test
    fun captureDoesNotFreezeKillerWhenDisabled() {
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
        assertTrue(state.turn.frozenPieceKeys.isEmpty())
    }

    @Test
    fun capturingAStackWithAStackEarnsExactlyOneCutTee() {
        // Attacker double at progress 20; victim double 2 squares ahead.
        // Rolling 4 moves the double by 2 onto the victim stack.
        val captureCell = (BoardTopology.startIndex(PlayerColor.RED) + 22) % BoardTopology.RING_SIZE
        val captureProgress = progressAtCell(PlayerColor.GREEN, captureCell)
        var state = newTestState(RuleSettings(freezeKiller = false)).startTurn(0).withPieces(
            Placement(0, 0, 20),
            Placement(0, 1, 20),
            Placement(1, 0, captureProgress),
            Placement(1, 1, captureProgress),
        )
        state = state.roll(4)
        state = state.apply(state.actions().single { it.kind == LegalActionKind.MOVE })
        assertTrue(state.player(1).pieces.all { it.status == PieceStatus.BASE })
        // Exactly one bonus run: it starts immediately, nothing stays queued.
        assertEquals(0, state.turn.pendingBonuses.size)
        assertEquals(1, state.turn.extraRollsAvailable)
        assertTrue(state.turn.message.contains("Cut-tee"))
    }
}
