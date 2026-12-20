package com.ni6hant.bihari_ludo.data

import com.bihariludo.engine.GameState
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.launch

/**
 * Serializes snapshot writes without blocking the UI thread. Conflating keeps
 * only the newest state, and all failures are surfaced as a non-fatal message.
 */
class GameSaveQueue(
    private val repository: GameRepository,
    scope: CoroutineScope,
    private val dispatcher: CoroutineDispatcher = Dispatchers.IO,
    private val onError: (String) -> Unit = {},
) {
    private val channel = Channel<GameState?>(Channel.CONFLATED)

    init {
        scope.launch(dispatcher) {
            for (state in channel) {
                try {
                    if (state == null) repository.deleteSavedGame() else repository.save(state)
                } catch (_: Exception) {
                    onError("Could not save the game locally. Gameplay continues.")
                }
            }
        }
    }

    fun save(state: GameState) {
        channel.trySend(state)
    }

    fun delete() {
        channel.trySend(null)
    }

    fun close() {
        channel.close()
    }
}
