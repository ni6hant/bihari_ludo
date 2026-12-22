package com.ni6hant.bihari_ludo.ui

import com.bihariludo.engine.LegalAction

/**
 * Undo is offered only after a real decision. If there was no choice to make
 * (a single distinct outcome, which auto-runs anyway), undoing would be
 * meaningless, so no option is shown.
 */
object UndoPolicy {
    fun canUndo(actions: List<LegalAction>): Boolean =
        actions.isNotEmpty() && AutoRun.choose(actions) == null
}
