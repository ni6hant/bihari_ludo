package com.ni6hant.bihari_ludo.ui

import com.bihariludo.engine.DiceToken
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ValueSelectionTest {
    private val tokens = listOf(DiceToken(1, 6), DiceToken(2, 6), DiceToken(3, 4))

    @Test
    fun noTokensMeansNoSelection() {
        assertNull(ValueSelection.current(emptyList(), 2))
    }

    @Test
    fun firstValueIsSelectedInitially() {
        assertEquals(1, ValueSelection.current(tokens, null))
    }

    @Test
    fun manualPickIsKeptWhileThatValueExists() {
        assertEquals(3, ValueSelection.current(tokens, 3))
    }

    @Test
    fun spentValueAdvancesToTheNextOne() {
        // Token 1 was used: the selection falls back to the first remaining.
        assertEquals(2, ValueSelection.current(tokens.drop(1), 1))
        assertEquals(3, ValueSelection.current(tokens.drop(2), 2))
    }
}
