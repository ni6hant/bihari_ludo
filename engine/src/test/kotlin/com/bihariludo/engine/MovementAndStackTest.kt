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
        // A six must be rolled out first; allocation is locked.
        assertTrue(state.actions().isEmpty())
        state = state.roll(1)
        state = state.apply(state.actions().first { it.kind == LegalActionKind.ENTER_BASE })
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
        state = state.roll(1)
        state = state.apply(state.actions().first { it.kind == LegalActionKind.ENTER_BASE })
        assertEquals(0, state.playerPiece(0, 0).progress)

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
        state = state.roll(6)
        state = state.roll(1)
        assertEquals(listOf(6, 6, 1), state.turn.tokens.map { it.face })

        assertTrue(state.actions().any { it.kind == LegalActionKind.ENTER_BASE })
        state = state.apply(state.actions().first { it.kind == LegalActionKind.ENTER_BASE })
        state = state.apply(state.actions().first { it.kind == LegalActionKind.ENTER_BASE })
        assertEquals(PieceStatus.TRACK, state.playerPiece(0, 0).status)
        assertEquals(0, state.playerPiece(0, 0).progress)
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
        var state = newTestState().startTurn(0).withPieces(Placement(0, 0, 55))
        state = state.roll(1)
        state = state.apply(state.actions().single())
        assertEquals(PieceStatus.HOME, state.playerPiece(0, 0).status)
        assertEquals(BoardTopology.HOME_PROGRESS, state.playerPiece(0, 0).progress)
        assertTrue(state.turn.message.contains("Home-ee"))
        assertEquals(1, state.turn.extraRollsAvailable)
    }

    @Test
    fun overshootIsRejectedAndTurnPasses() {
        var state = newTestState().startTurn(0).withPieces(Placement(0, 0, 55))
        state = state.roll(2)
        assertEquals(55, state.playerPiece(0, 0).progress)
        assertEquals(1, state.activePlayerId)
    }

    @Test
    fun finishingPlayerKeepsGameGoingUntilOneIsLeft() {
        var state = newTestState().startTurn(0).withPieces(
            Placement(0, 0, 56),
            Placement(0, 1, 56),
            Placement(0, 2, 56),
            Placement(0, 3, 55),
        )
        state = state.roll(1)
        state = state.apply(state.actions().single())
        // Four players: the first finisher is ranked #1 but the game goes on.
        assertEquals(GamePhase.PLAYING, state.phase)
        assertEquals(listOf(0), state.ranking)
        assertEquals(1, state.activePlayerId)
        assertTrue(state.validate())
    }

    @Test
    fun twoPlayerGameEndsWhenOneFinishesAndTheOtherIsLast() {
        var state = newTestState(playerCount = 2).startTurn(0).withPieces(
            Placement(0, 0, 56),
            Placement(0, 1, 56),
            Placement(0, 2, 56),
            Placement(0, 3, 55),
        )
        state = state.roll(1)
        state = state.apply(state.actions().single())
        assertEquals(GamePhase.GAME_OVER, state.phase)
        assertEquals(0, state.winnerPlayerId)
        assertEquals(listOf(0, 1), state.ranking)
        assertEquals(TurnPhase.GAME_OVER, state.turn.phase)
        assertTrue(state.validate())
    }

    @Test
    fun rankingsFillInOrderAndTheLastUnfinishedPlayerComesLast() {
        var state = newTestState().startTurn(0).withPieces(
            Placement(0, 0, 56),
            Placement(0, 1, 56),
            Placement(0, 2, 56),
            Placement(0, 3, 55),
        )
        state = state.roll(1)
        state = state.apply(state.actions().single())
        assertEquals(listOf(0), state.ranking)
        assertEquals(1, state.activePlayerId)

        for (expected in listOf(1, 2)) {
            state = state.copy(
                players = state.players.map { player ->
                    if (player.id != expected) player else player.copy(
                        pieces = player.pieces.map { piece ->
                            if (piece.index == 0) {
                                piece.copy(status = PieceStatus.HOME_PATH, progress = 55)
                            } else {
                                piece.copy(status = PieceStatus.HOME, progress = BoardTopology.HOME_PROGRESS)
                            }
                        },
                    )
                },
            )
            state = state.roll(1)
            state = state.apply(
                state.actions().single { PieceKey(expected, 0) in it.targetPieceKeys },
            )
            assertEquals((0..expected).toList(), state.ranking.take(expected + 1))
        }
        // Only player 3 was left, so the game is over and they come last.
        assertEquals(GamePhase.GAME_OVER, state.phase)
        assertEquals(listOf(0, 1, 2, 3), state.ranking)
        assertEquals(0, state.winnerPlayerId)
        assertTrue(state.validate())
    }

    @Test
    fun sameOwnerPiecesFormStackAndMoveAsOneByHalfTheValue() {
        var state = newTestState().startTurn(0).withPieces(
            Placement(0, 0, 10),
            Placement(0, 1, 10),
        )
        val start = BoardTopology.startIndex(PlayerColor.RED)
        assertEquals(2, state.stackAt(0, (start + 10) % BoardTopology.RING_SIZE)!!.rank)
        state = state.roll(4)
        val move = state.actions().single { it.kind == LegalActionKind.MOVE }
        assertEquals(2, move.targetPieceKeys.size)
        assertEquals(12, move.toProgress)
        state = state.apply(move)
        // A double divides the roll: 4 moves the formation 2 squares.
        assertEquals(12, state.playerPiece(0, 0).progress)
        assertEquals(12, state.playerPiece(0, 1).progress)
        assertEquals(2, state.stackAt(0, (start + 12) % BoardTopology.RING_SIZE)!!.rank)
    }

    @Test
    fun stackRequiresDivisibleValue() {
        var state = newTestState().startTurn(0).withPieces(
            Placement(0, 0, 10),
            Placement(0, 1, 10),
        )
        state = state.roll(3)
        assertTrue(state.actions().isEmpty())
        assertEquals(10, state.playerPiece(0, 0).progress)
        assertEquals(1, state.activePlayerId)
    }

    @Test
    fun tripleAndQuadStacksMoveByFaceDividedByRank() {
        var triple = newTestState().startTurn(0).withPieces(
            Placement(0, 0, 10),
            Placement(0, 1, 10),
            Placement(0, 2, 10),
        )
        assertEquals(3, triple.stackAt(0, (BoardTopology.startIndex(PlayerColor.RED) + 10) % BoardTopology.RING_SIZE)!!.rank)
        triple = triple.roll(3)
        triple = triple.apply(triple.actions().single())
        // Triple moves 3 / 3 = 1 square.
        assertTrue(triple.player(0).pieces.take(3).all { it.progress == 11 })

        var quad = newTestState().startTurn(0).withPieces(
            Placement(0, 0, 10),
            Placement(0, 1, 10),
            Placement(0, 2, 10),
            Placement(0, 3, 10),
        )
        assertEquals(4, quad.stackAt(0, (BoardTopology.startIndex(PlayerColor.RED) + 10) % BoardTopology.RING_SIZE)!!.rank)
        quad = quad.roll(4)
        quad = quad.apply(quad.actions().single())
        // Quadruple moves 4 / 4 = 1 square.
        assertTrue(quad.player(0).pieces.all { it.progress == 11 })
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
    fun exactLandingOnSafeBlockerIsAllowedWithoutCaptureOrStack() {
        val (safeCell, redProgress, greenProgress) = safeScenario()
        var state = newTestState().startTurn(0).withPieces(
            Placement(0, 0, redProgress),
            Placement(1, 0, greenProgress),
            Placement(1, 1, greenProgress),
        )
        // Stars never form stacks, so the two green gottis there are singles.
        assertNull(state.stackAt(1, safeCell))
        state = state.roll(2)
        val move = state.actions().single { it.kind == LegalActionKind.MOVE }
        state = state.apply(move)
        assertEquals(redProgress + 2, state.playerPiece(0, 0).progress)
        assertEquals(greenProgress, state.playerPiece(1, 0).progress)
        assertNull(state.stackAt(1, safeCell))
    }

    @Test
    fun exactLandingOnHigherNonSafeStackCoexistsWithoutCapture() {
        val blockerCell = (BoardTopology.startIndex(PlayerColor.RED) + 2) % BoardTopology.RING_SIZE
        val greenProgress = progressAtCell(PlayerColor.GREEN, blockerCell)
        var state = newTestState().startTurn(0).withPieces(
            Placement(0, 0, 0),
            Placement(1, 0, greenProgress),
            Placement(1, 1, greenProgress),
        )
        state = state.roll(2)
        val move = state.actions().single { it.kind == LegalActionKind.MOVE }
        state = state.apply(move)
        // A lone gotti landing exactly on a higher stack stays on that square
        // alongside it; nothing is captured and the stack keeps its rank.
        assertEquals(2, state.playerPiece(0, 0).progress)
        assertEquals(greenProgress, state.playerPiece(1, 0).progress)
        assertEquals(PieceStatus.TRACK, state.playerPiece(1, 0).status)
        assertEquals(2, state.stackAt(1, blockerCell)!!.rank)
    }

    @Test
    fun stampCapturesWholeStackAndRemovesItsBlockingStatus() {
        // Attacker double at progress 20 (cell 7); defender double two
        // squares ahead at cell 9. Rolling 4 moves the double by 2 and stamps it.
        val attackerCell = (BoardTopology.startIndex(PlayerColor.RED) + 20) % BoardTopology.RING_SIZE
        val blockerCell = (attackerCell + 2) % BoardTopology.RING_SIZE
        val greenProgress = progressAtCell(PlayerColor.GREEN, blockerCell)
        var state = newTestState().startTurn(0).withPieces(
            Placement(0, 0, 20),
            Placement(0, 1, 20),
            Placement(1, 0, greenProgress),
            Placement(1, 1, greenProgress),
        )
        assertEquals(2, state.stackAt(1, blockerCell)!!.rank)
        state = state.roll(4)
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
