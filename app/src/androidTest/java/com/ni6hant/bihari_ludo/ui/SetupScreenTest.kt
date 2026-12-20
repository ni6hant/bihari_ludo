package com.ni6hant.bihari_ludo.ui

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.ni6hant.bihari_ludo.ui.setup.SetupScreen
import com.ni6hant.bihari_ludo.ui.theme.BihariLudoTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class SetupScreenTest {
    @get:Rule
    val compose = createComposeRule()

    @Test
    fun topActionsStartOrContinueWithoutScrolling() {
        var started = false
        var continued = false
        compose.setContent {
            BihariLudoTheme {
                SetupScreen(
                    state = GameUiState(),
                    onPlayerCountChange = {},
                    onSettingsChange = {},
                    onSoundChange = {},
                    onHapticsChange = {},
                    onVolumeChange = {},
                    onStart = { started = true },
                    onContinue = { continued = true },
                    canContinue = true,
                )
            }
        }
        compose.onNodeWithText("New Game").assertIsDisplayed().performClick()
        compose.onNodeWithText("Continue").assertIsDisplayed().performClick()
        compose.runOnIdle {
            assertEquals(true, started)
            assertEquals(true, continued)
        }
    }

    @Test
    fun continueIsDisabledWithoutASavedGame() {
        compose.setContent {
            BihariLudoTheme {
                SetupScreen(
                    state = GameUiState(),
                    onPlayerCountChange = {},
                    onSettingsChange = {},
                    onSoundChange = {},
                    onHapticsChange = {},
                    onVolumeChange = {},
                    onStart = {},
                )
            }
        }
        compose.onNodeWithText("Continue").assertIsNotEnabled()
    }

    @Test
    fun defaultsAreVisibleAndPlayerCountDispatches() {
        var requestedCount: Int? = null
        compose.setContent {
            BihariLudoTheme {
                SetupScreen(
                    state = GameUiState(),
                    onPlayerCountChange = { requestedCount = it },
                    onSettingsChange = {},
                    onSoundChange = {},
                    onHapticsChange = {},
                    onVolumeChange = {},
                    onStart = {},
                )
            }
        }
        compose.onNodeWithText("2 players").assertIsDisplayed()
        compose.onNodeWithText("4 players").performClick()
        compose.onNodeWithText("Balanced").performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("Player 1 name").assertDoesNotExist()
        compose.runOnIdle { assertEquals(4, requestedCount) }
    }

    @Test
    fun threePlayerSetupShowsOnlyTheRbyColours() {
        compose.setContent {
            BihariLudoTheme {
                SetupScreen(
                    state = GameUiState(
                        setup = SetupState(playerCount = 3, players = defaultPlayers(3)),
                    ),
                    onPlayerCountChange = {},
                    onSettingsChange = {},
                    onSoundChange = {},
                    onHapticsChange = {},
                    onVolumeChange = {},
                    onStart = {},
                )
            }
        }
        compose.onNodeWithTag("player_color_RED").assertExists()
        compose.onNodeWithTag("player_color_BLUE").assertExists()
        compose.onNodeWithTag("player_color_YELLOW").assertExists()
        compose.onNodeWithTag("player_color_GREEN").assertDoesNotExist()
    }
}
