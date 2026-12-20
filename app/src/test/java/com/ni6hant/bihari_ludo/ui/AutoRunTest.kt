package com.ni6hant.bihari_ludo.ui

import com.bihariludo.engine.LegalAction
import com.bihariludo.engine.LegalActionKind
import com.bihariludo.engine.PieceKey
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class AutoRunTest {
    private fun action(
        tokenId: Int = 1,
        face: Int = 4,
        kind: LegalActionKind = LegalActionKind.MOVE,
        from: Int = 10,
        to: Int = 14,
        keys: Set<PieceKey>,
    ) = LegalAction(
        tokenId = tokenId,
        face = face,
        kind = kind,
        targetPieceKeys = keys,
        fromProgress = from,
        toProgress = to,
    )

    @Test
    fun identicalOutcomesAutoRun() {
        // Two same-coloured gottis sharing a square: the result is the same.
        val chosen = AutoRun.choose(
            listOf(
                action(keys = setOf(PieceKey(0, 0))),
                action(keys = setOf(PieceKey(0, 1))),
            ),
        )
        assertEquals(setOf(PieceKey(0, 0)), chosen?.targetPieceKeys)
    }

    @Test
    fun differentDestinationsNeedAPlayerChoice() {
        assertNull(
            AutoRun.choose(
                listOf(
                    action(to = 14, keys = setOf(PieceKey(0, 0))),
                    action(to = 16, keys = setOf(PieceKey(0, 1))),
                ),
            ),
        )
    }

    @Test
    fun differentValuesAreNeverAutoChosen() {
        assertNull(
            AutoRun.choose(
                listOf(
                    action(tokenId = 1, face = 6, keys = setOf(PieceKey(0, 0))),
                    action(tokenId = 2, face = 4, keys = setOf(PieceKey(0, 0))),
                ),
            ),
        )
    }

    @Test
    fun singleActionRunsAutomatically() {
        val chosen = AutoRun.choose(listOf(action(keys = setOf(PieceKey(0, 0)))))
        assertEquals(setOf(PieceKey(0, 0)), chosen?.targetPieceKeys)
    }
}
