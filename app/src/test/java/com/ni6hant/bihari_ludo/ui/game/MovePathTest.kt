package com.ni6hant.bihari_ludo.ui.game

import com.bihariludo.engine.BoardTopology
import com.bihariludo.engine.PlayerColor
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class MovePathTest {
    @Test
    fun baseEntryCrossesOnlyTheSpawnSquare() {
        val cells = MovePath.cells(PlayerColor.RED, fromProgress = -1, toProgress = 0)
        assertEquals(1, cells.size)
        assertEquals(
            BoardTopology.ring[BoardTopology.startIndex(PlayerColor.RED)],
            cells.single(),
        )
    }

    @Test
    fun ringMoveCountsEveryIntermediateSquareForward() {
        val cells = MovePath.cells(PlayerColor.YELLOW, fromProgress = 10, toProgress = 14)
        assertEquals(4, cells.size)
        assertEquals(
            listOf(11, 12, 13, 14).map { progress ->
                BoardTopology.cellForProgress(PlayerColor.YELLOW, progress)
            },
            cells,
        )
    }

    @Test
    fun homeRunEndsAtTheCentreMarker() {
        val cells = MovePath.cells(PlayerColor.BLUE, fromProgress = 50, toProgress = 57)
        assertEquals(7, cells.size)
        assertEquals(BoardTopology.homeMarkerCell(PlayerColor.BLUE), cells.last())
        assertTrue(cells.dropLast(1).all { it in BoardTopology.homeLane(PlayerColor.BLUE) })
    }
}
