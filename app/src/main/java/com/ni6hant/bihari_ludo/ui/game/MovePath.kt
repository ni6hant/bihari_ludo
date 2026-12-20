package com.ni6hant.bihari_ludo.ui.game

import com.bihariludo.engine.BoardCell
import com.bihariludo.engine.BoardTopology
import com.bihariludo.engine.PlayerColor

/** Converts an accepted move's progress interval into the squares it crosses. */
object MovePath {
    fun cells(color: PlayerColor, fromProgress: Int, toProgress: Int): List<BoardCell> {
        require(toProgress >= fromProgress)
        require(toProgress <= BoardTopology.HOME_PROGRESS)
        val first = if (fromProgress < 0) 0 else fromProgress + 1
        if (first > toProgress) return emptyList()
        return (first..toProgress).map { progress ->
            BoardTopology.cellForProgress(color, progress)
        }
    }
}
