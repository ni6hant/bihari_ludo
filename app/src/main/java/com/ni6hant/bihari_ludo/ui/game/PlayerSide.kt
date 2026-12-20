package com.ni6hant.bihari_ludo.ui.game

import com.bihariludo.engine.PlayerColor

/**
 * Physical seat around a shared phone, matching the colour's board corner:
 * Red left, Blue bottom, Yellow right, Green top. The dock rotates so each
 * player reads it from their own side.
 */
enum class PlayerSide(val rotationZ: Float, val label: String) {
    BOTTOM(0f, "bottom"),
    RIGHT(-90f, "right"),
    TOP(180f, "top"),
    LEFT(90f, "left"),
}

fun PlayerColor.side(): PlayerSide = when (this) {
    PlayerColor.RED -> PlayerSide.LEFT
    PlayerColor.BLUE -> PlayerSide.BOTTOM
    PlayerColor.YELLOW -> PlayerSide.RIGHT
    PlayerColor.GREEN -> PlayerSide.TOP
}
