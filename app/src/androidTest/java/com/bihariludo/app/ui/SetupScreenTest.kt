package com.bihariludo.app.ui

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.bihariludo.app.ui.setup.SetupScreen
import com.bihariludo.app.ui.theme.BihariLudoTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class SetupScreenTest {
    @get:Rule
    val compose = createComposeRule()

    @Test
    fun defaultsAreVisibleAndPlayerCountDispatches() {
        var requestedCount: Int? = null
        compose.setContent {
            BihariLudoTheme {
                SetupScreen(
                    state = GameUiState(),
                    onPlayerCountChange = { requestedCount = it },
                    onPlayerColorChange = { _, _ -> },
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
}
