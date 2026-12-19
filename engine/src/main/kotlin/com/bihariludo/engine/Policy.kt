package com.bihariludo.engine

/** Stack movement is legal only for a value divisible by the formation rank. */
object StackMovementPolicy {
    fun canMove(stackRank: Int, face: Int, settings: RuleSettings): Boolean {
        if (stackRank !in 2..4) return false
        if (!settings.isStackSizeEnabled(stackRank)) return false
        return face > 0 && face % stackRank == 0
    }
}

/**
 * A higher-ranked opposing stack blocks lower-ranked formations and singles
 * unless lower-rank passing is enabled. Exact landing is not "passing".
 */
object StackBlockingPolicy {
    fun blocksPath(moverRank: Int, blockerRank: Int, settings: RuleSettings): Boolean {
        if (blockerRank < 2) return false
        if (settings.allowLowerRankPass) return false
        return moverRank < blockerRank
    }
}

/**
 * OD-001 / A-005: a stamp is provisionally triggered by an eligible opposing
 * landing on a stack. The default policy captures the whole formation, which
 * removes its stack status and all stale blocking/movement properties. The
 * interface isolates the trigger so a product decision can replace it.
 */
interface StampPolicy {
    fun stampedPieceKeys(defender: StackState, attackerRank: Int, isSafeCell: Boolean): Set<PieceKey>
}

object CaptureWholeStackStampPolicy : StampPolicy {
    override fun stampedPieceKeys(
        defender: StackState,
        attackerRank: Int,
        isSafeCell: Boolean,
    ): Set<PieceKey> {
        if (isSafeCell) return emptySet()
        if (attackerRank < defender.rank) return emptySet()
        return defender.pieceKeys.toSet()
    }
}

/**
 * OD-006: three individual opening rolls, not a 6-6-6 sequence. The policy is
 * replaceable without changing the turn state machine.
 */
interface OpeningAttemptPolicy {
    val attemptCount: Int
    fun isEligible(player: PlayerState): Boolean
}

object ThreeIndividualOpeningAttempts : OpeningAttemptPolicy {
    override val attemptCount: Int = 3

    /**
     * Three special rolls only at the very start, until a gotti first leaves
     * the yard. Once the opening six has been consumed, a player whose
     * gottis are later all eliminated back to base gets only the normal
     * single roll again — the three tries never return.
     */
    override fun isEligible(player: PlayerState): Boolean =
        !player.openingPrivilegeConsumed &&
            player.pieces.all { it.status == PieceStatus.BASE }
}
