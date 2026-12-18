package com.bihariludo.app.ui

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.bihariludo.app.ui.summary.SummaryScreen
import com.bihariludo.app.ui.theme.BihariLudoTheme
import com.bihariludo.engine.DiceProfile
import com.bihariludo.engine.HiddenRole
import com.bihariludo.engine.PlayerColor
import com.bihariludo.engine.RuleSettings
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class SummaryScreenTest {
    @get:Rule
    val compose = createComposeRule()

    @Test
    fun hiddenAssignmentIsDisclosedOnlyOnSummary() {
        val summary = GameSummary(
            winnerName = "Red",
            winnerColor = PlayerColor.RED,
            settings = RuleSettings(diceProfile = DiceProfile.HIDDEN_ADVANTAGE),
            hiddenProfileUsed = true,
            hiddenDisclosure = listOf(
                HiddenDisclosure(0, "Red", PlayerColor.RED, HiddenRole.ADVANTAGED),
                HiddenDisclosure(1, "Blue", PlayerColor.BLUE, HiddenRole.DISADVANTAGED),
            ),
            totalRolls = 10,
            voidedRolls = 1,
            faceCounts = listOf(1, 2, 3, 2, 1, 1),
            playerRolls = emptyList(),
        )
        compose.setContent {
            BihariLudoTheme {
                SummaryScreen(summary = summary, onNewGame = {})
            }
        }
        compose.onNodeWithText("Hidden Advantage revealed").assertIsDisplayed()
        compose.onNodeWithText("Advantaged (higher six chance)").assertIsDisplayed()
        compose.onNodeWithText("Disadvantaged (lower six chance)").assertIsDisplayed()
    }
}
