package com.bihariludo.engine

/** A square on the 15 x 15 board grid. */
data class BoardCell(val row: Int, val col: Int)

/**
 * Standard cross-shaped Ludo topology used by the app.
 *
 * Every colour is described by the same [Seat] blueprint, derived from its arm
 * on the board: base corner, home-lane cells, centre marker and spawn index are
 * all computed, never hand-written per colour. The 52-cell ring runs clockwise
 * in play order; each player walks 51 ring cells (progress 0..50), then five
 * home-lane cells (51..55), then home (56). Start cells are spaced 13 cells apart
 * and are safe, together with the cell eight steps after every start.
 *
 * The board is parameterised by [ring] and the per-colour seats, so another
 * shape (for example a hexagon) only needs a new ring/grid definition and more
 * seats - the rules engine itself has no four-colour assumptions.
 */
object BoardTopology {
    const val GRID_SIZE = 15
    const val RING_SIZE = 52
    const val LAST_RING_PROGRESS = 50
    const val HOME_PATH_START = 51
    /**
     * Home is progress 56: the home lane is five squares (51..55) and the
     * 56th step lands in the centre triangle. The lane's last square (55) is
     * the last box outside the triangle, so a gotti three boxes from home
     * needs exactly a 3.
     */
    const val HOME_PROGRESS = 56
    const val PIECES_PER_PLAYER = 4

    private const val CENTRE = 7

    /** One colour's complete geometry. All colours use this exact shape. */
    data class Seat(
        val color: PlayerColor,
        /** Arm index, clockwise from the bottom arm. */
        val arm: Int,
        val startIndex: Int,
        val baseOrigin: BoardCell,
        val homeLane: List<BoardCell>,
        val homeMarker: BoardCell,
    ) {
        /** Ring index of the arm-tip square that turns into this home lane. */
        val homeEntryRingIndex: Int get() = (startIndex + LAST_RING_PROGRESS) % RING_SIZE
        val pakkiIndex: Int get() = (startIndex + 8) % RING_SIZE
    }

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

    /** Ring in clockwise movement order. Turn order is independent of movement direction. */
    val ring: List<BoardCell> = clockwiseCoordinates

    /** Arm direction from the centre, clockwise from the bottom arm. */
    private val armDirections: List<BoardCell> = listOf(
        BoardCell(1, 0), BoardCell(0, 1), BoardCell(-1, 0), BoardCell(0, -1),
    )

    /** Base-yard top-left corner for each arm, clockwise from the bottom arm. */
    private val baseCorners: List<BoardCell> = listOf(
        BoardCell(9, 0), BoardCell(9, 9), BoardCell(0, 9), BoardCell(0, 0),
    )

    /** Five lane cells running from the arm tip toward the centre. */
    private fun laneFor(arm: Int): List<BoardCell> = when (arm % 4) {
        0 -> (13 downTo 9).map { BoardCell(it, CENTRE) }
        1 -> (13 downTo 9).map { BoardCell(CENTRE, it) }
        2 -> (1..5).map { BoardCell(it, CENTRE) }
        else -> (1..5).map { BoardCell(CENTRE, it) }
    }

    /**
     * Every colour's seat, built by the same code path. The spawn index is
     * derived from the lane: find the ring square next to the lane entrance
     * (the arm tip, progress 50) and step back 50 ring cells.
     */
    val seats: List<Seat> = turnOrder.mapIndexed { arm, color ->
        val lane = laneFor(arm)
        val entrance = lane.first()
        // The entrance touches three ring squares (the arm's cross); the tip
        // is the one on the lane's own axis (progress 50).
        val vertical = entrance.col == CENTRE
        val tipIndex = ring.indexOfFirst { cell ->
            val adjacent = kotlin.math.abs(cell.row - entrance.row) +
                kotlin.math.abs(cell.col - entrance.col) == 1
            val onAxis = if (vertical) cell.col == CENTRE else cell.row == CENTRE
            adjacent && onAxis
        }
        require(tipIndex >= 0) { "No ring tip next to $entrance" }
        val start = ((tipIndex - LAST_RING_PROGRESS) % RING_SIZE + RING_SIZE) % RING_SIZE
        val direction = armDirections[arm % armDirections.size]
        Seat(
            color = color,
            arm = arm,
            startIndex = start,
            baseOrigin = baseCorners[arm % baseCorners.size],
            homeLane = lane,
            homeMarker = BoardCell(CENTRE + direction.row, CENTRE + direction.col),
        )
    }

    private val seatByColor: Map<PlayerColor, Seat> = seats.associateBy { it.color }

    fun seat(color: PlayerColor): Seat = seatByColor.getValue(color)

    val seatCount: Int get() = seats.size

