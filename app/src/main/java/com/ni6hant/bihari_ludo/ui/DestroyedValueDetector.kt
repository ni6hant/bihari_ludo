package com.ni6hant.bihari_ludo.ui

import com.bihariludo.engine.GameState

data class DestroyedDiceValues(val playerId: Int, val faces: List<Int>)

/**
 * Finds values that became unusable between two authoritative states. Three-six
 * rollback takes precedence and reports the voided six sequence.
 */
object DestroyedValueDetector {
    fun detect(before: GameState, after: GameState, usedTokenId: Int? = null): DestroyedDiceValues? {
        val newlyVoided = after.rollHistory
            .drop(before.rollHistory.size)
            .filter { it.voidedByThreeSixes }
            .map { it.face }
        if (newlyVoided.isNotEmpty()) {
            return DestroyedDiceValues(before.turn.playerId, newlyVoided)
        }
        val remaining = after.turn.tokens.map { it.id }.toSet()
        val lost = before.turn.tokens
            .filter { it.id != usedTokenId && it.id !in remaining }
            .map { it.face }
        return if (lost.isEmpty()) null else DestroyedDiceValues(before.turn.playerId, lost)
    }
}
