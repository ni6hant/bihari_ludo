package com.ni6hant.bihari_ludo.ui

import com.bihariludo.engine.DiceToken

/**
 * Keeps one earned value selected for tap-to-assign. The selection moves
 * from the first value to the last as values are spent, but never jumps to a
 * different value than the player picked while it is still available.
 */
object ValueSelection {
    fun current(tokens: List<DiceToken>, selected: Int?): Int? {
        if (tokens.isEmpty()) return null
        if (selected != null && tokens.any { it.id == selected }) return selected
        return tokens.first().id
    }
}
