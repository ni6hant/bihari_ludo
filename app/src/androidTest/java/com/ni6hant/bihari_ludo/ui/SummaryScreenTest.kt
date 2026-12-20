package com.ni6hant.bihari_ludo.ui

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.ni6hant.bihari_ludo.ui.summary.SummaryScreen
import com.ni6hant.bihari_ludo.ui.theme.BihariLudoTheme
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
            funStats = listOf(
                FunStat("Top killer", "Red", PlayerColor.RED, "3 gottis eliminated"),
                FunStat("Most eliminated", "Blue", PlayerColor.BLUE, "2 times cut"),
            ),
        )
        compose.setContent {
            BihariLudoTheme {
                SummaryScreen(summary = summary, onNewGame = {}, soundEnabled = false)
            }
        }
        compose.onNodeWithText("Hidden Advantage revealed").assertIsDisplayed()
        compose.onNodeWithText("Advantaged (higher six chance)").assertIsDisplayed()
        compose.onNodeWithText("Disadvantaged (lower six chance)").assertIsDisplayed()
        compose.onNodeWithText("Fun stats").assertExists()
        compose.onNodeWithText("Top killer").assertExists()
        compose.onNodeWithText("3 gottis eliminated").assertExists()
    }
}
