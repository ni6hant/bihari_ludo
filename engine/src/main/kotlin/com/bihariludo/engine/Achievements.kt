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
}
