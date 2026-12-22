package com.ni6hant.bihari_ludo.ui

import com.bihariludo.engine.LegalAction
import com.bihariludo.engine.LegalActionKind
import com.bihariludo.engine.PieceKey
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class UndoPolicyTest {
    private fun action(
        key: PieceKey,
        to: Int,
        face: Int = 4,
        tokenId: Int = 1,
    ) = LegalAction(
        tokenId = tokenId,
        face = face,
        kind = LegalActionKind.MOVE,
        targetPieceKeys = setOf(key),
        fromProgress = to - face,
        toProgress = to,
    )

    @Test
    fun noUndoWhenThereWasNothingToChoose() {
        // A single action is forced and auto-runs.
        assertFalse(UndoPolicy.canUndo(listOf(action(PieceKey(0, 0), to = 14))))
        // Several identical outcomes are still no real choice.
        assertFalse(
            UndoPolicy.canUndo(
                listOf(
                    action(PieceKey(0, 0), to = 14),
                    action(PieceKey(0, 1), to = 14),
                ),
            ),
        )
        assertFalse(UndoPolicy.canUndo(emptyList()))
    }

    @Test
    fun undoOfferedAfterAGenuineChoice() {
        assertTrue(
            UndoPolicy.canUndo(
                listOf(
                    action(PieceKey(0, 0), to = 14),
                    action(PieceKey(0, 1), to = 16),
                ),
            ),
        )
        assertTrue(
            UndoPolicy.canUndo(
                listOf(
                    action(PieceKey(0, 0), to = 14, face = 6, tokenId = 1),
                    action(PieceKey(0, 0), to = 14, face = 4, tokenId = 2),
                ),
            ),
        )
    }
}
