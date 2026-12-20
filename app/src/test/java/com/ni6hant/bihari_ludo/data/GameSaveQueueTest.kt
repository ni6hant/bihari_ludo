package com.ni6hant.bihari_ludo.data

import com.bihariludo.engine.GameEngine
import com.bihariludo.engine.NewGameConfig
import com.bihariludo.engine.PlayerColor
import com.bihariludo.engine.PlayerConfig
import com.bihariludo.engine.Transition
import java.nio.file.Files
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class GameSaveQueueTest {
    @Test
    fun writesNewestSnapshotAndDeletesOffMainThread() = runTest {
        val directory = Files.createTempDirectory("save-queue").toFile()
        val repository = GameRepository(directory)
        val dispatcher = StandardTestDispatcher(testScheduler)
        var error: String? = null
        val queue = GameSaveQueue(repository, this, dispatcher) { error = it }
        val state = (GameEngine().newGame(
            NewGameConfig(
                gameId = "queue",
                createdAtEpochMillis = 1,
                players = listOf(
                    PlayerConfig("Red", PlayerColor.RED),
                    PlayerConfig("Blue", PlayerColor.BLUE),
                ),
            ),
        ) as Transition.Applied).state

        queue.save(state)
        advanceUntilIdle()
        assertTrue("snapshot file should exist", repository.hasSavedGame())
        val loaded = repository.load()
        assertTrue("snapshot should be valid but was $loaded", loaded is SnapshotDecodeResult.Valid)

        queue.delete()
        advanceUntilIdle()
        assertFalse("snapshot should be deleted", repository.hasSavedGame())
        assertTrue("unexpected save error: $error", error == null)
        queue.close()
        advanceUntilIdle()
    }
}
