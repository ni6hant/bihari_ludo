package com.bihariludo.engine

/** A square on the 15 x 15 board grid. */
data class BoardCell(val row: Int, val col: Int)

/**
 * Standard cross-shaped Ludo topology used by the app.
 *
 * The 52-cell ring runs in play order Red -> Blue -> Yellow -> Green on a
 * 15 x 15 board. Each player walks 51 ring cells (progress 0..50), then six
 * home-lane cells (51..56), then home (57). Start cells are spaced 13 cells apart
 * and are also safe cells, together with the cell eight steps after every start.
 * This is a documented board convention, not a Bihari-specific rule.
 */
object BoardTopology {
    const val GRID_SIZE = 15
    const val RING_SIZE = 52
    const val LAST_RING_PROGRESS = 50
    const val HOME_PATH_START = 51
    const val HOME_PROGRESS = 57
    const val PIECES_PER_PLAYER = 4

    /** Fixed board turn order. Player seating is sorted into this order at game start. */
    val turnOrder: List<PlayerColor> = listOf(
        PlayerColor.RED,
        PlayerColor.BLUE,
        PlayerColor.YELLOW,
        PlayerColor.GREEN,
    )

    private val clockwiseCoordinates: List<BoardCell> = listOf(
        BoardCell(6, 1), BoardCell(6, 2), BoardCell(6, 3), BoardCell(6, 4), BoardCell(6, 5),
        BoardCell(5, 6), BoardCell(4, 6), BoardCell(3, 6), BoardCell(2, 6), BoardCell(1, 6),
        BoardCell(0, 6), BoardCell(0, 7), BoardCell(0, 8), BoardCell(1, 8), BoardCell(2, 8),
        BoardCell(3, 8), BoardCell(4, 8), BoardCell(5, 8), BoardCell(6, 9), BoardCell(6, 10),
        BoardCell(6, 11), BoardCell(6, 12), BoardCell(6, 13), BoardCell(6, 14), BoardCell(7, 14),
        BoardCell(8, 14), BoardCell(8, 13), BoardCell(8, 12), BoardCell(8, 11), BoardCell(8, 10),
        BoardCell(8, 9), BoardCell(9, 8), BoardCell(10, 8), BoardCell(11, 8), BoardCell(12, 8),
        BoardCell(13, 8), BoardCell(14, 8), BoardCell(14, 7), BoardCell(14, 6), BoardCell(13, 6),
        BoardCell(12, 6), BoardCell(11, 6), BoardCell(10, 6), BoardCell(9, 6), BoardCell(8, 5),
        BoardCell(8, 4), BoardCell(8, 3), BoardCell(8, 2), BoardCell(8, 1), BoardCell(8, 0),
        BoardCell(7, 0), BoardCell(6, 0),
    )

    /** Ring in play direction, so increasing progress follows the board turn order. */
    val ring: List<BoardCell> = clockwiseCoordinates.asReversed()

    init {
        require(ring.size == RING_SIZE)
        require(ring.distinct().size == RING_SIZE)
    }

    /**
     * Starts are aligned so that a piece's 51st ring cell is adjacent to its home
     * lane and the four starts are 13 apart in Red -> Blue -> Yellow -> Green order.
     */
    private val startIndices: Map<PlayerColor, Int> = mapOf(
        PlayerColor.RED to 12,
        PlayerColor.BLUE to 25,
        PlayerColor.YELLOW to 38,
        PlayerColor.GREEN to 51,
    )

    /** The rest/Pakki star sits eight cells behind the home-spawn star. */
    fun pakkiIndex(color: PlayerColor): Int =
        (startIndex(color) - 8 + RING_SIZE) % RING_SIZE

    val safeRingIndices: Set<Int> = turnOrder
        .flatMap { color -> listOf(startIndex(color), pakkiIndex(color)) }
        .toSet()

    fun startIndex(color: PlayerColor): Int = startIndices.getValue(color)

    fun ringIndexFor(color: PlayerColor, progress: Int): Int? {
        if (progress !in 0..LAST_RING_PROGRESS) return null
        return (startIndex(color) + progress) % RING_SIZE
    }

    fun isSafeRingIndex(index: Int): Boolean = index in safeRingIndices

    fun isSafe(color: PlayerColor, progress: Int): Boolean {
        val index = ringIndexFor(color, progress) ?: return progress > LAST_RING_PROGRESS
        return isSafeRingIndex(index)
    }

    /**
     * Six cells leading from just inside the arm tip to the centre. The
     * tip-middle cell remains part of the shared ring, avoiding a ring/home
     * overlap.
     */
    fun homeLane(color: PlayerColor): List<BoardCell> = when (color) {
        PlayerColor.RED -> (1..6).map { BoardCell(7, it) }
        PlayerColor.GREEN -> (1..6).map { BoardCell(it, 7) }
        PlayerColor.YELLOW -> (13 downTo 8).map { BoardCell(7, it) }
        PlayerColor.BLUE -> (13 downTo 8).map { BoardCell(it, 7) }
    }

    /** Four yard slots used to show pieces that are still in the base. */
    fun baseSlots(color: PlayerColor): List<BoardCell> = when (color) {
        PlayerColor.RED -> listOf(BoardCell(10, 1), BoardCell(10, 4), BoardCell(13, 1), BoardCell(13, 4))
        PlayerColor.BLUE -> listOf(BoardCell(10, 10), BoardCell(10, 13), BoardCell(13, 10), BoardCell(13, 13))
        PlayerColor.YELLOW -> listOf(BoardCell(1, 10), BoardCell(1, 13), BoardCell(4, 10), BoardCell(4, 13))
        PlayerColor.GREEN -> listOf(BoardCell(1, 1), BoardCell(1, 4), BoardCell(4, 1), BoardCell(4, 4))
    }

    fun baseOrigin(color: PlayerColor): BoardCell = when (color) {
        PlayerColor.RED -> BoardCell(9, 0)
        PlayerColor.BLUE -> BoardCell(9, 9)
        PlayerColor.YELLOW -> BoardCell(0, 9)
        PlayerColor.GREEN -> BoardCell(0, 0)
    }

    /** Cluster cell inside each centre triangle where home gottis are shown. */
    fun homeMarkerCell(color: PlayerColor): BoardCell = when (color) {
        PlayerColor.RED -> BoardCell(7, 6)
        PlayerColor.GREEN -> BoardCell(6, 7)
        PlayerColor.YELLOW -> BoardCell(7, 8)
        PlayerColor.BLUE -> BoardCell(8, 7)
    }

    fun cellFor(color: PlayerColor, piece: PieceState): BoardCell {
        return when (piece.status) {
            PieceStatus.BASE -> baseSlots(color)[piece.index]
            PieceStatus.TRACK -> ring[ringIndexFor(color, piece.progress)!!]
            PieceStatus.HOME_PATH -> homeLane(color)[piece.progress - HOME_PATH_START]
            PieceStatus.HOME -> homeMarkerCell(color)
        }
    }
}
