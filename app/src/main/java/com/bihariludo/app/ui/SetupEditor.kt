package com.bihariludo.app.ui

import com.bihariludo.engine.PlayerColor
import com.bihariludo.engine.RuleSettings

/** Pure setup-state editing; keeps the ViewModel free of collection manipulation. */
class SetupEditor {
    fun setPlayerCount(setup: SetupState, count: Int): SetupState {
        if (count !in 2..4) return setup
        val colors = defaultColors(count)
        return setup.copy(playerCount = count, players = colors.map(::PlayerSetup))
    }

    fun setColorPreset(setup: SetupState, colors: List<PlayerColor>): SetupState {
        if (colors.size !in 2..4 || colors.distinct().size != colors.size) return setup
        return setup.copy(playerCount = colors.size, players = colors.map(::PlayerSetup))
    }

    fun setPlayerColor(setup: SetupState, index: Int, color: PlayerColor): SetupState {
        if (index !in setup.players.indices) return setup
        if (setup.players.indices.any { other -> other != index && setup.players[other].color == color }) {
            return setup
        }
        return setup.copy(
            players = setup.players.mapIndexed { i, player ->
                if (i == index) player.copy(color = color) else player
            },
        )
    }

    fun updateSettings(setup: SetupState, transform: (RuleSettings) -> RuleSettings): SetupState =
        setup.copy(settings = transform(setup.settings))
}
