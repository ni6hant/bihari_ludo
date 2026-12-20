package com.ni6hant.bihari_ludo.ui.game

import com.bihariludo.engine.BoardTopology
import com.bihariludo.engine.PlayerColor
import org.junit.Assert.assertEquals
import org.junit.Test

class PlayerSideTest {
    @Test
    fun seatsFollowBoardTurnOrderAroundThePhone() {
        assertEquals(PlayerSide.LEFT, PlayerColor.RED.side())
        assertEquals(PlayerSide.BOTTOM, PlayerColor.BLUE.side())
        assertEquals(PlayerSide.RIGHT, PlayerColor.YELLOW.side())
        assertEquals(PlayerSide.TOP, PlayerColor.GREEN.side())
        assertEquals(
            listOf(PlayerSide.LEFT, PlayerSide.BOTTOM, PlayerSide.RIGHT, PlayerSide.TOP),
            BoardTopology.turnOrder.map { it.side() },
        )
    }

    @Test
    fun dockRotationFacesEachSeat() {
        assertEquals(0f, PlayerSide.BOTTOM.rotationZ)
        assertEquals(-90f, PlayerSide.RIGHT.rotationZ)
        assertEquals(180f, PlayerSide.TOP.rotationZ)
        assertEquals(90f, PlayerSide.LEFT.rotationZ)
    }
}
