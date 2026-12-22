package com.bihariludo.engine

/**
 * Pure medal awarding. Every medal is one-time per player, and awarding emits
 * an [GameEventType.ACHIEVEMENT] event so the UI can celebrate it.
 */
internal object Achievements {
    fun award(state: GameState, playerId: Int, achievement: Achievement): GameState {
        val player = state.players.firstOrNull { it.id == playerId } ?: return state
        if (achievement in player.achievements) return state
        val updated = state.copy(
            players = state.players.map {
                if (it.id == playerId) it.copy(achievements = it.achievements + achievement) else it
            },
        )
        return GameEvents.append(updated, GameEventType.ACHIEVEMENT, playerId, "${player.name}: ${achievement.name}")
    }

    /** Awards only when nobody in the game has this medal yet (first blood, first homie...). */
    fun firstInGame(state: GameState, playerId: Int, achievement: Achievement): GameState {
        if (state.players.any { achievement in it.achievements }) return state
        return award(state, playerId, achievement)
    }

    /**
     * Rivalry medals from the capture history. Call once per elimination with
     * the gottis that were cut; the history is extended afterwards.
     */
    fun rivalry(state: GameState, attacker: PlayerState, captured: Set<PieceKey>): GameState {
        var current = state
        val history = state.captures
        captured.forEach { key ->
            val victimId = key.playerId
            val lastCutter = history.lastOrNull { it.victimId == attacker.id }?.killerId
            if (lastCutter == victimId) {
                current = award(current, attacker.id, Achievement.BADLA)
            }
            if (history.count { it.killerId == attacker.id && it.victimId == victimId } >= 1) {
                current = award(current, attacker.id, Achievement.KARAN_ARJUN)
            }
            if (history.count { it.victimPiece == key } >= 1) {
                current = award(current, victimId, Achievement.JAANI_DUSHMAN)
            }
            val distinctCutters = (
                history.filter { it.victimId == victimId }.map { it.killerId } + attacker.id
                ).distinct()
            if (distinctCutters.size >= 3) {
                current = award(current, victimId, Achievement.GARAM_MASALA)
            }
            if (history.count { it.victimId == victimId && it.killerId == attacker.id } + 1 >= 3) {
                current = award(current, victimId, Achievement.DUSHMAN)
            }
            if (history.lastOrNull()?.killerId == victimId) {
                // This victim cut someone, and is cut right back.
                current = award(current, victimId, Achievement.PHIR_HERA_PHERI)
            }
            val last = history.lastOrNull()
            if (last != null && last.killerId == victimId && last.victimId == attacker.id) {
                current = award(current, attacker.id, Achievement.ANDAZ_APNA_APNA)
            }
        }
        return current.copy(
            captures = history + captured.map { CaptureRecord(attacker.id, it.playerId, it) },
        )
    }
}
