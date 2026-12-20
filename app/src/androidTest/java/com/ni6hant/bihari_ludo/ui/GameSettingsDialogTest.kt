package com.ni6hant.bihari_ludo.ui

import androidx.compose.ui.test.assertIsNotSelected
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.ni6hant.bihari_ludo.ui.theme.BihariLudoTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class GameSettingsDialogTest {
    @get:Rule
    val compose = createComposeRule()

    @Test
    fun dialogShowsVolumeVibrationAndBackgroundChoices() {
        var chosen: String? = null
        compose.setContent {
            BihariLudoTheme {
                GameSettingsDialog(
                    state = GameUiState(volume = 0.5f, hapticsEnabled = true),
                    onDismiss = {},
                    onVolumeChange = {},
                    onHapticsChange = {},
                    onBackgroundChange = { chosen = it },
                )
            }
        }
        compose.onNodeWithText("Volume 50%").assertExists()
        compose.onNodeWithContentDescription("Volume").assertExists()
        compose.onNodeWithContentDescription("Vibration").assertExists()
        compose.onNodeWithText("Background").assertExists()
        compose.onNodeWithText("Mat").assertExists()
        compose.onNodeWithText("Painted bench").assertExists()
        compose.onNodeWithText("Mat").performClick()
        compose.runOnIdle { assertEquals("mat", chosen) }
    }

    @Test
    fun selectedBackgroundIsMarked() {
        compose.setContent {
            BihariLudoTheme {
                GameSettingsDialog(
                    state = GameUiState(background = "kota"),
                    onDismiss = {},
                    onVolumeChange = {},
                    onHapticsChange = {},
                    onBackgroundChange = {},
                )
            }
        }
        compose.onNodeWithText("Kota stone").assertIsSelected()
        compose.onNodeWithText("Mat").assertIsNotSelected()
    }
}
