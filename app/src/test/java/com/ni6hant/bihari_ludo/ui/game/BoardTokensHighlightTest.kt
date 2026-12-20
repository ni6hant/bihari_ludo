package com.ni6hant.bihari_ludo.ui.game

import com.bihariludo.engine.BoardTopology
import com.bihariludo.engine.DiceToken
import com.bihariludo.engine.GameEngine
import com.bihariludo.engine.GameState
import com.bihariludo.engine.NewGameConfig
import com.bihariludo.engine.PieceKey
import com.bihariludo.engine.PieceStatus
import com.bihariludo.engine.PlayerColor
import com.bihariludo.engine.PlayerConfig
import com.bihariludo.engine.RuleSettings
import com.bihariludo.engine.StackState
import com.bihariludo.engine.Transition
import com.bihariludo.engine.TurnPhase
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class BoardTokensHighlightTest {
    private val engine = GameEngine()

    @Test
    fun assigningHighlightsAllActivePlayerPiecesAndLegalOnesStronger() {
        val state = stateWithToken(withPieces(newState(), 0, 0, 10))
        val tokens = boardTokens(state, engine.legalActions(state))
        // Out gotti can use the 6: strong highlight.
        assertEquals(2, tokens.single { it.primary == PieceKey(0, 0) }.highlightLevel)
        // Base gottis can enter with the 6: strong highlight too.
        assertTrue(tokens.filter { it.owner == PlayerColor.RED && it.isBase }
            .all { it.highlightLevel == 2 })
        // Opponent pieces are never highlighted.
        assertTrue(tokens.filter { it.owner == PlayerColor.GREEN }
            .all { it.highlightLevel == 0 })
    }

    @Test
    fun illegalActivePieceStillGetsSoftHighlightWhileAssigning() {
        var state = withPieces(newState(), 0, 0, 54) // 6 overshoots home
        state = withPieces(state, 0, 1, 10)
        state = stateWithToken(state)
        val tokens = boardTokens(state, engine.legalActions(state))
        assertEquals(1, tokens.single { it.primary == PieceKey(0, 0) }.highlightLevel)
        assertEquals(2, tokens.single { it.primary == PieceKey(0, 1) }.highlightLevel)
    }

    @Test
    fun draggedValueHighlightsItsTargetsStrongest() {
        var state = withPieces(newState(), 0, 0, 54)
        state = withPieces(state, 0, 1, 10)
        state = stateWithToken(state)
        val tokens = boardTokens(state, engine.legalActions(state), hoverTokenId = 1)
        assertEquals(3, tokens.single { it.primary == PieceKey(0, 1) }.highlightLevel)
        assertEquals(3, tokens.single { it.primary == PieceKey(0, 2) }.highlightLevel)
        assertEquals(1, tokens.single { it.primary == PieceKey(0, 0) }.highlightLevel)
    }

    @Test
    fun returningGottisAreHiddenFromBaseUntilFlightEnds() {
        val before = withPieces(newState(), 1, 0, 20)
        val after = stateWithToken(before)
        assertTrue(boardTokens(after, engine.legalActions(after))
            .any { it.primary == PieceKey(1, 0) })
        assertTrue(boardTokens(after, engine.legalActions(after), returningKeys = setOf(PieceKey(1, 0)))
            .none { it.primary == PieceKey(1, 0) })
    }

    @Test
    fun homeLaneTokenFlagDrivesLargerDropZone() {
        var state = withPieces(newState(), 0, 0, 53)
        state = stateWithToken(state)
        val token = boardTokens(state, engine.legalActions(state)).single { it.primary == PieceKey(0, 0) }
        assertTrue(token.inHomeLane)
    }

    private fun newState(): GameState = (engine.newGame(
        NewGameConfig(
            gameId = "highlight-test",
            createdAtEpochMillis = 1,
            players = listOf(
                PlayerConfig("Red", PlayerColor.RED),
                PlayerConfig("Green", PlayerColor.GREEN),
            ),
            settings = RuleSettings(),
        ),
    ) as Transition.Applied).state

    private fun withPieces(state: GameState, playerId: Int, pieceIndex: Int, progress: Int): GameState =
        state.copy(
            players = state.players.map { player ->
                if (player.id != playerId) player else player.copy(
                    pieces = player.pieces.map { piece ->
                        if (piece.index != pieceIndex) piece else piece.copy(
                            progress = progress,
                            status = when {
                                progress < 0 -> PieceStatus.BASE
                                progress <= BoardTopology.LAST_RING_PROGRESS -> PieceStatus.TRACK
                                progress < BoardTopology.HOME_PROGRESS -> PieceStatus.HOME_PATH
                                else -> PieceStatus.HOME
                            },
                            stackId = null,
                        )
                    },
                )
            },
            stacks = emptyList<StackState>(),
        )

    private fun stateWithToken(state: GameState): GameState {
        val withToken = state.copy(
            activePlayerId = 0,
            turn = state.turn.copy(
                playerId = 0,
                phase = TurnPhase.AWAITING_ALLOCATION,
                tokens = listOf(DiceToken(1, 6)),
                openingAttemptActive = false,
                openingAttemptsRemaining = 0,
            ),
        )
        return withToken
    }
}
