package com.bihariludo.engine

internal val testEngine = GameEngine()

internal fun newTestState(
    settings: RuleSettings = RuleSettings(),
    playerCount: Int = 4,
    hiddenAssignment: HiddenAssignment? = null,
    gameId: String = "test",
): GameState {
    val colors = PlayerColor.entries.take(playerCount)
    val result = testEngine.newGame(
        NewGameConfig(
            gameId = gameId,
            createdAtEpochMillis = 1_700_000_000_000,
            players = colors.mapIndexed { index, color -> PlayerConfig("Player $index", color) },
            settings = settings,
            hiddenAssignment = hiddenAssignment,
        ),
    )
    return (result as Transition.Applied).state
}

internal data class Placement(val playerId: Int, val pieceIndex: Int, val progress: Int)

internal fun GameState.withPieces(vararg placements: Placement): GameState {
    var players = this.players.map { player ->
        player.copy(pieces = player.pieces.map { it.copy(stackId = null) })
    }
    for (placement in placements) {
        players = players.map { player ->
            if (player.id != placement.playerId) player
            else player.copy(
                pieces = player.pieces.map { piece ->
                    if (piece.index != placement.pieceIndex) piece
                    else piece.copy(
                        progress = placement.progress,
                        status = statusFor(placement.progress),
                        stackId = null,
                    )
                },
            )
        }
    }
    return testEngine.normalizeStacks(copy(players = players, stacks = emptyList()))
}

internal fun progressAtCell(color: PlayerColor, cell: Int): Int {
    val progress = (cell - BoardTopology.startIndex(color) + BoardTopology.RING_SIZE) %
        BoardTopology.RING_SIZE
    require(progress in 0..BoardTopology.LAST_RING_PROGRESS) {
        "Ring cell $cell is not reachable as track progress for $color"
    }
    return progress
}

internal fun statusFor(progress: Int): PieceStatus = when {
    progress < 0 -> PieceStatus.BASE
    progress <= BoardTopology.LAST_RING_PROGRESS -> PieceStatus.TRACK
    progress < BoardTopology.HOME_PROGRESS -> PieceStatus.HOME_PATH
    else -> PieceStatus.HOME
}

/** Starts a clean, mid-game turn for [playerId] with opening privileges already used. */
internal fun GameState.startTurn(playerId: Int): GameState = copy(
    activePlayerId = playerId,
    players = players.map { it.copy(openingPrivilegeConsumed = true) },
    turn = TurnState(
        playerId = playerId,
        phase = TurnPhase.AWAITING_ROLL,
        message = "test turn",
    ),
)

internal fun GameState.roll(face: Int): GameState =
    (testEngine.roll(this, face) as Transition.Applied).state

internal fun GameState.rollResult(face: Int): Transition = testEngine.roll(this, face)

internal fun GameState.apply(action: LegalAction): GameState =
    (testEngine.applyAction(this, action) as Transition.Applied).state

internal fun GameState.actions(): List<LegalAction> = testEngine.legalActions(this)

internal fun GameState.playerPiece(playerId: Int, pieceIndex: Int): PieceState =
    player(playerId).pieces.first { it.index == pieceIndex }

internal fun GameState.stackAt(playerId: Int, cell: Int): StackState? =
    stacks.firstOrNull { it.ownerId == playerId && it.cell == cell }
