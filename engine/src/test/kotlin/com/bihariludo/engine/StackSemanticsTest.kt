package com.bihariludo.engine

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Regression coverage for the 2026 correction round: divided stack movement,
 * no stacks on stars, home-lane breaking, opponent-stack blocking with exact
 * landing, same-colour passing/merging, the optional use of a 6, cut-tee
 * return home, and the reported Yellow 6-6-4 allocation-order bug.
 */
class StackSemanticsTest {

    private fun cellOf(color: PlayerColor, progress: Int): Int =
        BoardTopology.ringIndexFor(color, progress)!!

    @Test
    fun stacksDoNotFormOnSpawnStarAndPiecesMoveIndividually() {
        // Two red gottis share the spawn star (progress 0): singles, no stack.
        var state = newTestState().startTurn(0).withPieces(
            Placement(0, 0, 0),
            Placement(0, 1, 0),
        )
        assertTrue(state.stacks.isEmpty())
        state = state.roll(2)
        val actions = state.actions().filter { it.kind == LegalActionKind.MOVE }
        assertEquals(2, actions.size)
        assertTrue(actions.all { it.targetPieceKeys.size == 1 })
    }

    @Test
    fun stackBreaksWhenLandingOnPakkiStar() {
        // RED Pakki star is progress 8. A double at progress 6 rolling 4
        // moves 2 (divided) onto the star and breaks into singles there.
        var state = newTestState().startTurn(0).withPieces(
            Placement(0, 0, 6),
            Placement(0, 1, 6),
        )
        assertEquals(2, state.stackAt(0, cellOf(PlayerColor.RED, 6))!!.rank)
        state = state.roll(4)
        state = state.apply(state.actions().single { it.kind == LegalActionKind.MOVE })
        assertEquals(8, state.playerPiece(0, 0).progress)
        assertEquals(8, state.playerPiece(0, 1).progress)
        assertTrue(state.stacks.none { it.ownerId == 0 })
        assertTrue(state.validate())
    }

    @Test
    fun landingOnStarDoesNotFormStack() {
        var state = newTestState().startTurn(0).withPieces(
            Placement(0, 0, 8),
            Placement(0, 1, 6),
        )
        state = state.roll(2)
        val move = state.actions().single {
            it.kind == LegalActionKind.MOVE && it.targetPieceKeys.contains(PieceKey(0, 1))
        }
        state = state.apply(move)
        assertEquals(8, state.playerPiece(0, 1).progress)
        assertTrue(state.stacks.none { it.ownerId == 0 })
    }

    @Test
    fun tripleMovesByThirdAndNeedsDivisibleFace() {
        var state = newTestState().startTurn(0).withPieces(
            Placement(0, 0, 10),
            Placement(0, 1, 10),
            Placement(0, 2, 10),
            Placement(0, 3, 30),
        )
        state = state.roll(6)
        state = state.roll(1) // six chain must end before allocating
        val move = state.actions().single {
            it.kind == LegalActionKind.MOVE && it.face == 6 && it.targetPieceKeys.size == 3
        }
        assertEquals(12, move.toProgress) // 6 / 3 = 2 squares
        state = state.apply(move)
        assertTrue(state.player(0).pieces.take(3).all { it.progress == 12 })

        var blocked = newTestState().startTurn(0).withPieces(
            Placement(0, 0, 10),
            Placement(0, 1, 10),
            Placement(0, 2, 10),
        )
        blocked = blocked.roll(4) // not divisible by 3
        assertTrue(blocked.actions().none { it.kind == LegalActionKind.MOVE })
    }

    @Test
    fun anyFormationOnAnyOfTheFiveHomeLaneSquaresBreaks() {
        // The home lane is exactly five squares and a double placed on any
        // one of them dissolves into singles.
        for (lane in 51..55) {
            val state = newTestState().startTurn(0).withPieces(
                Placement(0, 0, lane),
                Placement(0, 1, lane),
            )
            assertTrue("lane $lane should hold no stack", state.stacks.none { it.ownerId == 0 })
            assertTrue(state.player(0).pieces.take(2).all { it.stackId == null })
        }
        // Real landings from the ring: 49 + double(4)=2 -> 51, 50 + 2 -> 52.
        var first = newTestState().startTurn(0).withPieces(Placement(0, 0, 49), Placement(0, 1, 49))
        first = first.roll(4)
        first = first.apply(first.actions().single { it.kind == LegalActionKind.MOVE })
        assertTrue(first.player(0).pieces.take(2).all { it.progress == 51 })
        assertTrue(first.stacks.none { it.ownerId == 0 })

        var second = newTestState().startTurn(0).withPieces(Placement(0, 0, 50), Placement(0, 1, 50))
        second = second.roll(4)
        second = second.apply(second.actions().single { it.kind == LegalActionKind.MOVE })
        assertTrue(second.player(0).pieces.take(2).all { it.progress == 52 })
        assertTrue(second.stacks.none { it.ownerId == 0 })
    }

