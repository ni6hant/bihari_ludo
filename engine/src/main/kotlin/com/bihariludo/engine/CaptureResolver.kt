package com.bihariludo.engine

internal data class CaptureResult(
    val state: GameState,
    val capturedCount: Int,
    val capturedAStack: Boolean,
)

/** Resolves capture/stamp effects using the configured stamp policy. */
internal class CaptureResolver(
    private val stampPolicy: StampPolicy,
) {
    fun captureAt(
        state: GameState,
        attacker: PlayerState,
        cell: Int,
        attackerRank: Int,
    ): CaptureResult {
        val captured = mutableSetOf<PieceKey>()
        var stamped = false
        for (stack in state.stacks.filter { it.cell == cell && it.ownerId != attacker.id }) {
            val stampedKeys = stampPolicy.stampedPieceKeys(stack, attackerRank, isSafeCell = false)
            if (stampedKeys.isNotEmpty()) stamped = true
            captured += stampedKeys
        }
        for (owner in state.players.filter { it.id != attacker.id }) {
            for (piece in owner.pieces) {
                if (piece.status == PieceStatus.TRACK && piece.stackId == null &&
                    BoardTopology.ringIndexFor(owner.color, piece.progress) == cell
                ) {
                    captured += piece.key
                }
            }
        }
        if (captured.isEmpty()) return CaptureResult(state, 0, false)
        val players = state.players.map { owner ->
            owner.copy(
                pieces = owner.pieces.map { piece ->
                    if (piece.key in captured) {
                        piece.copy(status = PieceStatus.BASE, progress = -1, stackId = null)
                    } else piece
                },
                kills = if (owner.id == attacker.id) owner.kills + captured.size else owner.kills,
                deaths = owner.deaths + captured.count { it.playerId == owner.id },
            )
        }
        // Stacks are rebuilt from positions by StackNormalizer after the
        // move, so a defeated stack disappears and a surviving higher stack
        // that an attacker merely landed on (co-existence) is kept intact.
        var current = state.copy(players = players)
        current = Achievements.rivalry(current, attacker, captured)
        current = Achievements.firstInGame(current, attacker.id, Achievement.FIRST_BLOOD)
        if (current.player(attacker.id).kills >= 3) {
            current = Achievements.award(current, attacker.id, Achievement.SERIAL_KILLER)
        }
        if (current.player(attacker.id).kills >= 4) {
            current = Achievements.award(current, attacker.id, Achievement.DHAMAAL)
        }
        if (current.player(attacker.id).kills >= 5) {
            current = Achievements.award(current, attacker.id, Achievement.SINGHAM)
        }
        state.players.filter { it.id != attacker.id }.forEach { victim ->
            if (current.player(victim.id).deaths >= 3) {
                current = Achievements.award(current, victim.id, Achievement.PUNCHING_BAG)
            }
            if (current.player(victim.id).deaths >= 4) {
                // The attacker who took the last gotti earns "Ek Villain".
                current = Achievements.award(current, attacker.id, Achievement.EK_VILLAIN)
            }
        }
        val message = "${attacker.name} captured ${captured.size} piece(s)."
        current = GameEvents.append(
            current,
            if (stamped) GameEventType.STACK_STAMPED else GameEventType.CAPTURE,
            attacker.id,
            message,
        )
        return CaptureResult(current, captured.size, stamped)
    }
}
