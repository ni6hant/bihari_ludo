package com.bihariludo.engine

/**
 * Deterministic Ludo rules engine. It has no Android dependencies and is the
 * single authority for legality and state transitions.
 */
class GameEngine(
    private val stampPolicy: StampPolicy = CaptureWholeStackStampPolicy,
    private val openingPolicy: OpeningAttemptPolicy = ThreeIndividualOpeningAttempts,
) {
    fun newGame(config: NewGameConfig): Transition {
        if (config.players.size !in 2..4) {
            return Transition.Rejected("A game needs 2 to 4 players")
        }
        if (config.players.map { it.color }.distinct().size != config.players.size) {
            return Transition.Rejected("Every player must have a distinct colour")
        }
        if (config.gameId.isBlank()) {
            return Transition.Rejected("A game id is required")
        }
        val hidden = config.hiddenAssignment
        if (config.settings.diceProfile == DiceProfile.HIDDEN_ADVANTAGE) {
            val ids = config.players.indices.toList()
            val assignmentIds = hidden?.entries?.map { it.playerId }?.sorted()
            if (hidden == null || assignmentIds != ids) {
                return Transition.Rejected("Hidden Advantage requires one assignment for every player")
            }
            if (hidden.entries.none { it.role == HiddenRole.ADVANTAGED } ||
                hidden.entries.none { it.role == HiddenRole.DISADVANTAGED }
            ) {
                return Transition.Rejected("Hidden Advantage needs both an advantaged and disadvantaged role")
            }
        } else if (hidden != null) {
            return Transition.Rejected("A hidden assignment may only exist for the Hidden Advantage profile")
        }

        val players = config.players.mapIndexed { index, playerConfig ->
            PlayerState(
                id = index,
                name = playerConfig.name.trim().ifBlank { "${playerConfig.color.name.lowercase().replaceFirstChar { it.uppercase() }} Player" },
                color = playerConfig.color,
                pieces = (0 until BoardTopology.PIECES_PER_PLAYER).map { pieceIndex ->
                    PieceState(ownerId = index, index = pieceIndex)
                },
            )
        }
        val first = players.first()
        val opening = openingPolicy.isEligible(first)
        val initialState = GameState(
            gameId = config.gameId,
            createdAtEpochMillis = config.createdAtEpochMillis,
            players = players,
            activePlayerId = first.id,
            settings = config.settings,
            turn = TurnState(
                playerId = first.id,
                phase = TurnPhase.AWAITING_ROLL,
                openingAttemptsRemaining = if (opening) openingPolicy.attemptCount else 0,
                openingAttemptActive = opening,
                message = "${first.name}'s turn",
            ),
            hiddenAssignment = hidden,
        )
        val withEvent = appendEvent(
            initialState,
            GameEventType.GAME_STARTED,
            first.id,
            "${first.name} starts. ${if (opening) "Three opening attempts available." else ""}",
        )
        return Transition.Applied(withEvent)
    }

    fun legalActions(state: GameState): List<LegalAction> {
        if (state.phase != GamePhase.PLAYING) return emptyList()
        if (state.turn.phase == TurnPhase.GAME_OVER) return emptyList()
        val player = state.activePlayer
        val actions = mutableListOf<LegalAction>()
        for (token in state.turn.tokens) {
            if (token.face == 6) {
                enterBaseAction(state, player, token)?.let(actions::add)
            }
            for (formation in formations(state).filter { it.ownerId == player.id }) {
                moveAction(state, player, formation, token)?.let(actions::add)
            }
        }
        return actions
    }

    fun roll(state: GameState, face: Int, metadata: RollMetadata = RollMetadata()): Transition {
        if (face !in 1..6) return Transition.Rejected("A die has faces 1 to 6")
        if (state.phase != GamePhase.PLAYING) return Transition.Rejected("The game is over")
        val canRoll = state.turn.phase == TurnPhase.AWAITING_ROLL ||
            (state.turn.phase == TurnPhase.AWAITING_ALLOCATION && state.turn.extraRollsAvailable > 0)
        if (!canRoll) return Transition.Rejected("A roll is not expected right now")

        var current = state
        val playerId = current.turn.playerId
        val playerName = current.activePlayer.name

        // Capture the baseline before the roll record and before any six effect.
        if (face == 6 && current.settings.threeSixesEnabled &&
            current.turn.consecutiveSixes == 0 && current.turn.baseline == null
        ) {
            current = current.copy(turn = current.turn.copy(baseline = captureBaseline(current)))
        }

        // This roll consumes one previously earned extra roll, if any.
        if (current.turn.extraRollsAvailable > 0) {
            current = current.copy(
                turn = current.turn.copy(extraRollsAvailable = current.turn.extraRollsAvailable - 1),
            )
        }
        current = recordRoll(current, face, metadata)
        current = current.copy(turn = current.turn.copy(lastRoll = face))

        if (current.turn.openingAttemptActive) {
            val attemptsLeft = (current.turn.openingAttemptsRemaining - 1).coerceAtLeast(0)
            current = current.copy(turn = current.turn.copy(openingAttemptsRemaining = attemptsLeft))
            if (face != 6) {
                current = appendEvent(
                    current,
                    GameEventType.OPENING,
                    playerId,
                    if (attemptsLeft > 0) "No six. $attemptsLeft opening attempt(s) left."
                    else "No six. Opening attempts exhausted.",
                )
                if (attemptsLeft > 0) return Transition.Applied(current)
                current = consumeOpeningPrivilege(current)
                return Transition.Applied(passTurn(current))
            }
            current = consumeOpeningPrivilege(current)
            current = appendEvent(current, GameEventType.OPENING, playerId, "Opening six! Move a piece out.")
        }

        if (face == 6) {
            val consecutive = current.turn.consecutiveSixes + 1
            if (current.settings.threeSixesEnabled && consecutive >= 3 && current.turn.baseline != null) {
                val baseline = current.turn.baseline!!
                current = restoreBaseline(current, baseline)
                current = markRollsVoided(current, baseline.rollHistorySize)
                current = appendEvent(
                    current,
                    GameEventType.THREE_SIXES,
                    playerId,
                    "Three consecutive sixes. The whole sequence is void.",
                )
                return Transition.Applied(passTurn(current))
            }
            current = current.copy(
                turn = current.turn.copy(
                    consecutiveSixes = consecutive,
                    tokens = current.turn.tokens + DiceToken(current.turn.nextTokenId, 6),
                    nextTokenId = current.turn.nextTokenId + 1,
                    extraRollsAvailable = current.turn.extraRollsAvailable + 1,
                ),
            )
            current = appendEvent(current, GameEventType.ROLL, playerId, "$playerName rolled 6.")
        } else {
            current = current.copy(
                turn = current.turn.copy(
                    consecutiveSixes = 0,
                    baseline = null,
                    tokens = current.turn.tokens + DiceToken(current.turn.nextTokenId, face),
                    nextTokenId = current.turn.nextTokenId + 1,
                ),
            )
            current = appendEvent(current, GameEventType.ROLL, playerId, "$playerName rolled $face.")
        }

        return Transition.Applied(settleSequence(current))
    }

    fun applyAction(state: GameState, action: LegalAction): Transition {
        if (state.phase != GamePhase.PLAYING) return Transition.Rejected("The game is over")
        if (state.turn.playerId != state.activePlayerId) {
            return Transition.Rejected("Turn ownership is inconsistent")
        }
        val legal = legalActions(state)
        if (action !in legal) return Transition.Rejected("That allocation is no longer legal")
        val token = state.turn.tokens.firstOrNull { it.id == action.tokenId }
            ?: return Transition.Rejected("That dice value is not available")
        val player = state.activePlayer

        var current = when (action.kind) {
            LegalActionKind.ENTER_BASE -> applyBaseEntry(state, action, player)
            LegalActionKind.MOVE -> applyMove(state, action, player)
        }
        current = current.copy(
            turn = current.turn.copy(tokens = current.turn.tokens.filterNot { it.id == token.id }),
        )
        current = normalizeStacks(current)

        val finished = current.player(player.id)
        if (finished.pieces.all { it.status == PieceStatus.HOME }) {
            val won = current.copy(
                phase = GamePhase.GAME_OVER,
                winnerPlayerId = finished.id,
                turn = current.turn.copy(phase = TurnPhase.GAME_OVER, message = "${finished.name} wins!"),
            )
            return Transition.Applied(appendEvent(won, GameEventType.GAME_OVER, finished.id, "${finished.name} wins!"))
        }
        return Transition.Applied(settleSequence(current))
    }

    fun validateState(state: GameState): List<String> {
        val errors = mutableListOf<String>()
        if (state.stateVersion != 2) errors += "Unsupported state version ${state.stateVersion}"
        if (state.players.size !in 2..4) errors += "Player count must be 2..4"
        if (state.players.map { it.id }.distinct().size != state.players.size) errors += "Duplicate player ids"
        if (state.players.map { it.color }.distinct().size != state.players.size) errors += "Duplicate player colours"
        if (state.players.none { it.id == state.activePlayerId }) errors += "Unknown active player"
        if (state.turn.playerId != state.activePlayerId) errors += "Turn player is not active player"

        val allKeys = mutableSetOf<PieceKey>()
        for (player in state.players) {
            if (player.pieces.size != BoardTopology.PIECES_PER_PLAYER) {
                errors += "Player ${player.id} must have four pieces"
            }
            for (piece in player.pieces) {
                if (piece.ownerId != player.id) errors += "Piece owner mismatch for ${piece.key}"
                if (!allKeys.add(piece.key)) errors += "Duplicate piece ${piece.key}"
                when (piece.status) {
                    PieceStatus.BASE -> if (piece.progress != -1) errors += "Base piece has progress"
                    PieceStatus.TRACK -> if (piece.progress !in 0..BoardTopology.LAST_RING_PROGRESS) errors += "Track piece progress out of range"
                    PieceStatus.HOME_PATH -> if (piece.progress !in BoardTopology.HOME_PATH_START until BoardTopology.HOME_PROGRESS) errors += "Home-path progress out of range"
                    PieceStatus.HOME -> if (piece.progress != BoardTopology.HOME_PROGRESS) errors += "Home piece progress is wrong"
                }
            }
        }

        val stackMembers = mutableSetOf<PieceKey>()
        for (stack in state.stacks) {
            if (stack.rank !in 2..4) errors += "Invalid stack rank ${stack.rank}"
            if (!state.settings.isStackSizeEnabled(stack.rank)) errors += "Disabled stack size ${stack.rank}"
            for (key in stack.pieceKeys) {
                if (!stackMembers.add(key)) errors += "Piece $key is in more than one stack"
                val piece = state.players.firstOrNull { it.id == key.playerId }?.pieces?.firstOrNull { it.index == key.pieceIndex }
                if (piece == null) {
                    errors += "Stack references unknown piece $key"
                } else {
                    if (piece.status != PieceStatus.TRACK) errors += "Stacked piece $key is not on track"
                    val cell = BoardTopology.ringIndexFor(state.player(piece.ownerId).color, piece.progress)
                    if (cell != stack.cell) errors += "Stacked piece $key is on the wrong cell"
                    if (piece.stackId != stack.id) errors += "Stacked piece $key has stale stack id"
                }
            }
        }
        for (player in state.players) {
            for (piece in player.pieces) {
                if (piece.status == PieceStatus.TRACK && piece.stackId != null && piece.key !in stackMembers) {
                    errors += "Piece ${piece.key} points to a missing stack"
                }
            }
        }

        if (state.turn.tokens.map { it.id }.distinct().size != state.turn.tokens.size) errors += "Duplicate dice token ids"
        if (state.turn.tokens.any { it.face !in 1..6 }) errors += "Invalid dice token face"
        if (state.settings.diceProfile == DiceProfile.HIDDEN_ADVANTAGE) {
            val assignment = state.hiddenAssignment
            if (assignment == null) {
                errors += "Hidden profile has no assignment"
            } else if (assignment.entries.map { it.playerId }.sorted() != state.players.map { it.id }.sorted()) {
                errors += "Hidden assignment does not cover every player exactly once"
            }
        } else if (state.hiddenAssignment != null) {
            errors += "Hidden assignment exists for a non-hidden profile"
        }

        if (state.phase == GamePhase.GAME_OVER) {
            val winner = state.winnerPlayerId
            if (winner == null || state.players.none { it.id == winner }) {
                errors += "Finished game has no valid winner"
            } else if (state.player(winner).pieces.any { it.status != PieceStatus.HOME }) {
                errors += "Winner has not brought every piece home"
            }
        } else if (state.winnerPlayerId != null) {
            errors += "Winner set while game is still playing"
        }
        return errors
    }

    private data class Formation(
        val ownerId: Int,
        val progress: Int,
        val stackId: Int?,
        val pieceKeys: List<PieceKey>,
    ) {
        val rank: Int get() = pieceKeys.size
        val isStack: Boolean get() = stackId != null
    }

    private data class CaptureResult(
        val state: GameState,
        val capturedCount: Int,
        val capturedAStack: Boolean,
    )

    private fun captureBaseline(state: GameState): TurnBaseline = TurnBaseline(
        players = state.players,
        stacks = state.stacks,
        tokens = state.turn.tokens,
        nextTokenId = state.turn.nextTokenId,
        extraRollsAvailable = state.turn.extraRollsAvailable,
        pendingBonuses = state.turn.pendingBonuses,
        nextBonusId = state.turn.nextBonusId,
        frozenPieceKeys = state.turn.frozenPieceKeys,
        consecutiveSixes = state.turn.consecutiveSixes,
        openingAttemptsRemaining = state.turn.openingAttemptsRemaining,
        openingAttemptActive = state.turn.openingAttemptActive,
        rollHistorySize = state.rollHistory.size,
    )

    private fun restoreBaseline(state: GameState, baseline: TurnBaseline): GameState {
        val consumedNow = state.players.associate { it.id to it.openingPrivilegeConsumed }
        val restoredPlayers = baseline.players.map { player ->
            player.copy(
                openingPrivilegeConsumed = player.openingPrivilegeConsumed ||
                    consumedNow[player.id] == true,
            )
        }
        return state.copy(
            players = restoredPlayers,
            stacks = baseline.stacks,
            turn = state.turn.copy(
                baseline = null,
                tokens = baseline.tokens,
                nextTokenId = baseline.nextTokenId,
                extraRollsAvailable = baseline.extraRollsAvailable,
                pendingBonuses = baseline.pendingBonuses,
                nextBonusId = baseline.nextBonusId,
                frozenPieceKeys = baseline.frozenPieceKeys,
                consecutiveSixes = baseline.consecutiveSixes,
                openingAttemptsRemaining = baseline.openingAttemptsRemaining,
                openingAttemptActive = false,
            ),
        )
    }

    private fun markRollsVoided(state: GameState, fromIndex: Int): GameState =
        state.copy(
            rollHistory = state.rollHistory.mapIndexed { index, record ->
                if (index >= fromIndex) record.copy(voidedByThreeSixes = true) else record
            },
        )

    private fun recordRoll(state: GameState, face: Int, metadata: RollMetadata): GameState {
        val record = DiceRollRecord(
            sequence = state.rollHistory.size + 1,
            playerId = state.turn.playerId,
            face = face,
            profile = state.settings.diceProfile,
            gestureIntensity = metadata.gestureIntensity,
            gestureDurationMs = metadata.gestureDurationMs,
            auditId = metadata.auditId,
        )
        return state.copy(rollHistory = state.rollHistory + record)
    }

    private fun consumeOpeningPrivilege(state: GameState): GameState {
        val playerId = state.turn.playerId
        return state.copy(
            players = state.players.map {
                if (it.id == playerId) it.copy(openingPrivilegeConsumed = true) else it
            },
            turn = state.turn.copy(openingAttemptActive = false, openingAttemptsRemaining = 0),
        )
    }

    private fun passTurn(state: GameState): GameState {
        if (state.phase == GamePhase.GAME_OVER) return state
        var players = state.players
        if (state.turn.openingAttemptActive) {
            players = players.map {
                if (it.id == state.turn.playerId) it.copy(openingPrivilegeConsumed = true) else it
            }
        }
        val currentIndex = players.indexOfFirst { it.id == state.turn.playerId }
        val next = players[(currentIndex + 1) % players.size]
        val opening = openingPolicy.isEligible(next)
        val attempts = if (opening) openingPolicy.attemptCount else 0
        val message = "${next.name}'s turn" + if (opening) " - three opening attempts" else ""
        val nextTurn = TurnState(
            playerId = next.id,
            phase = TurnPhase.AWAITING_ROLL,
            openingAttemptsRemaining = attempts,
            openingAttemptActive = opening,
            message = message,
        )
        val passed = state.copy(players = players, activePlayerId = next.id, turn = nextTurn)
        return appendEvent(passed, GameEventType.TURN_PASSED, next.id, message)
    }

    private fun settleSequence(input: GameState): GameState {
        if (input.phase == GamePhase.GAME_OVER) return input
        var state = input
        val actions = legalActions(state)
        if (state.turn.tokens.isNotEmpty()) {
            if (actions.isNotEmpty()) {
                return state.copy(turn = state.turn.copy(phase = TurnPhase.AWAITING_ALLOCATION))
            }
            if (state.turn.extraRollsAvailable > 0) {
                return state.copy(
                    turn = state.turn.copy(
                        phase = TurnPhase.AWAITING_ROLL,
                        message = "No legal move for the remaining value. Roll again.",
                    ),
                )
            }
            state = state.copy(turn = state.turn.copy(tokens = emptyList()))
            state = appendEvent(state, GameEventType.INFO, state.turn.playerId, "No legal move. Remaining values discarded.")
        }
        if (state.turn.extraRollsAvailable > 0) {
            return state.copy(
                turn = state.turn.copy(phase = TurnPhase.AWAITING_ROLL, message = "Extra roll."),
            )
        }
        if (state.turn.pendingBonuses.isNotEmpty()) {
            val bonus = state.turn.pendingBonuses.first()
            val label = if (bonus.type == BonusType.HOME_EE) "Home-ee" else "Cut-tee"
            state = state.copy(
                turn = state.turn.copy(
                    pendingBonuses = state.turn.pendingBonuses.drop(1),
                    extraRollsAvailable = 1,
                    phase = TurnPhase.AWAITING_ROLL,
                    message = "$label bonus run!",
                ),
            )
            return appendEvent(state, GameEventType.BONUS_STARTED, state.turn.playerId, "$label bonus run!")
        }
        return passTurn(state)
    }

    private fun enterBaseAction(state: GameState, player: PlayerState, token: DiceToken): LegalAction? {
        if (token.face != 6) return null
        val basePieces = player.pieces.filter { it.status == PieceStatus.BASE }
        if (basePieces.isEmpty()) return null
        if (!canLandOn(state, player, moverRank = 1, toProgress = 0, fromProgress = -1)) return null
        val representative = basePieces.minBy { it.index }
        return LegalAction(
            tokenId = token.id,
            face = token.face,
            kind = LegalActionKind.ENTER_BASE,
            targetPieceKeys = setOf(representative.key),
            fromProgress = -1,
            toProgress = 0,
        )
    }

    private fun moveAction(
        state: GameState,
        player: PlayerState,
        formation: Formation,
        token: DiceToken,
    ): LegalAction? {
        if (state.turn.frozenPieceKeys.any { it in formation.pieceKeys }) return null
        if (formation.isStack &&
            !StackMovementPolicy.canMove(formation.rank, token.face, state.settings)
        ) return null
        val to = formation.progress + token.face
        if (to > BoardTopology.HOME_PROGRESS) return null
        if (formation.isStack && to > BoardTopology.LAST_RING_PROGRESS) return null
        if (pathBlocked(state, player, formation.progress, token.face, formation.rank)) return null
        if (!canLandOn(state, player, formation.rank, to, formation.progress)) return null
        return LegalAction(
            tokenId = token.id,
            face = token.face,
            kind = LegalActionKind.MOVE,
            targetPieceKeys = formation.pieceKeys.toSet(),
            stackId = formation.stackId,
            fromProgress = formation.progress,
            toProgress = to,
        )
    }

    private fun pathBlocked(
        state: GameState,
        player: PlayerState,
        fromProgress: Int,
        face: Int,
        moverRank: Int,
    ): Boolean {
        if (fromProgress > BoardTopology.LAST_RING_PROGRESS) return false
        for (step in 1 until face) {
            val progress = fromProgress + step
            if (progress > BoardTopology.LAST_RING_PROGRESS) break
            val cell = BoardTopology.ringIndexFor(player.color, progress) ?: break
            val blockers = state.stacks.filter { it.cell == cell && it.ownerId != player.id }
            if (blockers.any { StackBlockingPolicy.blocksPath(moverRank, it.rank, state.settings) }) {
                return true
            }
        }
        return false
    }

    private fun canLandOn(
        state: GameState,
        player: PlayerState,
        moverRank: Int,
        toProgress: Int,
        fromProgress: Int,
    ): Boolean {
        if (toProgress > BoardTopology.HOME_PROGRESS) return false
        if (toProgress > BoardTopology.LAST_RING_PROGRESS) return true
        val cell = BoardTopology.ringIndexFor(player.color, toProgress) ?: return false
        val safe = BoardTopology.isSafeRingIndex(cell)

        if (!safe) {
            val opponentFormations = opponentRanksAt(state, cell, player.id)
            if (opponentFormations.any { moverRank < it }) return false
        }

        val ownPiecesHere = state.players.filter { it.id == player.id }.flatMap { it.pieces }
            .count { piece ->
                piece.status == PieceStatus.TRACK &&
                    BoardTopology.ringIndexFor(player.color, piece.progress) == cell
            }
        val combined = moverRank + ownPiecesHere
        if (combined > 4) return false
        if (combined >= 2 && !state.settings.isStackSizeEnabled(combined)) return false
        return true
    }

    private fun opponentRanksAt(state: GameState, cell: Int, ownerId: Int): List<Int> {
        val ranks = mutableListOf<Int>()
        for (stack in state.stacks.filter { it.cell == cell && it.ownerId != ownerId }) {
            ranks += stack.rank
        }
        for (player in state.players.filter { it.id != ownerId }) {
            for (piece in player.pieces) {
                if (piece.status == PieceStatus.TRACK && piece.stackId == null &&
                    BoardTopology.ringIndexFor(player.color, piece.progress) == cell
                ) {
                    ranks += 1
                }
            }
        }
        return ranks
    }

    private fun formations(state: GameState): List<Formation> {
        val result = mutableListOf<Formation>()
        val stackedKeys = state.stacks.flatMap { it.pieceKeys }.toSet()
        for (stack in state.stacks) {
            val firstPiece = state.players.first { it.id == stack.ownerId }.pieces.first { it.key == stack.pieceKeys.first() }
            result += Formation(stack.ownerId, firstPiece.progress, stack.id, stack.pieceKeys)
        }
        for (player in state.players) {
            for (piece in player.pieces) {
                if (piece.key in stackedKeys) continue
                if (piece.status == PieceStatus.TRACK || piece.status == PieceStatus.HOME_PATH) {
                    result += Formation(player.id, piece.progress, null, listOf(piece.key))
                }
            }
        }
        return result
    }

    private fun applyBaseEntry(state: GameState, action: LegalAction, player: PlayerState): GameState {
        val key = action.primaryPieceKey
        val updatedPlayers = state.players.map { owner ->
            if (owner.id != player.id) owner
            else owner.copy(
                pieces = owner.pieces.map { piece ->
                    if (piece.key == key) {
                        piece.copy(status = PieceStatus.TRACK, progress = 0, stackId = null)
                    } else piece
                },
            )
        }
        var current = state.copy(players = updatedPlayers)
        current = appendEvent(current, GameEventType.MOVE, player.id, "${player.name} moved a piece out of the yard.")
        return current
    }

    private fun applyMove(state: GameState, action: LegalAction, player: PlayerState): GameState {
        val face = action.face
        val to = action.toProgress
        val movedKeys = action.targetPieceKeys
        var current = state.copy(
            players = state.players.map { owner ->
                owner.copy(
                    pieces = owner.pieces.map { piece ->
                        if (piece.key !in movedKeys) piece
                        else {
                            val progress = piece.progress + face
                            val status = when {
                                progress == BoardTopology.HOME_PROGRESS -> PieceStatus.HOME
                                progress >= BoardTopology.HOME_PATH_START -> PieceStatus.HOME_PATH
                                else -> PieceStatus.TRACK
                            }
                            piece.copy(progress = progress, status = status, stackId = null)
                        }
                    },
                )
            },
            stacks = state.stacks.filterNot { stack -> stack.pieceKeys.any { it in movedKeys } },
        )

        if (to <= BoardTopology.LAST_RING_PROGRESS) {
            val cell = BoardTopology.ringIndexFor(player.color, to)!!
            val safe = BoardTopology.isSafeRingIndex(cell)
            if (!safe) {
                val result = captureAt(current, player, cell, movedKeys.size)
                current = result.state
                if (result.capturedCount > 0) {
                    if (current.settings.cutBonusEnabled) {
                        // Provisional Bihari interpretation: a stacked formation
                        // cutting a stack earns a double Cut-tee; other captures
                        // earn one run.
                        val runs = if (movedKeys.size >= 2 && result.capturedAStack) 2 else 1
                        repeat(runs) { current = queueBonus(current, BonusType.CUT_TEE) }
                    }
                    if (current.settings.freezeKiller) {
                        current = current.copy(
                            turn = current.turn.copy(
                                frozenPieceKeys = current.turn.frozenPieceKeys + movedKeys,
                            ),
                        )
                    }
                }
            }
        }

        if (to == BoardTopology.HOME_PROGRESS) {
            current = appendEvent(current, GameEventType.HOME, player.id, "${player.name} brought a piece home.")
            if (current.settings.homeBonusEnabled) current = queueBonus(current, BonusType.HOME_EE)
        } else {
            current = appendEvent(current, GameEventType.MOVE, player.id, "${player.name} moved ${movedKeys.size} piece(s) by $face.")
        }
        return current
    }

    /** Captures eligible opponents and reports whether a stack was stamped. */
    private fun captureAt(
        state: GameState,
        attacker: PlayerState,
        cell: Int,
        attackerRank: Int,
    ): CaptureResult {
        val captured = mutableSetOf<PieceKey>()
        var stamped = false
        for (stack in state.stacks.filter { it.cell == cell && it.ownerId != attacker.id }) {
            val stampedKeys = stampPolicy.stampedPieceKeys(stack, attackerRank, isSafeCell = false)
            if (stampedKeys.isNotEmpty()) stamped = true
            captured += stampedKeys
        }
        for (owner in state.players.filter { it.id != attacker.id }) {
            for (piece in owner.pieces) {
                if (piece.status == PieceStatus.TRACK && piece.stackId == null &&
                    BoardTopology.ringIndexFor(owner.color, piece.progress) == cell
                ) {
                    captured += piece.key
                }
            }
        }
        if (captured.isEmpty()) return CaptureResult(state, 0, false)
        val players = state.players.map { owner ->
            owner.copy(
                pieces = owner.pieces.map { piece ->
                    if (piece.key in captured) {
                        piece.copy(status = PieceStatus.BASE, progress = -1, stackId = null)
                    } else piece
                },
            )
        }
        var current = state.copy(
            players = players,
            stacks = state.stacks.filterNot { stack ->
                stack.cell == cell && stack.ownerId != attacker.id
            },
        )
        val message = "${attacker.name} captured ${captured.size} piece(s)."
        current = appendEvent(
            current,
            if (stamped) GameEventType.STACK_STAMPED else GameEventType.CAPTURE,
            attacker.id,
            message,
        )
        return CaptureResult(current, captured.size, stamped)
    }

    private fun queueBonus(state: GameState, type: BonusType): GameState {
        val bonus = PendingBonus(state.turn.nextBonusId, type, state.turn.playerId)
        val queued = state.copy(
            turn = state.turn.copy(
                pendingBonuses = state.turn.pendingBonuses + bonus,
                nextBonusId = state.turn.nextBonusId + 1,
            ),
        )
        val label = if (type == BonusType.HOME_EE) "Home-ee" else "Cut-tee"
        return appendEvent(queued, GameEventType.BONUS_QUEUED, state.turn.playerId, "$label bonus earned.")
    }

    internal fun normalizeStacks(state: GameState): GameState {
        val groups = linkedMapOf<Pair<Int, Int>, MutableList<PieceKey>>()
        for (player in state.players) {
            for (piece in player.pieces) {
                if (piece.status != PieceStatus.TRACK) continue
                val cell = BoardTopology.ringIndexFor(player.color, piece.progress) ?: continue
                groups.getOrPut(player.id to cell) { mutableListOf() } += piece.key
            }
        }
        val stacks = mutableListOf<StackState>()
        val pieceToStack = mutableMapOf<PieceKey, Int>()
        var nextId = 1
        for ((ownerAndCell, keys) in groups.entries.sortedWith(
            compareBy({ it.key.first }, { it.key.second }),
        )) {
            if (keys.size < 2) continue
            if (!state.settings.isStackSizeEnabled(keys.size)) continue
            val stack = StackState(
                id = nextId++,
                ownerId = ownerAndCell.first,
                cell = ownerAndCell.second,
                pieceKeys = keys.sortedBy { it.pieceIndex },
            )
            stacks += stack
            stack.pieceKeys.forEach { pieceToStack[it] = stack.id }
        }
        val players = state.players.map { player ->
            player.copy(
                pieces = player.pieces.map { piece ->
                    if (piece.status == PieceStatus.TRACK) {
                        piece.copy(stackId = pieceToStack[piece.key])
                    } else {
                        piece.copy(stackId = null)
                    }
                },
            )
        }
        return state.copy(players = players, stacks = stacks)
    }

    private fun appendEvent(
        state: GameState,
        type: GameEventType,
        playerId: Int?,
        message: String,
    ): GameState {
        val sequence = state.eventSequence + 1
        val event = GameEventRecord(sequence, type, playerId, message)
        return state.copy(
            eventSequence = sequence,
            events = (state.events + event).takeLast(80),
            turn = state.turn.copy(message = message),
        )
    }
}