    @Test
    fun stackBreaksEverywhereInTheHomeLane() {
        // The home lane's five squares are all stack-free, entry square included.
        var entry = newTestState().startTurn(0).withPieces(
            Placement(0, 0, 49),
            Placement(0, 1, 49),
        )
        entry = entry.roll(4) // double moves 2 -> 51
        entry = entry.apply(entry.actions().single { it.kind == LegalActionKind.MOVE })
        assertTrue(entry.player(0).pieces.take(2).all { it.progress == 51 })
        assertTrue(entry.player(0).pieces.take(2).all { it.status == PieceStatus.HOME_PATH })
        assertTrue(entry.stacks.none { it.ownerId == 0 })
        assertTrue(entry.validate())

        // And the coloured squares further in.
        var lane = newTestState().startTurn(0).withPieces(
            Placement(0, 0, 50),
            Placement(0, 1, 50),
        )
        lane = lane.roll(4) // double moves 2 -> 52
        lane = lane.apply(lane.actions().single { it.kind == LegalActionKind.MOVE })
        assertTrue(lane.player(0).pieces.take(2).all { it.progress == 52 })
        assertTrue(lane.player(0).pieces.take(2).all { it.status == PieceStatus.HOME_PATH })
        assertTrue(lane.stacks.none { it.ownerId == 0 })
        assertTrue(lane.validate())
    }

    @Test
    fun opponentHigherStackBlocksPassingButExactLandingCoexistsThenBlockerResumesWhenStackMoves() {
        val blockerCell = (BoardTopology.startIndex(PlayerColor.RED) + 14) % BoardTopology.RING_SIZE
        val greenProgress = progressAtCell(PlayerColor.GREEN, blockerCell)
        val placements = arrayOf(
            Placement(0, 0, 10), // red single, blocker is 4 ahead
            Placement(1, 0, greenProgress),
            Placement(1, 1, greenProgress),
        )

        // Rolling 6 would pass over the double: illegal, gotti stays behind.
        val passing = newTestState().startTurn(0).withPieces(*placements).roll(6)
        // Note: a 6 also offers base entry, so assert specifically on the move.
        assertTrue(
            passing.actions().none {
                it.kind == LegalActionKind.MOVE && it.targetPieceKeys.contains(PieceKey(0, 0))
            },
        )

        // Rolling exactly 4 lands on the stack: coexists, nothing captured.
        var landed = newTestState().startTurn(0).withPieces(*placements)
        landed = landed.roll(4)
        landed = landed.apply(landed.actions().single { it.kind == LegalActionKind.MOVE })
        assertEquals(14, landed.playerPiece(0, 0).progress)
        assertEquals(greenProgress, landed.playerPiece(1, 0).progress)
        assertEquals(PieceStatus.TRACK, landed.playerPiece(1, 0).status)
        assertEquals(2, landed.stackAt(1, blockerCell)!!.rank)

        // When the stacked gottis move forward on their turn, the landed
        // gotti stays behind and blocking resumes behind the moved stack.
        val greenTurn = landed.startTurn(1)
        val movedStack = greenTurn.roll(4).apply(
            greenTurn.roll(4).actions().single { it.kind == LegalActionKind.MOVE },
        )
        assertEquals(14, movedStack.playerPiece(0, 0).progress)
        assertEquals(greenProgress + 2, movedStack.playerPiece(1, 0).progress) // double divides 4 by 2
    }

    @Test
    fun sameColourGottiPassesOverOwnStackAndExactLandingRaisesRank() {
        // Passing over own double (progress 10) from progress 8 with a 4.
        var passing = newTestState().startTurn(0).withPieces(
            Placement(0, 0, 10),
            Placement(0, 1, 10),
            Placement(0, 2, 8),
        )
        passing = passing.roll(4)
        val passMove = passing.actions().single {
            it.kind == LegalActionKind.MOVE && it.targetPieceKeys == setOf(PieceKey(0, 2))
        }
        passing = passing.apply(passMove)
        assertEquals(12, passing.playerPiece(0, 2).progress)
        assertEquals(10, passing.playerPiece(0, 0).progress)

        // Exact landing on the double raises it to a triple.
        var merging = newTestState().startTurn(0).withPieces(
            Placement(0, 0, 10),
            Placement(0, 1, 10),
            Placement(0, 2, 8),
        )
        merging = merging.roll(2)
        merging = merging.apply(
            merging.actions().single {
                it.kind == LegalActionKind.MOVE && it.targetPieceKeys == setOf(PieceKey(0, 2))
            },
        )
        val cell = cellOf(PlayerColor.RED, 10)
        assertEquals(3, merging.stackAt(0, cell)!!.rank)
    }

