package com.ni6hant.bihari_ludo.ui

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipe
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.ni6hant.bihari_ludo.dice.GestureFeatures
import com.ni6hant.bihari_ludo.ui.game.GameScreen
import com.ni6hant.bihari_ludo.ui.theme.BihariLudoTheme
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
                            if (piece.index == 0) piece.copy(status = com.bihariludo.engine.PieceStatus.HOME, progress = 56)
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
    fun selectedValueChipIsMarkedAndAssignsToGottis() {
        val state = stateWithSix()
        showGame(
            state = state,
            canRoll = true,
            selectedTokenId = state.turn.tokens.first().id,
        )
        compose.onNodeWithTag("dice_value_${state.turn.tokens.first().id}").assertIsSelected()
    }

    @Test
    fun draggingAValueOntoAPieceDispatchesThatTokenAndPiece() {
        val state = stateWithSix()
        var droppedToken: Int? = null
        var droppedPiece: PieceKey? = null
        showGame(
            state = state,
            canRoll = true,
            onValueDropped = { tokenId, pieceKey ->
                droppedToken = tokenId
                droppedPiece = pieceKey
            },
        )
        val tokenId = state.turn.tokens.first().id
        val chip = compose.onNodeWithTag("dice_value_$tokenId")
        chip.assertExists()
        // Preview slot shows the number only, as a single text node.
        compose.onAllNodesWithText("6").assertCountEquals(1)
        val chipBounds = chip.fetchSemanticsNode().boundsInWindow
        val pieceBounds = compose.onNodeWithTag("piece_token_0_0")
            .fetchSemanticsNode().boundsInWindow
        val start = androidx.compose.ui.geometry.Offset(chipBounds.width / 2f, chipBounds.height / 2f)
        val end = androidx.compose.ui.geometry.Offset(
            pieceBounds.center.x - chipBounds.left,
            pieceBounds.center.y - chipBounds.top,
        )
        chip.performTouchInput {
            swipe(start = start, end = end, durationMillis = 450)
        }
        compose.waitForIdle()
        compose.runOnIdle {
            assertEquals(tokenId, droppedToken)
            assertEquals(PieceKey(0, 0), droppedPiece)
        }
    }

    @Test
    fun savedMedalOutlinesTheGottisItIsAbout() {
        showGame(
            state = initialState(),
            canRoll = false,
            achievementToast = com.ni6hant.bihari_ludo.ui.AchievementToast(
                id = 2,
                playerName = "Yellow",
                playerColor = PlayerColor.YELLOW,
                achievement = com.bihariludo.engine.Achievement.SAVED,
                pieceKeys = setOf(PieceKey(1, 0), PieceKey(1, 1)),
            ),
        )
        compose.onNodeWithContentDescription("Saved: 2 gotti(s) could have been cut").assertExists()
    }

    @Test
    fun achievementBannerShowsMedalAndTitle() {
        showGame(
            state = initialState(),
            canRoll = false,
            achievementToast = com.ni6hant.bihari_ludo.ui.AchievementToast(
                id = 1,
                playerName = "Red",
                playerColor = PlayerColor.RED,
                achievement = com.bihariludo.engine.Achievement.FIRST_BLOOD,
            ),
        )
        compose.onNodeWithText("Shri Ganeshaya Namah · Red").assertExists()
        compose.onNodeWithText("First cut of the game!").assertExists()
    }

    @Test
    fun playerBadgeShowsEarnedMedals() {
        val state = initialState().let { game ->
            game.copy(
                players = game.players.map { player ->
                    if (player.id == 0) {
                        player.copy(achievements = listOf(com.bihariludo.engine.Achievement.FIRST_BLOOD))
                    } else player
                },
            )
        }
        showGame(state = state, canRoll = false)
        compose.onNodeWithContentDescription("Shri Ganeshaya Namah").assertExists()
    }

    @Test
    fun winCelebrationShowsInCentreSquares() {
        showGame(
            state = initialState(),
            canRoll = false,
            celebration = com.ni6hant.bihari_ludo.ui.BoardCelebration(
                id = 3,
                type = com.ni6hant.bihari_ludo.ui.CelebrationType.WIN,
                playerColor = PlayerColor.RED,
            ),
        )
        compose.onNodeWithContentDescription("Player wins").assertExists()
    }

    @Test
    fun finishedPlayerBadgeShowsWinnerAndPlace() {
        val state = initialState().let { game ->
            game.copy(
                ranking = listOf(0),
                activePlayerId = 1,
                turn = game.turn.copy(playerId = 1),
            )
        }
        showGame(state = state, canRoll = false)
        compose.onNodeWithText("Winner 1st").assertExists()
    }

    @Test
    fun homeCelebrationShowsInCentreSquares() {
        showGame(
            state = initialState(),
            canRoll = false,
            celebration = com.ni6hant.bihari_ludo.ui.BoardCelebration(
                id = 2,
                type = com.ni6hant.bihari_ludo.ui.CelebrationType.HOME,
                playerColor = PlayerColor.RED,
            ),
        )
        compose.onNodeWithContentDescription("Gotti reached home").assertExists()
    }

    @Test
    fun captureCelebrationShowsInCentreSquares() {
        showGame(
            state = initialState(),
            canRoll = false,
            celebration = com.ni6hant.bihari_ludo.ui.BoardCelebration(
                id = 1,
                type = com.ni6hant.bihari_ludo.ui.CelebrationType.CAPTURE,
                playerColor = PlayerColor.RED,
            ),
        )
        compose.onNodeWithContentDescription("Gotti eliminated").assertExists()
    }

    @Test
    fun threeSixesNoticeShowsInPlayerSquare() {
        showGame(
            state = initialState(),
            canRoll = false,
            threeSixesNotice = com.ni6hant.bihari_ludo.ui.ThreeSixesNotice(
                id = 1,
                playerId = 0,
                playerColor = PlayerColor.RED,
            ),
        )
        compose.onNodeWithContentDescription("Three sixes. Turn forfeited.").assertExists()
        compose.onNodeWithText("6  6  6  ✕").assertExists()
    }

    @Test
    fun returningGottiShowsOnItsWayHome() {
        showGame(
            state = initialState(),
            canRoll = false,
            returningGottis = listOf(
                com.ni6hant.bihari_ludo.ui.ReturningGotti(
                    id = 1,
                    key = PieceKey(1, 0),
                    playerColor = PlayerColor.YELLOW,
                    fromCell = com.bihariludo.engine.BoardTopology.ring[10],
                    toCell = com.bihariludo.engine.BoardTopology.baseSlots(PlayerColor.YELLOW)[0],
                    fraction = 0.5f,
                ),
            ),
        )
        compose.onNodeWithContentDescription("yellow gotti returning home").assertExists()
    }

    @Test
    fun tryingToMoveDuringASixChainShowsTheRollReminder() {
        showGame(
            state = initialState(),
            canRoll = true,
            rollReminder = com.ni6hant.bihari_ludo.ui.RollReminder(
                id = 1,
                pieceKey = PieceKey(0, 0),
                playerColor = PlayerColor.RED,
            ),
        )
        compose.onNodeWithContentDescription("Roll again before moving").assertExists()
    }

    @Test
    fun fadedLastRollShowsInTheRollersBase() {
        showGame(
            state = initialState(),
            canRoll = false,
            fadedLastRoll = com.ni6hant.bihari_ludo.ui.FadedLastRoll(
                id = 1,
                playerColor = PlayerColor.RED,
                face = 4,
            ),
        )
        compose.onNodeWithContentDescription("Last roll 4").assertExists()
    }

    @Test
    fun settingsGearDispatches() {
        var opened = false
        showGame(
            state = initialState(),
            canRoll = true,
            onSettings = { opened = true },
        )
        compose.onNodeWithContentDescription("Settings").performClick()
        compose.runOnIdle { assertTrue(opened) }
    }

    @Test
    fun valuesArePreviewOnlyUntilTheSixChainEnds() {
        val state = (engine.roll(initialState(), 6) as Transition.Applied).state
        var dropped = false
        showGame(
            state = state,
            canRoll = true,
            onValueDropped = { _, _ -> dropped = true },
        )
        val tokenId = state.turn.tokens.first().id
        // Not interactive: the description says to roll again, and a swipe
        // over the chip never dispatches an assignment.
        compose.onNodeWithContentDescription("Dice value 6, roll again before using it").assertExists()
        compose.onNodeWithTag("dice_value_$tokenId").performTouchInput {
            swipe(start = center, end = center + Offset(250f, -200f), durationMillis = 400)
        }
        compose.waitForIdle()
        compose.runOnIdle { assertTrue(!dropped) }
    }

    @Test
    fun undoButtonIsShownOnlyWhileOffered() {
        var undone = false
        showGame(state = initialState(), canRoll = false, canUndo = true, onUndo = { undone = true })
        compose.onNodeWithContentDescription("Undo last move").assertExists()
        compose.onNodeWithContentDescription("Undo last move").performClick()
        compose.runOnIdle { assertTrue(undone) }
    }

    @Test
    fun tappingAnUnambiguousPieceStillDispatchesIt() {
        val state = stateWithSix()
        var tappedPiece: PieceKey? = null
        showGame(
            state = state,
            canRoll = true,
            onPieceTapped = { tappedPiece = it },
        )
        compose.onNodeWithTag("piece_token_0_0").performClick()
        compose.runOnIdle { assertEquals(PieceKey(0, 0), tappedPiece) }
    }

    private fun showGame(
        state: GameState,
        canRoll: Boolean,
        selectedTokenId: Int? = null,
        celebration: com.ni6hant.bihari_ludo.ui.BoardCelebration? = null,
        returningGottis: List<com.ni6hant.bihari_ludo.ui.ReturningGotti> = emptyList(),
        threeSixesNotice: com.ni6hant.bihari_ludo.ui.ThreeSixesNotice? = null,
        fadedLastRoll: com.ni6hant.bihari_ludo.ui.FadedLastRoll? = null,
        rollReminder: com.ni6hant.bihari_ludo.ui.RollReminder? = null,
        achievementToast: com.ni6hant.bihari_ludo.ui.AchievementToast? = null,
        onRoll: (GestureFeatures) -> Unit = {},
        onValueDropped: (Int, PieceKey) -> Unit = { _, _ -> },
        onPieceTapped: (PieceKey) -> Unit = {},
        onDebug: () -> Unit = {},
        onSettings: () -> Unit = {},
        canUndo: Boolean = false,
        onUndo: () -> Unit = {},
    ) {
        compose.setContent {
            BihariLudoTheme {
                GameScreen(
                    state = GameUiState(
                        screen = AppScreen.GAME,
                        game = state.copy(hiddenAssignment = null),
                        legalActions = engine.legalActions(state),
                        selectedTokenId = selectedTokenId,
                        celebration = celebration,
                        returningGottis = returningGottis,
                        threeSixesNotice = threeSixesNotice,
                        fadedLastRoll = fadedLastRoll,
                        rollReminder = rollReminder,
                        achievementToast = achievementToast,
                        canRoll = canRoll,
                        canUndo = canUndo,
                        soundEnabled = false,
                        hapticsEnabled = false,
                    ),
                    onRoll = onRoll,
                    onInvalidGesture = {},
                    onValueDropped = onValueDropped,
                    onPieceTapped = onPieceTapped,
                    onShowRules = {},
                    onLeave = {},
                    onSettings = onSettings,
                    onUndo = onUndo,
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

    private fun stateWithSix(): GameState {
        // A six must be rolled out before allocation, so finish the chain
        // with a non-six before using it.
        val rolled = (engine.roll(initialState(), 6) as Transition.Applied).state
        return (engine.roll(rolled, 1) as Transition.Applied).state
    }
}
