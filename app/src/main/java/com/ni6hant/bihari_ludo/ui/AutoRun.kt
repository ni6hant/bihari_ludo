package com.ni6hant.bihari_ludo.ui

import com.bihariludo.engine.LegalAction

/**
 * When several legal allocations have exactly the same outcome (same value,
 * kind and destination - for example two identical gottis sharing a square),
 * there is no real choice and the move can run automatically. Any genuine
 * difference returns null so the player decides.
 */
object AutoRun {
    fun choose(actions: List<LegalAction>): LegalAction? {
        if (actions.size < 2) return null
        val first = actions.first()
        val sameOutcome = actions.all {
            it.face == first.face &&
                it.kind == first.kind &&
                it.fromProgress == first.fromProgress &&
                it.toProgress == first.toProgress
        }
        return if (sameOutcome) first else null
    }
}
