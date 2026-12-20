package com.ni6hant.bihari_ludo.ui.game

import com.bihariludo.engine.BoardTopology
import com.bihariludo.engine.PlayerColor

/**
 * Physical seat around a shared phone. Every colour gets its side from the
 * same arm-indexed list, so no colour has its own branch: the bottom arm is
 * seated left, the right arm bottom, the top arm right and the left arm top.
 * The console rotates so each player reads it from their own side.
 */
enum class PlayerSide(val rotationZ: Float, val label: String) {
    BOTTOM(0f, "bottom"),
    RIGHT(-90f, "right"),
    TOP(180f, "top"),
    LEFT(90f, "left"),
    ;

    companion object {
        private val byArm = listOf(LEFT, BOTTOM, RIGHT, TOP)

        fun forArm(arm: Int): PlayerSide = byArm[arm % byArm.size]
    }
}

fun PlayerColor.side(): PlayerSide = PlayerSide.forArm(BoardTopology.seat(this).arm)
