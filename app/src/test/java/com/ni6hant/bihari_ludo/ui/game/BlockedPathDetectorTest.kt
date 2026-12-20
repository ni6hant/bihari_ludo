package com.ni6hant.bihari_ludo.ui.game

import com.bihariludo.engine.BoardTopology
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
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class BlockedPathDetectorTest {
    private val engine = GameEngine()

    @Test
    fun nonSixOnBaseGottiExplainsEntryRule() {
        val state = newState()
        val blocked = BlockedPathDetector.detect(state, tokenFace = 3, pieceKey = PieceKey(0, 0), id = 1)
        assertTrue(blocked?.reason?.contains("Only a 6") == true)
        assertEquals(BoardTopology.baseSlots(PlayerColor.RED)[0], blocked?.blockerCell)
    }

    @Test
    fun indivisibleStackValueExplainsDivisibility() {
        val cell = BoardTopology.ringIndexFor(PlayerColor.RED, 10)!!
        var state = withPiece(newState(), 0, 0, 10)
        state = state.copy(
            stacks = listOf(StackState(1, 0, cell, listOf(PieceKey(0, 0), PieceKey(0, 1)))),
            players = state.players.map { player ->
                if (player.id != 0) player else player.copy(
                    pieces = player.pieces.map { piece ->
                        if (piece.index == 1) piece.copy(
                            status = PieceStatus.TRACK, progress = 10, stackId = 1,
                        ) else piece.copy(stackId = 1)
                    },
                )
            },
        )
        val blocked = BlockedPathDetector.detect(state, tokenFace = 3, pieceKey = PieceKey(0, 0), id = 2)
        assertTrue(blocked?.reason?.contains("divisible by 2") == true)
    }

    @Test
    fun opponentStackAheadIsReportedWithPathCellsUpToBlocker() {
        val blockerCell = BoardTopology.ringIndexFor(PlayerColor.RED, 14)!!
        val greenProgress = (blockerCell - BoardTopology.startIndex(PlayerColor.GREEN) +
            BoardTopology.RING_SIZE) % BoardTopology.RING_SIZE
        var state = withPiece(newState(), 0, 0, 10)
        state = withPiece(state, 1, 0, greenProgress)
        state = withPiece(state, 1, 1, greenProgress)
        state = state.copy(
            stacks = listOf(StackState(1, 1, blockerCell, listOf(PieceKey(1, 0), PieceKey(1, 1)))),
        )
        val blocked = BlockedPathDetector.detect(state, tokenFace = 6, pieceKey = PieceKey(0, 0), id = 3)
        assertTrue(blocked?.reason?.contains("green stack of 2") == true)
        assertEquals(BoardTopology.ring[blockerCell], blocked?.blockerCell)
        assertEquals(
            BoardTopology.cellForProgress(PlayerColor.RED, 14),
            blocked?.cells?.last(),
        )
        assertEquals(4, blocked?.cells?.size)
    }

    @Test
    fun opponentGottiCrossIsDrawnOnItsOwnSquare() {
        // Green gotti deep in its own ring; the active Red player tries to
        // assign a value to it. The cross must land on the Green gotti's
        // actual square, not one mapped with Red's ring offset.
        var state = newState()
        state = withPiece(state, 1, 0, 30)
        val blocked = BlockedPathDetector.detect(state, tokenFace = 2, pieceKey = PieceKey(1, 0), id = 6)
        assertTrue(blocked?.reason?.contains("not red") == true)
        assertEquals(BoardTopology.ring[30], blocked?.blockerCell)
        assertEquals(1, blocked?.cells?.size)
    }

    @Test
    fun homeGottiExplainsItCannotMoveInsteadOfCrashing() {
        // Regression: dropping a value on a gotti that already reached home
        // used to build an empty path and call last() on it.
        val state = withPiece(newState(), 0, 0, 56)
        val blocked = BlockedPathDetector.detect(state, tokenFace = 1, pieceKey = PieceKey(0, 0), id = 5)
        assertTrue(blocked?.reason?.contains("reached home") == true)
        assertEquals(1, blocked?.cells?.size)
    }

    @Test
    fun overshootExplainsExactHomeRoll() {
        val state = withPiece(newState(), 0, 0, 54)
        val blocked = BlockedPathDetector.detect(state, tokenFace = 5, pieceKey = PieceKey(0, 0), id = 4)
        assertTrue(blocked?.reason?.contains("exact") == true)
    }

    private fun newState(): GameState = (engine.newGame(
        NewGameConfig(
            gameId = "blocked-test",
            createdAtEpochMillis = 1,
            players = listOf(
                PlayerConfig("Red", PlayerColor.RED),
                PlayerConfig("Green", PlayerColor.GREEN),
            ),
            settings = RuleSettings(),
        ),
    ) as Transition.Applied).state

    private fun withPiece(state: GameState, playerId: Int, pieceIndex: Int, progress: Int): GameState =
        state.copy(
            players = state.players.map { player ->
                if (player.id != playerId) player else player.copy(
                    pieces = player.pieces.map { piece ->
                        if (piece.index != pieceIndex) piece else piece.copy(
                            progress = progress,
                            status = when {
                                progress >= BoardTopology.HOME_PROGRESS -> PieceStatus.HOME
                                progress >= BoardTopology.HOME_PATH_START -> PieceStatus.HOME_PATH
                                progress >= 0 -> PieceStatus.TRACK
                                else -> PieceStatus.BASE
                            },
                        )
                    },
                )
            },
        )
}
