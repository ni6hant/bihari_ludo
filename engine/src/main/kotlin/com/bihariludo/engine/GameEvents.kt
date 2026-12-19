package com.bihariludo.engine

/** Central event/history mutation so engine collaborators do not duplicate it. */
internal object GameEvents {
    fun append(
        state: GameState,
        type: GameEventType,
        playerId: Int?,
        message: String,
    ): GameState {
        val sequence = state.eventSequence + 1
        val event = GameEventRecord(sequence, type, playerId, message)
        return state.copy(
            eventSequence = sequence,
            events = (state.events + event).takeLast(80),
            turn = state.turn.copy(message = message),
        )
    }
}
