package com.ni6hant.bihari_ludo.ui

import com.bihariludo.engine.LegalAction
import com.bihariludo.engine.LegalActionKind
import com.bihariludo.engine.PieceKey
import com.bihariludo.engine.PieceState
import com.bihariludo.engine.PieceStatus
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class TapAllocationTest {
    private fun piece(index: Int = 0, status: PieceStatus = PieceStatus.TRACK, progress: Int = 10) =
        PieceState(ownerId = 0, index = index, status = status, progress = progress)

    private fun action(
        tokenId: Int,
        face: Int,
        keys: Set<PieceKey>,
        kind: LegalActionKind = LegalActionKind.MOVE,
        from: Int = 10,
        to: Int = 10 + face,
    ) = LegalAction(
        tokenId = tokenId,
        face = face,
        kind = kind,
        targetPieceKeys = keys,
        fromProgress = from,
        toProgress = to,
    )

    @Test
    fun singleValueMovesATappableGotti() {
        val chosen = TapAllocation.choose(
            listOf(action(1, 4, setOf(PieceKey(0, 0)))),
            piece(),
            tokenCount = 1,
        )
        assertEquals(1, chosen?.tokenId)
    }

    @Test
    fun singleValueAppliesEvenWhenSeveralEquivalentTargetsExist() {
        // e.g. four identical gottis in the yard: one value, any tap works.
        val chosen = TapAllocation.choose(
            listOf(
                action(1, 6, setOf(PieceKey(0, 0)), LegalActionKind.ENTER_BASE, from = -1, to = 0),
                action(1, 6, setOf(PieceKey(0, 1)), LegalActionKind.ENTER_BASE, from = -1, to = 0),
            ),
            piece(status = PieceStatus.BASE, progress = -1),
            tokenCount = 1,
        )
        assertEquals(1, chosen?.tokenId)
    }

    @Test
    fun severalValuesStillRequireADragWhenATapIsAmbiguous() {
        val chosen = TapAllocation.choose(
            listOf(
                action(1, 6, setOf(PieceKey(0, 0))),
                action(2, 4, setOf(PieceKey(0, 0))),
            ),
            piece(),
            tokenCount = 2,
        )
        assertNull(chosen)
    }

    @Test
    fun severalValuesStillApplyWhenOnlyOneCanUseTheGotti() {
        val chosen = TapAllocation.choose(
            listOf(
                action(1, 6, setOf(PieceKey(0, 0))),
                action(2, 4, setOf(PieceKey(0, 1))),
            ),
            piece(),
            tokenCount = 2,
        )
        assertEquals(1, chosen?.tokenId)
    }

    @Test
    fun noMatchingActionReturnsNull() {
        assertNull(
            TapAllocation.choose(
                listOf(action(1, 4, setOf(PieceKey(0, 1)))),
                piece(),
                tokenCount = 1,
            ),
        )
    }
}
