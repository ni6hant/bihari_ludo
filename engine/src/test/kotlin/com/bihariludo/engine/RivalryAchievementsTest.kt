package com.bihariludo.engine

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** Rivalry medals are derived from the capture history. */
class RivalryAchievementsTest {
    private fun stateWith(captures: List<CaptureRecord>): GameState =
        newTestState().startTurn(0).copy(captures = captures)

    @Test
    fun badlaWhenCuttingThePlayerWhoCutYou() {
        var state = stateWith(listOf(CaptureRecord(1, 0, PieceKey(0, 0))))
        state = Achievements.rivalry(state, state.player(0), setOf(PieceKey(1, 0)))
        assertTrue(Achievement.BADLA in state.player(0).achievements)
        assertEquals(2, state.captures.size)
    }

    @Test
    fun karanArjunOnASecondCutOfTheSameOpponent() {
        var state = stateWith(listOf(CaptureRecord(0, 1, PieceKey(1, 0))))
        state = Achievements.rivalry(state, state.player(0), setOf(PieceKey(1, 1)))
        assertTrue(Achievement.KARAN_ARJUN in state.player(0).achievements)
    }

    @Test
    fun jaaniDushmanWhenTheSameGottiIsCutTwice() {
        val key = PieceKey(1, 2)
        var state = stateWith(listOf(CaptureRecord(0, 1, key)))
        state = Achievements.rivalry(state, state.player(0), setOf(key))
        assertTrue(Achievement.JAANI_DUSHMAN in state.player(1).achievements)
    }

    @Test
    fun garamMasalaWhenThreePlayersCutYou() {
        var state = stateWith(
            listOf(
                CaptureRecord(1, 3, PieceKey(3, 0)),
                CaptureRecord(2, 3, PieceKey(3, 1)),
            ),
        )
        state = Achievements.rivalry(state, state.player(0), setOf(PieceKey(3, 2)))
        assertTrue(Achievement.GARAM_MASALA in state.player(3).achievements)
    }

    @Test
    fun dushmanWhenCutThreeTimesByTheSamePlayer() {
        var state = stateWith(
            listOf(
                CaptureRecord(0, 1, PieceKey(1, 0)),
                CaptureRecord(0, 1, PieceKey(1, 1)),
            ),
        )
        state = Achievements.rivalry(state, state.player(0), setOf(PieceKey(1, 2)))
        assertTrue(Achievement.DUSHMAN in state.player(1).achievements)
    }

    @Test
    fun phirHeraPheriWhenCutRightAfterCutting() {
        // Red cut Green, and Green now cuts Red back.
        var state = stateWith(listOf(CaptureRecord(0, 1, PieceKey(1, 0))))
        state = Achievements.rivalry(state, state.player(1), setOf(PieceKey(0, 0)))
        assertTrue(Achievement.PHIR_HERA_PHERI in state.player(0).achievements)
    }

    @Test
    fun andazApnaApnaWhenTwoPlayersCutEachOther() {
        var state = stateWith(listOf(CaptureRecord(0, 1, PieceKey(1, 0))))
        state = Achievements.rivalry(state, state.player(1), setOf(PieceKey(0, 0)))
        assertTrue(Achievement.ANDAZ_APNA_APNA in state.player(1).achievements)
    }
}
