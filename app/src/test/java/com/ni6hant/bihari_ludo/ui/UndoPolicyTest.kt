package com.ni6hant.bihari_ludo.ui

import com.bihariludo.engine.BoardTopology
import com.bihariludo.engine.GameEngine
import com.bihariludo.engine.GameState
import com.bihariludo.engine.LegalActionKind
import com.bihariludo.engine.NewGameConfig
import com.bihariludo.engine.PieceStatus
import com.bihariludo.engine.PlayerColor
import com.bihariludo.engine.PlayerConfig
import com.bihariludo.engine.RuleSettings
import com.bihariludo.engine.Transition
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class UndoPolicyTest {
    private val engine = GameEngine()

    @Test
    fun noUndoWhenThereWasNothingToChoose() {
        val move = com.bihariludo.engine.LegalAction(
            tokenId = 1,
            face = 4,
            kind = LegalActionKind.MOVE,
            targetPieceKeys = setOf(com.bihariludo.engine.PieceKey(0, 0)),
            fromProgress = 10,
            toProgress = 14,
        )
        assertFalse(UndoPolicy.canUndo(listOf(move)))
        assertFalse(UndoPolicy.canUndo(emptyList()))
    }

    @Test
    fun undoOfferedAfterAGenuineChoice() {
        val a = com.bihariludo.engine.LegalAction(
            tokenId = 1, face = 6, kind = LegalActionKind.MOVE,
            targetPieceKeys = setOf(com.bihariludo.engine.PieceKey(0, 0)),
            fromProgress = 10, toProgress = 16,
        )
        val b = a.copy(tokenId = 2, face = 2, toProgress = 12)
        assertTrue(UndoPolicy.canUndo(listOf(a, b)))
    }

    @Test
    fun undoIsBlockedWhenTheMoveEarnedTheMissedOpportunityMedal() {
        // Red can cut Green but moves another gotti instead.
        var state = newGame()
        state = withPiece(state, 0, 0, 0)
        state = withPiece(state, 0, 1, 10)
        val captureProgress = progressAtCell(
            PlayerColor.GREEN,
            (BoardTopology.startIndex(PlayerColor.RED) + 2) % BoardTopology.RING_SIZE,
        )
        state = withPiece(state, 1, 0, captureProgress)
        state = (engine.roll(state, 2) as Transition.Applied).state
        val after = (engine.applyAction(
            state,
            engine.legalActions(state).single { it.toProgress == 12 },
        ) as Transition.Applied).state
        assertTrue(UndoPolicy.earnedMissedOpportunity(state, after))
    }

    @Test
    fun undoIsAllowedAfterAnOrdinaryChoice() {
        var state = newGame()
        state = withPiece(state, 0, 0, 10)
        state = withPiece(state, 0, 1, 20)
        state = (engine.roll(state, 2) as Transition.Applied).state
        val after = (engine.applyAction(
            state,
            engine.legalActions(state).first { it.toProgress == 12 },
        ) as Transition.Applied).state
        assertFalse(UndoPolicy.earnedMissedOpportunity(state, after))
    }

    private fun newGame(): GameState = (engine.newGame(
        NewGameConfig(
            gameId = "undo-test",
            createdAtEpochMillis = 1,
            players = listOf(
                PlayerConfig("Red", PlayerColor.RED),
                PlayerConfig("Green", PlayerColor.GREEN),
            ),
            settings = RuleSettings(),
        ),
    ) as Transition.Applied).state.copy(
        turn = (engine.newGame(
            NewGameConfig(
                gameId = "undo-test",
                createdAtEpochMillis = 1,
                players = listOf(
                    PlayerConfig("Red", PlayerColor.RED),
                    PlayerConfig("Green", PlayerColor.GREEN),
                ),
                settings = RuleSettings(),
            ),
        ) as Transition.Applied).state.turn.copy(
            openingAttemptActive = false,
            openingAttemptsRemaining = 0,
        ),
    )

    private fun withPiece(state: GameState, playerId: Int, pieceIndex: Int, progress: Int): GameState =
        state.copy(
            players = state.players.map { player ->
                if (player.id != playerId) player else player.copy(
                    pieces = player.pieces.map { piece ->
                        if (piece.index != pieceIndex) piece else piece.copy(
                            progress = progress,
                            status = if (progress >= BoardTopology.HOME_PATH_START) {
                                PieceStatus.HOME_PATH
                            } else {
                                PieceStatus.TRACK
                            },
                            stackId = null,
                        )
                    },
                )
            },
            stacks = emptyList(),
        )

    private fun progressAtCell(color: PlayerColor, cell: Int): Int =
        (cell - BoardTopology.startIndex(color) + BoardTopology.RING_SIZE) % BoardTopology.RING_SIZE
}
