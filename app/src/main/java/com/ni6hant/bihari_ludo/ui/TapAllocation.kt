package com.ni6hant.bihari_ludo.ui

import com.bihariludo.engine.LegalAction
import com.bihariludo.engine.LegalActionKind
import com.bihariludo.engine.PieceState
import com.bihariludo.engine.PieceStatus

/**
 * Resolves a tap on a gotti to the action it should take.
 *
 * Dragging is still the precise way to spend a value when several are
 * pending. But with exactly one value in hand there is nothing to choose
 * between, so a tap on a gotti that can use it always moves it, even if
 * several equivalent allocations exist (for example several identical
 * gottis in the yard).
 */
object TapAllocation {
    fun choose(actions: List<LegalAction>, piece: PieceState, tokenCount: Int): LegalAction? {
        val matching = actions.filter { it.matches(piece) }
        if (matching.size == 1) return matching.single()
        if (tokenCount == 1 && matching.isNotEmpty()) return matching.first()
        return null
    }

    private fun LegalAction.matches(piece: PieceState): Boolean {
        if (kind == LegalActionKind.ENTER_BASE) {
            return piece.status == PieceStatus.BASE && piece.ownerId == primaryPieceKey.playerId
        }
        return piece.key in targetPieceKeys
    }
}
