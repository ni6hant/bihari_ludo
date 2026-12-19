package com.bihariludo.app.ui

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipe
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.bihariludo.app.dice.GestureFeatures
import com.bihariludo.app.ui.game.GameScreen
import com.bihariludo.app.ui.theme.BihariLudoTheme
import com.bihariludo.engine.GameEngine
import com.bihariludo.engine.GameState
import com.bihariludo.engine.NewGameConfig
import com.bihariludo.engine.PieceKey
import com.bihariludo.engine.PlayerColor
import com.bihariludo.engine.PlayerConfig
import com.bihariludo.engine.RuleSettings
import com.bihariludo.engine.Transition
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class GameScreenTest {
    @get:Rule
    val compose = createComposeRule()

    private val engine = GameEngine()

    @Test
    fun shakingTheBaseDieDispatchesOneRoll() {
        var rolled: GestureFeatures? = null
        showGame(
            state = initialState(),
            canRoll = true,
            onRoll = { rolled = it },
        )
        compose.onNodeWithTag("base_dice").performTouchInput {
            swipe(
                start = Offset(center.x - 50f, center.y - 20f),
                end = Offset(center.x + 80f, center.y + 20f),
                durationMillis = 180,
            )
        }
        compose.waitForIdle()
        assertNotNull(rolled)
    }

    @Test
    fun baseDieShakeWorksForABottomSeatPlayer() {
        var rolled: GestureFeatures? = null
        showGame(
            state = initialState(listOf(PlayerColor.BLUE, PlayerColor.GREEN)),
            canRoll = true,
            onRoll = { rolled = it },
        )
        compose.onNodeWithTag("base_dice").performTouchInput {
            swipe(
                start = Offset(center.x - 50f, center.y - 20f),
                end = Offset(center.x + 80f, center.y + 20f),
                durationMillis = 180,
            )
        }
        compose.waitForIdle()
        assertNotNull(rolled)
    }

    @Test
    fun debugButtonIsAvailableInDebugBuildAndDispatches() {
        var opened = false
        showGame(
            state = initialState(),
            canRoll = true,
            onDebug = { opened = true },
        )
        compose.onNodeWithText("Debug").performClick()
        compose.runOnIdle { assertTrue(opened) }
    }

    @Test
    fun homeGottisRenderInTheCentreWithoutABadgeCounter() {
        val state = initialState().let { game ->
            game.copy(
                players = game.players.map { player ->
                    if (player.id != 0) player
                    else player.copy(
                        pieces = player.pieces.map { piece ->
                            if (piece.index == 0) piece.copy(status = com.bihariludo.engine.PieceStatus.HOME, progress = 57)
                            else piece
                        },
                    )
                },
            )
        }
        showGame(state = state, canRoll = false)
        compose.onNodeWithContentDescription("Red gotti home").assertExists()
        compose.onAllNodesWithText("Home 0/4").assertCountEquals(0)
    }

    @Test
    fun diceTokenAndPieceTapsDispatchDomainSelections() {
        val state = stateWithSix()
        var selectedToken: Int? = null
        var tappedPiece: PieceKey? = null
        showGame(
            state = state,
            canRoll = true,
            selectedTokenId = state.turn.tokens.first().id,
            onTokenSelected = { selectedToken = it },
            onPieceTapped = { tappedPiece = it },
        )
        compose.onNodeWithContentDescription("Dice value 6").performClick()
        compose.onNodeWithTag("piece_token_0_0").performClick()
        compose.runOnIdle {
            assertEquals(state.turn.tokens.first().id, selectedToken)
            assertEquals(PieceKey(0, 0), tappedPiece)
        }
    }

    private fun showGame(
        state: GameState,
        canRoll: Boolean,
        selectedTokenId: Int? = null,
        onRoll: (GestureFeatures) -> Unit = {},
        onTokenSelected: (Int) -> Unit = {},
        onPieceTapped: (PieceKey) -> Unit = {},
        onDebug: () -> Unit = {},
    ) {
        compose.setContent {
            BihariLudoTheme {
                GameScreen(
                    state = GameUiState(
                        screen = AppScreen.GAME,
                        game = state.copy(hiddenAssignment = null),
                        legalActions = engine.legalActions(state),
                        selectedTokenId = selectedTokenId,
                        canRoll = canRoll,
                        soundEnabled = false,
                        hapticsEnabled = false,
                    ),
                    onRoll = onRoll,
                    onInvalidGesture = {},
                    onTokenSelected = onTokenSelected,
                    onPieceTapped = onPieceTapped,
                    onShowRules = {},
                    onLeave = {},
                    onDebug = onDebug,
                )
            }
        }
    }

    private fun initialState(
        colors: List<PlayerColor> = listOf(PlayerColor.RED, PlayerColor.YELLOW),
    ): GameState = (engine.newGame(
        NewGameConfig(
            gameId = "ui-test",
            createdAtEpochMillis = 1,
            players = colors.mapIndexed { index, color -> PlayerConfig("Player $index", color) },
            settings = RuleSettings(),
        ),
    ) as Transition.Applied).state

    private fun stateWithSix(): GameState =
        (engine.roll(initialState(), 6) as Transition.Applied).state
}
