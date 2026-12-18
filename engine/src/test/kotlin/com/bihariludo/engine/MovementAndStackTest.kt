package com.bihariludo.engine

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class MovementAndStackTest {
    @Test
    fun sixBringsPieceOutOfBase() {
        var state = newTestState().startTurn(0)
        state = state.roll(6)
        val enter = state.actions().first { it.kind == LegalActionKind.ENTER_BASE }
        state = state.apply(enter)
        val piece = state.playerPiece(0, 0)
        assertEquals(PieceStatus.TRACK, piece.status)
        assertEquals(0, piece.progress)
        assertTrue(state.validate())
    }

    @Test
    fun withoutSixNoGottiLeavesBase() {
        var state = newTestState().startTurn(0)
        state = state.roll(5)
        assertTrue(state.actions().none { it.kind == LegalActionKind.ENTER_BASE })
    }

    @Test
    fun sixUsedForEntryDoesNotAlsoAdvanceSix() {
        var state = newTestState().startTurn(0)
        state = state.roll(6)
        state = state.apply(state.actions().first { it.kind == LegalActionKind.ENTER_BASE })
        assertEquals(0, state.playerPiece(0, 0).progress)

        state = state.roll(1)
        val move = state.actions().first {
            it.kind == LegalActionKind.MOVE && it.targetPieceKeys.contains(PieceKey(0, 0))
        }
        state = state.apply(move)
        assertEquals(1, state.playerPiece(0, 0).progress)
    }

    @Test
    fun secondSixCanBringAnotherGottiOutInsteadOfMovingTheFirst() {
        var state = newTestState().startTurn(0)
        state = state.roll(6)
        state = state.apply(state.actions().first { it.kind == LegalActionKind.ENTER_BASE })
        state = state.roll(6)

        assertTrue(state.actions().any { it.kind == LegalActionKind.ENTER_BASE })
        assertTrue(
            state.actions().any {
                it.kind == LegalActionKind.MOVE && it.targetPieceKeys.contains(PieceKey(0, 0))
            },
        )
        state = state.apply(state.actions().first { it.kind == LegalActionKind.ENTER_BASE })
        assertEquals(PieceStatus.TRACK, state.playerPiece(0, 1).status)
        assertEquals(0, state.playerPiece(0, 1).progress)
    }

    @Test
    fun singlePieceMovesByRoll() {
        var state = newTestState().startTurn(0).withPieces(Placement(0, 0, 0))
        state = state.roll(3)
        val move = state.actions().single { it.kind == LegalActionKind.MOVE }
        state = state.apply(move)
        assertEquals(3, state.playerPiece(0, 0).progress)
    }

    @Test
    fun noLegalMovePassesTurn() {
        var state = newTestState().startTurn(0)
        state = state.roll(3)
        assertEquals(1, state.activePlayerId)
        assertEquals(TurnPhase.AWAITING_ROLL, state.turn.phase)
        assertTrue(state.turn.tokens.isEmpty())
    }

    @Test
    fun exactHomeRollWinsNoOvershootAndQueuesHomeBonus() {
        var state = newTestState().startTurn(0).withPieces(Placement(0, 0, 56))
        state = state.roll(1)
        state = state.apply(state.actions().single())
        assertEquals(PieceStatus.HOME, state.playerPiece(0, 0).status)
        assertEquals(BoardTopology.HOME_PROGRESS, state.playerPiece(0, 0).progress)
        assertTrue(state.turn.message.contains("Home-ee"))
        assertEquals(1, state.turn.extraRollsAvailable)
    }

    @Test
    fun overshootIsRejectedAndTurnPasses() {
        var state = newTestState().startTurn(0).withPieces(Placement(0, 0, 56))
        state = state.roll(2)
        assertEquals(56, state.playerPiece(0, 0).progress)
        assertEquals(1, state.activePlayerId)
    }

    @Test
    fun allPiecesHomeEndsGame() {
        var state = newTestState().startTurn(0).withPieces(
            Placement(0, 0, 57),
            Placement(0, 1, 57),
            Placement(0, 2, 57),
            Placement(0, 3, 56),
        )
        state = state.roll(1)
        state = state.apply(state.actions().single())
        assertEquals(GamePhase.GAME_OVER, state.phase)
        assertEquals(0, state.winnerPlayerId)
        assertEquals(TurnPhase.GAME_OVER, state.turn.phase)
        assertTrue(state.validate())
    }

    @Test
    fun sameOwnerPiecesFormStackAndMoveAsOne() {
        var state = newTestState().startTurn(0).withPieces(
            Placement(0, 0, 0),
            Placement(0, 1, 0),
        )
        val start = BoardTopology.startIndex(PlayerColor.RED)
        assertEquals(2, state.stackAt(0, start)!!.rank)
        state = state.roll(4)
        val move = state.actions().single { it.kind == LegalActionKind.MOVE }
        assertEquals(2, move.targetPieceKeys.size)
        state = state.apply(move)
        assertEquals(4, state.playerPiece(0, 0).progress)
        assertEquals(4, state.playerPiece(0, 1).progress)
        assertEquals(2, state.stackAt(0, (start + 4) % BoardTopology.RING_SIZE)!!.rank)
    }

    @Test
    fun stackRequiresDivisibleValue() {
        var state = newTestState().startTurn(0).withPieces(
            Placement(0, 0, 0),
            Placement(0, 1, 0),
        )
        state = state.roll(3)
        assertTrue(state.actions().isEmpty())
        assertEquals(0, state.playerPiece(0, 0).progress)
        assertEquals(1, state.activePlayerId)
    }

    @Test
    fun tripleAndQuadStacksObeyTheirDivisors() {
        var triple = newTestState().startTurn(0).withPieces(
            Placement(0, 0, 0),
            Placement(0, 1, 0),
            Placement(0, 2, 0),
        )
        assertEquals(3, triple.stackAt(0, BoardTopology.startIndex(PlayerColor.RED))!!.rank)
        triple = triple.roll(3)
        triple = triple.apply(triple.actions().single())
        assertTrue(triple.player(0).pieces.take(3).all { it.progress == 3 })

        var quad = newTestState().startTurn(0).withPieces(
            Placement(0, 0, 0),
            Placement(0, 1, 0),
            Placement(0, 2, 0),
            Placement(0, 3, 0),
        )
        assertEquals(4, quad.stackAt(0, BoardTopology.startIndex(PlayerColor.RED))!!.rank)
        quad = quad.roll(4)
        quad = quad.apply(quad.actions().single())
        assertTrue(quad.player(0).pieces.all { it.progress == 4 })
    }

    @Test
    fun disabledStackSizePreventsMerge() {
        val settings = RuleSettings(allowDoubleStack = false)
        var state = newTestState(settings).startTurn(0).withPieces(
            Placement(0, 0, 0),
            Placement(0, 1, 2),
        )
        state = state.roll(2)
        assertTrue(state.actions().none { it.targetPieceKeys.contains(PieceKey(0, 0)) })
    }

    @Test
    fun higherStackBlocksLowerFormationWhenPassingDisabled() {
        val blockerCell = (BoardTopology.startIndex(PlayerColor.RED) + 2) % BoardTopology.RING_SIZE
        val greenProgress = progressAtCell(PlayerColor.GREEN, blockerCell)
        val placements = arrayOf(
            Placement(0, 0, 0),
            Placement(1, 0, greenProgress),
            Placement(1, 1, greenProgress),
        )
        var blocked = newTestState().startTurn(0).withPieces(*placements)
        blocked = blocked.roll(4)
        assertTrue(blocked.actions().none { it.kind == LegalActionKind.MOVE })

        val passingSettings = RuleSettings(allowLowerRankPass = true)
        var passing = newTestState(passingSettings).startTurn(0).withPieces(*placements)
        passing = passing.roll(4)
        assertTrue(passing.actions().any { it.kind == LegalActionKind.MOVE })
    }

    @Test
    fun exactLandingOnSafeBlockerIsAllowedWithoutCapture() {
        val (safeCell, redProgress, greenProgress) = safeScenario()
        var state = newTestState().startTurn(0).withPieces(
            Placement(0, 0, redProgress),
            Placement(1, 0, greenProgress),
            Placement(1, 1, greenProgress),
        )
        state = state.roll(2)
        val move = state.actions().single { it.kind == LegalActionKind.MOVE }
        state = state.apply(move)
        assertEquals(redProgress + 2, state.playerPiece(0, 0).progress)
        assertEquals(greenProgress, state.playerPiece(1, 0).progress)
        assertNotNull(state.stackAt(1, safeCell))
    }

    @Test
    fun exactLandingOnHigherNonSafeStackIsNotALegalCapture() {
        val blockerCell = (BoardTopology.startIndex(PlayerColor.RED) + 2) % BoardTopology.RING_SIZE
        val greenProgress = progressAtCell(PlayerColor.GREEN, blockerCell)
        var state = newTestState().startTurn(0).withPieces(
            Placement(0, 0, 0),
            Placement(1, 0, greenProgress),
            Placement(1, 1, greenProgress),
        )
        state = state.roll(2)
        assertTrue(state.actions().none { it.kind == LegalActionKind.MOVE })
    }

    @Test
    fun stampCapturesWholeStackAndRemovesItsBlockingStatus() {
        val blockerCell = (BoardTopology.startIndex(PlayerColor.RED) + 2) % BoardTopology.RING_SIZE
        val greenProgress = progressAtCell(PlayerColor.GREEN, blockerCell)
        var state = newTestState().startTurn(0).withPieces(
            Placement(0, 0, 0),
            Placement(0, 1, 0),
            Placement(1, 0, greenProgress),
            Placement(1, 1, greenProgress),
        )
        assertEquals(2, state.stackAt(1, blockerCell)!!.rank)
        state = state.roll(2)
        state = state.apply(state.actions().single { it.kind == LegalActionKind.MOVE })
        assertNull(state.stackAt(1, blockerCell))
        assertTrue(state.player(1).pieces.all { it.status == PieceStatus.BASE })
        assertTrue(state.events.any { it.type == GameEventType.STACK_STAMPED })
        assertEquals(2, state.stackAt(0, blockerCell)!!.rank)
        assertTrue(state.validate())
    }

    @Test
    fun captureOnSafeCellDoesNotHappen() {
        val (_, redProgress, greenProgress) = safeScenario()
        var state = newTestState().startTurn(0).withPieces(
            Placement(0, 0, redProgress),
            Placement(1, 0, greenProgress),
        )
        state = state.roll(2)
        state = state.apply(state.actions().single())
        assertEquals(greenProgress, state.playerPiece(1, 0).progress)
    }

    private fun safeScenario(): Triple<Int, Int, Int> {
        val redStart = BoardTopology.startIndex(PlayerColor.RED)
        val greenStart = BoardTopology.startIndex(PlayerColor.GREEN)
        for (cell in BoardTopology.safeRingIndices.sorted()) {
            val redProgress = (cell - 2 - redStart + BoardTopology.RING_SIZE) % BoardTopology.RING_SIZE
            val greenProgress = (cell - greenStart + BoardTopology.RING_SIZE) % BoardTopology.RING_SIZE
            if (redProgress in 0..BoardTopology.LAST_RING_PROGRESS &&
                greenProgress in 0..BoardTopology.LAST_RING_PROGRESS
            ) {
                return Triple(cell, redProgress, greenProgress)
            }
        }
        error("No safe-cell scenario available")
    }

    private fun GameState.validate(): Boolean = testEngine.validateState(this).isEmpty()
}
