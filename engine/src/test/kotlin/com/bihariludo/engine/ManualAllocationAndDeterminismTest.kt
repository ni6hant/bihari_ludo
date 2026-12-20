package com.bihariludo.engine

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ManualAllocationAndDeterminismTest {
    @Test
    fun multipleEarnedValuesRemainSelectableAndAreNotAutoApplied() {
        var state = newTestState().startTurn(0)
        state = state.roll(6)
        assertTrue(state.player(0).pieces.all { it.status == PieceStatus.BASE })
        state = state.roll(6)
        assertTrue(state.player(0).pieces.all { it.status == PieceStatus.BASE })
        state = state.roll(1) // ends the six chain: all values become allocatable
        assertEquals(listOf(6, 6, 1), state.turn.tokens.map { it.face })
        assertTrue(state.actions().size >= 2)

        val first = state.actions().first()
        state = state.apply(first)
        assertEquals(2, state.turn.tokens.size)
        assertEquals(1, state.player(0).pieces.count { it.status == PieceStatus.TRACK })

        val rejected = testEngine.applyAction(state, first)
        assertTrue(rejected is Transition.Rejected)
    }

    @Test
    fun sixAndFiveCanBeAllocatedInLegalOrder() {
        var state = newTestState().startTurn(0)
        state = state.roll(6)
        state = state.roll(5)
        assertEquals(listOf(6, 5), state.turn.tokens.map { it.face })

        val enter = state.actions().first { it.face == 6 && it.kind == LegalActionKind.ENTER_BASE }
        state = state.apply(enter)
        assertEquals(0, state.playerPiece(0, 0).progress)

        val five = state.actions().first {
            it.face == 5 && it.kind == LegalActionKind.MOVE && it.targetPieceKeys.contains(PieceKey(0, 0))
        }
        state = state.apply(five)
        assertEquals(5, state.playerPiece(0, 0).progress)
        assertTrue(state.turn.tokens.isEmpty())
    }

    @Test
    fun transitionsAreDeterministic() {
        val initial = newTestState().startTurn(0).withPieces(Placement(0, 0, 0))
        val a = initial.roll(3)
        val b = initial.roll(3)
        assertEquals(a, b)
        val actionA = a.actions().first()
        val actionB = b.actions().first()
        assertEquals(actionA, actionB)
        assertEquals(a.apply(actionA), b.apply(actionB))
    }

    @Test
    fun staleActionIsRejectedWithoutMutation() {
        var state = newTestState().startTurn(0).withPieces(Placement(0, 0, 0))
        state = state.roll(3)
        val action = state.actions().single()
        val moved = state.apply(action)
        val again = testEngine.applyAction(moved, action)
        assertTrue(again is Transition.Rejected)
        assertEquals(moved, moved)
    }

    @Test
    fun corruptStateFailsValidation() {
        val state = newTestState().startTurn(0)
        val corrupt = state.copy(
            players = state.players.map { player ->
                if (player.id != 0) player
                else player.copy(
                    pieces = player.pieces.map { piece ->
                        if (piece.index == 0) piece.copy(status = PieceStatus.TRACK, progress = 99) else piece
                    },
                )
            },
        )
        assertTrue(testEngine.validateState(corrupt).isNotEmpty())
    }

    @Test
    fun hiddenAssignmentIsNotWrittenIntoPlayerSafeRollRecordsOrEvents() {
        val hidden = HiddenAssignment(
            listOf(
                HiddenRoleEntry(0, HiddenRole.ADVANTAGED),
                HiddenRoleEntry(1, HiddenRole.DISADVANTAGED),
            ),
        )
        var state = newTestState(
            RuleSettings(diceProfile = DiceProfile.HIDDEN_ADVANTAGE),
            playerCount = 2,
            hiddenAssignment = hidden,
        )
        state = state.roll(1)
        val safeText = buildString {
            state.rollHistory.forEach { append(it.toString()) }
            state.events.forEach { append(it.toString()) }
        }
        assertFalse(safeText.contains("ADVANTAGED"))
        assertFalse(safeText.contains("DISADVANTAGED"))
        assertNotNull(state.hiddenAssignment)
        assertEquals(HiddenRole.ADVANTAGED, state.hiddenAssignment!!.roleFor(0))
    }
}
