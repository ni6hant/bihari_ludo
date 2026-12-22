package com.ni6hant.bihari_ludo.ui

import com.bihariludo.engine.Achievement
import com.bihariludo.engine.GameState
import com.bihariludo.engine.LegalAction

/**
 * Undo is offered only after a real decision. If there was no choice to make
 * (a single distinct outcome, which auto-runs anyway), undoing would be
 * meaningless, so no option is shown.
 */
object UndoPolicy {
    const val SAVED_BLOCK_REASON =
        "Undo unavailable: you missed a cut (a gotti that could have been eliminated survived)."

    fun canUndo(actions: List<LegalAction>): Boolean =
        actions.isNotEmpty() && AutoRun.choose(actions) == null

    /**
     * True when the move just played earned the missed-opportunity medal.
     * Undo would let a player skip a capture to bank the medal and then take
     * the capture back, so it is refused.
     */
    fun earnedMissedOpportunity(before: GameState, after: GameState): Boolean =
        after.players.any { player ->
            Achievement.SAVED in player.achievements &&
                before.players.firstOrNull { it.id == player.id }
                    ?.achievements?.contains(Achievement.SAVED) == false
        }
}
