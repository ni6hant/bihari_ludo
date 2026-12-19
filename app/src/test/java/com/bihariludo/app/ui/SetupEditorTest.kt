package com.bihariludo.app.ui

import com.bihariludo.engine.DiceProfile
import com.bihariludo.engine.PlayerColor
import com.bihariludo.engine.RuleSettings
import org.junit.Assert.assertEquals
import org.junit.Test

class SetupEditorTest {
    private val editor = SetupEditor()

    @Test
    fun countChangesRebuildDefaultColours() {
        val three = editor.setPlayerCount(SetupState(), 3)
        assertEquals(3, three.playerCount)
        assertEquals(defaultColors(3), three.players.map { it.color })

        val four = editor.setPlayerCount(three, 4)
        assertEquals(4, four.playerCount)
        assertEquals(defaultColors(4), four.players.map { it.color })
    }

    @Test
    fun palettePresetReplacesAllSeats() {
        val updated = editor.setColorPreset(
            SetupState(),
            listOf(PlayerColor.RED, PlayerColor.BLUE, PlayerColor.GREEN),
        )
        assertEquals(3, updated.playerCount)
        assertEquals(
            listOf(PlayerColor.RED, PlayerColor.BLUE, PlayerColor.GREEN),
            updated.players.map { it.color },
        )
    }

    @Test
    fun duplicateColourIsRejected() {
        val initial = SetupState()
        val updated = editor.setPlayerColor(initial, 1, initial.players[0].color)
        assertEquals(initial, updated)
    }

    @Test
    fun settingUpdateIsAppliedToSetup() {
        val updated = editor.updateSettings(SetupState()) {
            it.copy(threeSixesEnabled = false, diceProfile = DiceProfile.RED_SIX)
        }
        assertEquals(false, updated.settings.threeSixesEnabled)
        assertEquals(DiceProfile.RED_SIX, updated.settings.diceProfile)
        assertEquals(RuleSettings().allowDoubleStack, updated.settings.allowDoubleStack)
    }
}
