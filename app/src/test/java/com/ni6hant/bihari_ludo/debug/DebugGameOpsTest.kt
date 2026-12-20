package com.ni6hant.bihari_ludo.debug

import com.bihariludo.engine.BoardTopology
import com.bihariludo.engine.GameEngine
import com.bihariludo.engine.NewGameConfig
import com.bihariludo.engine.PlayerColor
import com.bihariludo.engine.PlayerConfig
import com.bihariludo.engine.PieceStatus
import com.bihariludo.engine.Transition
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

class DebugGameOpsTest {
    private val engine = GameEngine()
    private val initial = (engine.newGame(
        NewGameConfig(
            gameId = "debug-ops",
            createdAtEpochMillis = 1,
            players = listOf(
                PlayerConfig("Red", PlayerColor.RED),
                PlayerConfig("Blue", PlayerColor.BLUE),
            ),
        ),
    ) as Transition.Applied).state

    @Test
    fun arbitraryPiecePlacementRebuildsStackMembership() {
        val start = BoardTopology.startIndex(PlayerColor.RED)
        var state = DebugGameOps.setPieceProgress(initial, 0, 0, 0)
        state = DebugGameOps.setPieceProgress(state, 0, 1, 0)
        assertEquals(2, state.stacks.single { it.cell == start }.rank)

        state = DebugGameOps.setPieceProgress(state, 0, 0, 5)
        assertTrue(state.stacks.none { it.cell == start && it.rank == 2 })
        assertEquals(null, state.player(0).pieces.first { it.index == 0 }.stackId)

        state = DebugGameOps.setPieceProgress(state, 0, 1, 5)
        assertEquals(2, state.stacks.single { it.cell == start + 5 }.rank)
    }

    @Test
    fun homeLaneAndHomeStatusesDropStackIds() {
        var state = DebugGameOps.setPieceProgress(initial, 0, 0, 51)
        assertEquals(PieceStatus.HOME_PATH, state.player(0).pieces.first { it.index == 0 }.status)
        assertEquals(null, state.player(0).pieces.first { it.index == 0 }.stackId)

        state = DebugGameOps.setPieceProgress(state, 0, 0, 57)
        assertEquals(PieceStatus.HOME, state.player(0).pieces.first { it.index == 0 }.status)
        assertEquals(57, state.player(0).pieces.first { it.index == 0 }.progress)
    }

    @Test
    fun invalidProgressIsRejected() {
        assertThrows(IllegalArgumentException::class.java) {
            DebugGameOps.setPieceProgress(initial, 0, 0, 58)
        }
    }
}
