package com.ni6hant.bihari_ludo.data

import com.bihariludo.engine.DiceProfile
import com.bihariludo.engine.GameEngine
import com.bihariludo.engine.GameState
import com.bihariludo.engine.HiddenAssignment
import com.bihariludo.engine.HiddenRole
import com.bihariludo.engine.HiddenRoleEntry
import com.bihariludo.engine.LegalActionKind
import com.bihariludo.engine.NewGameConfig
import com.bihariludo.engine.PlayerColor
import com.bihariludo.engine.PlayerConfig
import com.bihariludo.engine.RuleSettings
import com.bihariludo.engine.Transition
import java.nio.file.Files
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class GameSnapshotCodecTest {
    private val engine = GameEngine()

    @Test
    fun complexInProgressStateRoundTrips() {
        val original = complexState()
        val codec = GameSnapshotCodec()
        val decoded = codec.decode(codec.encode(original))
        assertTrue(decoded is SnapshotDecodeResult.Valid)
        val restored = (decoded as SnapshotDecodeResult.Valid).state
        assertEquals(original, restored)
        assertNotNull(restored.turn.baseline)
        assertTrue(restored.stacks.isNotEmpty())
        assertNotNull(restored.hiddenAssignment)
        assertTrue(engine.validateState(restored).isEmpty())
    }

    @Test
    fun invalidVersionAndInvalidStateAreRejected() {
        val codec = GameSnapshotCodec()
        assertTrue(codec.decode("not a snapshot") is SnapshotDecodeResult.Invalid)

        val valid = complexState()
        val corrupt = valid.copy(
            players = valid.players.map { player ->
                if (player.id != 0) player
                else player.copy(
                    pieces = player.pieces.map { piece ->
                        if (piece.index == 0) piece.copy(progress = 99) else piece
                    },
                )
            },
        )
        assertTrue(codec.decode(codec.encode(corrupt)) is SnapshotDecodeResult.Invalid)
    }

    @Test
    fun repositorySavesLoadsAndDeletes() {
        val directory = Files.createTempDirectory("bihari-ludo-repo").toFile()
        val repository = GameRepository(directory)
        val state = complexState()
        assertFalse(repository.hasSavedGame())
        repository.save(state)
        assertTrue(repository.hasSavedGame())
        val loaded = repository.load()
        assertTrue(loaded is SnapshotDecodeResult.Valid)
        assertEquals(state, (loaded as SnapshotDecodeResult.Valid).state)
        repository.deleteSavedGame()
        assertFalse(repository.hasSavedGame())
    }

    @Test
    fun corruptSnapshotIsPreservedForDiagnosis() {
        val directory = Files.createTempDirectory("bihari-ludo-corrupt").toFile()
        directory.mkdirs()
        java.io.File(directory, GameRepository.FILE_NAME).writeText("broken snapshot")
        val repository = GameRepository(directory)
        val result = repository.load()
        assertTrue(result is SnapshotDecodeResult.Invalid)
        assertFalse(java.io.File(directory, GameRepository.FILE_NAME).exists())
        assertTrue(directory.listFiles()!!.any { it.name.contains(".corrupt-") })
    }

    private fun complexState(): GameState {
        val hidden = HiddenAssignment(
            listOf(
                HiddenRoleEntry(0, HiddenRole.ADVANTAGED),
                HiddenRoleEntry(1, HiddenRole.DISADVANTAGED),
            ),
        )
        var state = (engine.newGame(
            NewGameConfig(
                gameId = "roundtrip",
                createdAtEpochMillis = 1234,
                players = listOf(
                    PlayerConfig("Red", PlayerColor.RED),
                    PlayerConfig("Green", PlayerColor.GREEN),
                ),
                settings = RuleSettings(
                    diceProfile = DiceProfile.HIDDEN_ADVANTAGE,
                    freezeKiller = true,
                ),
                hiddenAssignment = hidden,
            ),
        ) as Transition.Applied).state

        // Two gottis sharing the spawn star are singles, never a stack, so
        // build the double on a plain square at progress 9, let turns pass
        // through Green's opening attempts, then end inside a six streak so
        // a rollback baseline is present alongside the stack.
        state = rollApplied(state, 6)
        state = applyFirst(state) { it.kind == LegalActionKind.ENTER_BASE }
        state = rollApplied(state, 6)
        state = applyFirst(state) {
            it.kind == LegalActionKind.MOVE && it.targetPieceKeys.any { key -> key.pieceIndex == 0 }
        }
        state = rollApplied(state, 3)
        state = applyFirst(state) { it.kind == LegalActionKind.MOVE }
        repeat(3) { state = rollApplied(state, 1) }
        state = rollApplied(state, 6)
        state = applyFirst(state) { it.kind == LegalActionKind.ENTER_BASE }
        state = rollApplied(state, 6)
        state = applyFirst(state) {
            it.kind == LegalActionKind.MOVE && it.targetPieceKeys.any { key -> key.pieceIndex == 1 }
        }
        state = rollApplied(state, 3)
        state = applyFirst(state) {
            it.kind == LegalActionKind.MOVE && it.targetPieceKeys.any { key -> key.pieceIndex == 1 }
        }
        repeat(3) { state = rollApplied(state, 1) }
        state = rollApplied(state, 6)
        return state
    }

    private fun rollApplied(state: GameState, face: Int): GameState =
        (engine.roll(state, face) as Transition.Applied).state

    private fun applyFirst(
        state: GameState,
        predicate: (com.bihariludo.engine.LegalAction) -> Boolean,
    ): GameState = (engine.applyAction(
        state,
        engine.legalActions(state).first(predicate),
    ) as Transition.Applied).state
}