    @Test
    fun sixCanMoveAnExistingGottiInsteadOfBringingOneOut() {
        var state = newTestState().startTurn(0).withPieces(Placement(0, 0, 10))
        state = state.roll(6)
        state = state.roll(1) // chain ends; every value is now assignable
        assertEquals(0, state.activePlayerId)
        assertEquals(TurnPhase.AWAITING_ALLOCATION, state.turn.phase)
        assertTrue(state.actions().any { it.kind == LegalActionKind.ENTER_BASE })
        assertTrue(
            state.actions().any {
                it.kind == LegalActionKind.MOVE && it.targetPieceKeys.contains(PieceKey(0, 0))
            },
        )
        state = state.apply(
            state.actions().single {
                it.face == 6 && it.kind == LegalActionKind.MOVE &&
                    it.targetPieceKeys.contains(PieceKey(0, 0))
            },
        )
        assertEquals(16, state.playerPiece(0, 0).progress)
        assertEquals(3, state.player(0).pieces.count { it.status == PieceStatus.BASE })
    }

    @Test
    fun sixRollsOutFirstThenOffersBothChoicesForAHomeLaneGotti() {
        // Regression for "rolled 6 with a piece inside home, choice vanished":
        // once the six chain ends, the turn stays with the roller and both the
        // base entry and the home-lane move are offered.
        var state = newTestState().startTurn(0).withPieces(
            Placement(0, 0, 50),
            Placement(0, 1, 10),
        )
        state = state.roll(6)
        assertEquals(TurnPhase.AWAITING_ROLL, state.turn.phase)
        state = state.roll(1)
        assertEquals(0, state.activePlayerId)
        assertEquals(TurnPhase.AWAITING_ALLOCATION, state.turn.phase)
        assertTrue(state.actions().any { it.kind == LegalActionKind.ENTER_BASE })
        assertTrue(
            state.actions().any {
                it.kind == LegalActionKind.MOVE && it.targetPieceKeys.contains(PieceKey(0, 0))
            },
        )
        state = state.apply(
            state.actions().single {
                it.face == 6 && it.kind == LegalActionKind.MOVE &&
                    it.targetPieceKeys.contains(PieceKey(0, 0))
            },
        )
        assertEquals(PieceStatus.HOME, state.playerPiece(0, 0).status)
    }

    @Test
    fun yellowSixSixFourCanUseFourFirstAndMovesForward() {
        // Regression: Yellow rolls 6, 6, 4 and uses the 4 on the slightly
        // ahead gotti first. That gotti must move forward by exactly 4.
        // Player 2 in the 4-player test setup is Yellow.
        var state = newTestState().startTurn(2).withPieces(
            Placement(2, 0, 10),
            Placement(2, 1, 12),
        )
        state = state.roll(6)
        state = state.roll(6)
        state = state.roll(4)
        assertEquals(2, state.activePlayerId)
        assertEquals(listOf(6, 6, 4), state.turn.tokens.map { it.face })

        val fourMove = state.actions().single {
            it.face == 4 && it.kind == LegalActionKind.MOVE &&
                it.targetPieceKeys.contains(PieceKey(2, 1))
        }
        assertEquals(16, fourMove.toProgress)
        state = state.apply(fourMove)
        assertEquals(16, state.playerPiece(2, 1).progress)

        // The two sixes can then be spent in either order: first six moves
        // the trailing gotti onto the ahead one (forming a double at 16),
        // second six moves that double by 6/2 = 3 to 19.
        val sixOnto = state.actions().first {
            it.face == 6 && it.kind == LegalActionKind.MOVE &&
                it.targetPieceKeys == setOf(PieceKey(2, 0))
        }
        state = state.apply(sixOnto)
        assertEquals(16, state.playerPiece(2, 0).progress)
        val sixStack = state.actions().single {
            it.face == 6 && it.kind == LegalActionKind.MOVE && it.targetPieceKeys.size == 2
        }
        assertEquals(19, sixStack.toProgress)
        state = state.apply(sixStack)
        assertEquals(19, state.playerPiece(2, 0).progress)
        assertEquals(19, state.playerPiece(2, 1).progress)
    }

    @Test
    fun cutTeeEliminatedGottiReturnsToItsOwnBaseSquare() {
        val captureProgress = progressAtCell(
            PlayerColor.GREEN,
            (BoardTopology.startIndex(PlayerColor.RED) + 2) % BoardTopology.RING_SIZE,
        )
        var state = newTestState().startTurn(0).withPieces(
            Placement(0, 0, 0),
            Placement(1, 1, captureProgress),
        )
        state = state.roll(2)
        state = state.apply(state.actions().single { it.kind == LegalActionKind.MOVE })
        val eliminated = state.playerPiece(1, 1)
        assertEquals(PieceStatus.BASE, eliminated.status)
        assertEquals(-1, eliminated.progress)
        assertEquals(
            BoardTopology.baseSlots(PlayerColor.GREEN)[1],
            BoardTopology.cellFor(PlayerColor.GREEN, eliminated),
        )
    }

    private fun GameState.validate(): Boolean = testEngine.validateState(this).isEmpty()
}