    init {
        require(ring.size == RING_SIZE)
        require(ring.distinct().size == RING_SIZE)
        require(seats.map { it.startIndex }.distinct().size == seats.size)
        require(seats.map { it.baseOrigin }.distinct().size == seats.size)
        require(seats.map { it.homeMarker }.distinct().size == seats.size)
    }

    /** Safe/rest star eight cells clockwise from the home-spawn star. */
    fun pakkiIndex(color: PlayerColor): Int = seat(color).pakkiIndex

    val safeRingIndices: Set<Int> = seats
        .flatMap { seat -> listOf(seat.startIndex, seat.pakkiIndex) }
        .toSet()

    fun startIndex(color: PlayerColor): Int = seat(color).startIndex

    fun ringIndexFor(color: PlayerColor, progress: Int): Int? {
        if (progress !in 0..LAST_RING_PROGRESS) return null
        return (startIndex(color) + progress) % RING_SIZE
    }

    fun isSafeRingIndex(index: Int): Boolean = index in safeRingIndices

    /** Ring tip square each colour turns from into its home lane (progress 50). */
    fun homeEntryCell(color: PlayerColor): BoardCell =
        ring[seat(color).homeEntryRingIndex]

    /**
     * Ring index of the diagonal inner-corner turn closest to [color]'s base.
     * The ring has exactly one diagonal transition per base corner; this
     * returns the cell just before the turn so the direction arrow can be
     * drawn from [ring] of this index to the next ring cell.
     */
    fun cornerTurnIndex(color: PlayerColor): Int {
        val origin = baseOrigin(color)
        return (0 until RING_SIZE).minBy { index ->
            val before = ring[index]
            val after = ring[(index + 1) % RING_SIZE]
            val isTurn = before.row != after.row && before.col != after.col
            if (!isTurn) {
                Int.MAX_VALUE
            } else {
                val midRow = (before.row + after.row) / 2f
                val midCol = (before.col + after.col) / 2f
                val dRow = midRow - (origin.row + 2.5f)
                val dCol = midCol - (origin.col + 2.5f)
                (dRow * dRow + dCol * dCol).toInt()
            }
        }
    }

    /** True where a double/triple/quadruple may exist: a non-star ring square only. */
    fun canFormStack(color: PlayerColor, progress: Int): Boolean {
        if (progress !in 0..LAST_RING_PROGRESS) return false
        val cell = ringIndexFor(color, progress) ?: return false
        return !isSafeRingIndex(cell)
    }

    /** Progress values of the home lane, where stacks always break. */
    val homeLaneProgress: IntRange = HOME_PATH_START..(HOME_PROGRESS - 1)

    fun isSafe(color: PlayerColor, progress: Int): Boolean {
        val index = ringIndexFor(color, progress) ?: return progress > LAST_RING_PROGRESS
        return isSafeRingIndex(index)
    }

    /**
     * Five cells leading from just inside the arm tip to the edge of the
     * centre triangle. The centre marker cell is home itself, so no lane box
     * sits inside the triangle.
     */
    fun homeLane(color: PlayerColor): List<BoardCell> = seat(color).homeLane

    /**
     * Four yard slots used to show pieces that are still in the base. They sit
     * one cell inside the base's inner rounded square (rather than on the
     * outer edge), so gottis wait inside the yard's inner rectangle.
     */
    fun baseSlots(color: PlayerColor): List<BoardCell> {
        val origin = baseOrigin(color)
        return listOf(
            BoardCell(origin.row + 1, origin.col + 1),
            BoardCell(origin.row + 1, origin.col + 4),
            BoardCell(origin.row + 4, origin.col + 1),
            BoardCell(origin.row + 4, origin.col + 4),
        )
    }

    fun baseOrigin(color: PlayerColor): BoardCell = seat(color).baseOrigin

    /** Cluster cell inside each centre triangle where home gottis are shown. */
    fun homeMarkerCell(color: PlayerColor): BoardCell = seat(color).homeMarker

    fun cellFor(color: PlayerColor, piece: PieceState): BoardCell {
        return when (piece.status) {
            PieceStatus.BASE -> baseSlots(color)[piece.index]
            PieceStatus.TRACK -> ring[ringIndexFor(color, piece.progress)!!]
            PieceStatus.HOME_PATH -> homeLane(color)[piece.progress - HOME_PATH_START]
            PieceStatus.HOME -> homeMarkerCell(color)
        }
    }

    /** Board square for a non-base progress value, used by movement previews. */
    fun cellForProgress(color: PlayerColor, progress: Int): BoardCell = when {
        progress <= LAST_RING_PROGRESS -> ring[ringIndexFor(color, progress)!!]
        progress < HOME_PROGRESS -> homeLane(color)[progress - HOME_PATH_START]
        else -> homeMarkerCell(color)
    }
}
