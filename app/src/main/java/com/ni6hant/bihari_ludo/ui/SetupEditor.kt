package com.ni6hant.bihari_ludo.ui

import com.bihariludo.engine.RuleSettings

/** Pure setup-state editing; keeps the ViewModel free of collection manipulation. */
class SetupEditor {
    fun setPlayerCount(setup: SetupState, count: Int): SetupState {
        if (count !in 2..4) return setup
        val colors = defaultColors(count)
        return setup.copy(playerCount = count, players = colors.map(::PlayerSetup))
    }

    fun updateSettings(setup: SetupState, transform: (RuleSettings) -> RuleSettings): SetupState =
        setup.copy(settings = transform(setup.settings))
}
