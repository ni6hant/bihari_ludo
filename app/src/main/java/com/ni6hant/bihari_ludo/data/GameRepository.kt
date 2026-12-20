package com.ni6hant.bihari_ludo.data

import com.bihariludo.engine.GameState
import java.io.File
import java.io.FileOutputStream
import java.nio.file.Files
import java.nio.file.StandardCopyOption

/**
 * App-private file persistence. It takes a directory rather than a Context so the
 * save/load/corruption behaviour is exercised by ordinary JVM tests.
 */
class GameRepository(
    private val directory: File,
    private val codec: GameSnapshotCodec = GameSnapshotCodec(),
) {
    private val file: File get() = File(directory, FILE_NAME)

    fun hasSavedGame(): Boolean = file.isFile

    fun save(state: GameState) {
        directory.mkdirs()
        val temp = File(directory, "$FILE_NAME.tmp")
        FileOutputStream(temp).use { output ->
            output.write(codec.encode(state).toByteArray(Charsets.UTF_8))
            output.fd.sync()
        }
        try {
            Files.move(
                temp.toPath(),
                file.toPath(),
                StandardCopyOption.REPLACE_EXISTING,
                StandardCopyOption.ATOMIC_MOVE,
            )
        } catch (_: Exception) {
            Files.move(temp.toPath(), file.toPath(), StandardCopyOption.REPLACE_EXISTING)
        }
    }

    /**
     * Returns null when there is no saved game. Corrupt or incompatible content is
     * preserved under a diagnostic name and returned as Invalid so the UI can offer
     * a safe discard/new-game choice instead of crashing.
     */
    fun load(): SnapshotDecodeResult? {
        if (!file.isFile) return null
        val text = try {
            file.readText(Charsets.UTF_8)
        } catch (_: Exception) {
            return SnapshotDecodeResult.Invalid("Saved game could not be read")
        }
        val result = codec.decode(text)
        if (result is SnapshotDecodeResult.Invalid) {
            val preserved = File(directory, "$FILE_NAME.corrupt-${System.currentTimeMillis()}")
            file.renameTo(preserved)
        }
        return result
    }

    fun deleteSavedGame() {
        if (file.exists()) file.delete()
    }

    companion object {
        const val FILE_NAME = "in_progress_game.bld"
    }
}
