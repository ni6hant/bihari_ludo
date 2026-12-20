package com.ni6hant.bihari_ludo.data

import com.bihariludo.engine.GameEngine
import com.bihariludo.engine.GameState
import com.google.gson.Gson
import com.google.gson.JsonSyntaxException

sealed interface SnapshotDecodeResult {
    data class Valid(val state: GameState) : SnapshotDecodeResult
    data class Invalid(val reason: String) : SnapshotDecodeResult
}

/**
 * Versioned local snapshot codec. The version prefix is checked before parsing and
 * the engine validates every restored field before a game can resume (SEC-004).
 */
class GameSnapshotCodec(
    private val gson: Gson = Gson(),
    private val engine: GameEngine = GameEngine(),
) {
    fun encode(state: GameState): String = PREFIX + gson.toJson(state)

    fun decode(text: String): SnapshotDecodeResult {
        if (!text.startsWith(PREFIX)) {
            return SnapshotDecodeResult.Invalid("Unsupported or missing snapshot version")
        }
        val state = try {
            gson.fromJson(text.removePrefix(PREFIX), GameState::class.java)
        } catch (error: JsonSyntaxException) {
            return SnapshotDecodeResult.Invalid("Malformed snapshot: ${error.message}")
        } ?: return SnapshotDecodeResult.Invalid("Empty snapshot")
        if (state.stateVersion != CURRENT_STATE_VERSION) {
            return SnapshotDecodeResult.Invalid("Unsupported state version ${state.stateVersion}")
        }
        val errors = engine.validateState(state)
        if (errors.isNotEmpty()) {
            return SnapshotDecodeResult.Invalid(errors.joinToString("; "))
        }
        return SnapshotDecodeResult.Valid(state)
    }

    companion object {
        const val PREFIX = "BIHARI_LUDO_STATE_V6\n"
        const val CURRENT_STATE_VERSION = 6
    }
}
