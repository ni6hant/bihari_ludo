package com.bihariludo.engine

/**
 * Deterministic Ludo rules engine facade. Board legality, capture/stamp,
 * turn sequencing, stack derivation and validation live in focused
 * collaborators; this class owns the public transition API and roll rollback.
 */
class GameEngine(
    stampPolicy: StampPolicy = CaptureWholeStackStampPolicy,
    openingPolicy: OpeningAttemptPolicy = ThreeIndividualOpeningAttempts,
) {
    private val captureResolver = CaptureResolver(stampPolicy)
    private val turnManager = TurnManager(openingPolicy)
    private val openingPolicy = openingPolicy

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
                name = playerConfig.name.trim().ifBlank {
                    playerConfig.color.name.lowercase().replaceFirstChar { it.uppercase() }
                },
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
        // A rolled 6 keeps the sequence open: nothing may be moved until the
        // player rolls again (to a non-6 or the third six that voids it).
        if (state.turn.consecutiveSixes > 0) return emptyList()
        val player = state.activePlayer
        val actions = mutableListOf<LegalAction>()
        for (token in state.turn.tokens) {
            if (token.face == 6) {
                MoveRules.enterBaseAction(state, player, token)?.let(actions::add)
            }
            for (formation in MoveRules.formations(state).filter { it.ownerId == player.id }) {
                MoveRules.moveAction(state, player, formation, token)?.let(actions::add)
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

        // Snapshot before the turn's first roll so a void turn can be undone
        // exactly (positions, captures, counters, bonuses, extras).
        if (current.turn.turnBaseline == null) {
            current = current.copy(turn = current.turn.copy(turnBaseline = captureBaseline(current)))
        }

        // Capture the baseline before the roll record and before any six effect.
        if (face == 6 && current.settings.threeSixesEnabled &&
            current.turn.consecutiveSixes == 0 && current.turn.baseline == null
        ) {
            current = current.copy(turn = current.turn.copy(baseline = captureBaseline(current)))
        }

        // This roll consumes one previously earned extra roll, if any. It is a
        // bonus roll only when the pending extra came from a Home-ee/Cut-tee
        // run (a BONUS_STARTED event with no roll since), not from a six.
        val extraBefore = current.turn.extraRollsAvailable
        val isBonusRoll = extraBefore > 0 &&
            current.events.indexOfLast { it.type == GameEventType.BONUS_STARTED } >
            current.events.indexOfLast { it.type == GameEventType.ROLL }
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
                // A six chain is still open: this roll ends it, so it must be
                // kept as a value and settled (dropping it would leave the
                // chain locked with nothing to roll or move).
                val endsSixChain = current.turn.consecutiveSixes > 0
                if (attemptsLeft > 0 && !endsSixChain) return Transition.Applied(current)
                if (!endsSixChain) {
                    // Attempts exhausted: use anything still pending, then
                    // settle (settle passes the turn if nothing can be done).
                    // The opening rolls themselves are only consumed by a
                    // gotti actually leaving the yard.
                    return Transition.Applied(turnManager.settleSequence(current, ::legalActions))
                }
            } else {
                // A six does NOT consume the opening rolls: they are lost only
                // once a gotti actually leaves the yard (applyBaseEntry), so a
                // 6-6-6 void keeps them for the next turn.
                current = appendEvent(current, GameEventType.OPENING, playerId, "Opening six! Move a piece out.")
            }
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
                // Awarded after the rollback so it survives it.
                current = Achievements.award(current, playerId, Achievement.TRIPLE_TROUBLE)
                return Transition.Applied(turnManager.passTurn(current))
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

        current = awardRollMedals(current, playerId, face, isBonusRoll)
        return Transition.Applied(turnManager.settleSequence(current, ::legalActions))
    }

    /** Medals tied to what was just rolled. */
    private fun awardRollMedals(
        state: GameState,
        playerId: Int,
        face: Int,
        isBonusRoll: Boolean,
    ): GameState {
        var current = state
        val recent = current.rollHistory.filter { it.playerId == playerId }.takeLast(3).map { it.face }
        if (recent == listOf(6, 6, 5)) {
            current = Achievements.award(current, playerId, Achievement.HIGH_ROLLER)
        }
        if (face == 1 && isBonusRoll) {
            // A one on a Home-ee/Cut-tee bonus roll: the worst possible bonus.
            current = Achievements.award(current, playerId, Achievement.BAD_LUCK)
        }
        val sixes = current.rollHistory.count { it.playerId == playerId && it.face == 6 && !it.voidedByThreeSixes }
        if (sixes >= 5) {
            current = Achievements.award(current, playerId, Achievement.SIX_ADDICT)
        }
        if (sixes >= 3) {
            current = Achievements.award(current, playerId, Achievement.KISMAT_CONNECTION)
        }
        val faces = current.rollHistory
            .filter { it.playerId == playerId && !it.voidedByThreeSixes }
            .map { it.face }
        if (faces.count { it == 1 } >= 5) {
            current = Achievements.award(current, playerId, Achievement.ZERO)
        }
        if (faces.toSet().containsAll((1..6).toList())) {
            current = Achievements.award(current, playerId, Achievement.KHEL_KHEL_MEIN)
        }
        if (faces.size >= 3 && faces.takeLast(3).distinct().size == 1) {
            current = Achievements.award(current, playerId, Achievement.HATTRICK)
        }
        val live = current.rollHistory.filter { !it.voidedByThreeSixes }
        if (live.size >= 6 && live.takeLast(6).all { it.face == 6 }) {
            current = Achievements.award(current, playerId, Achievement.JACKPOT)
        }
        return current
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
        current = StackNormalizer.normalize(current)

        // "Saved": a gotti could have been cut before the move, but after it
        // no remaining value can cut it any more (the player skipped it or
        // captured something else instead). A gotti that WAS eliminated is
        // not saved, so victims whose death count rose are excluded.
        val threatened = legal.filter { it.kind == LegalActionKind.MOVE }
            .flatMap { capturableOwners(state, it) }
            .distinct()
        if (threatened.isNotEmpty()) {
            val deathsBefore = state.players.associate { it.id to it.deaths }
            val stillThreatened = legalActions(current)
                .filter { it.kind == LegalActionKind.MOVE }
                .flatMap { capturableOwners(current, it) }
                .toSet()
            (threatened - stillThreatened).forEach { victimId ->
                if (current.player(victimId).deaths == deathsBefore[victimId]) {
                    current = Achievements.award(current, victimId, Achievement.SAVED)
                }
            }
        }

        val finished = current.player(player.id)
        if (finished.pieces.all { it.status == PieceStatus.HOME }) {
            current = recordFinish(current, finished)
            if (current.phase == GamePhase.GAME_OVER) return Transition.Applied(current)
            // More than one player is still in: continue with the next one.
            return Transition.Applied(turnManager.passTurn(current))
        }
        return Transition.Applied(turnManager.settleSequence(current, ::legalActions))
    }

    /**
     * Adds a player to the finishing order. The game ends once only one player
     * is left; that player is ranked last. The first finisher is the winner.
     */
    private fun recordFinish(state: GameState, player: PlayerState): GameState {
        if (player.id in state.ranking) return state
        val ranking = state.ranking + player.id
        val place = ranking.size
        var current = state.copy(ranking = ranking)
        if (player.deaths == 0) {
            current = Achievements.award(current, player.id, Achievement.UNTOUCHABLE)
        }
        current = Achievements.award(current, player.id, Achievement.CHAK_DE_INDIA)
        if (player.deaths >= 5) {
            current = Achievements.award(current, player.id, Achievement.MARD_KO_DARD_NAHI_HOTA)
        }
        current = appendEvent(
            current,
            GameEventType.INFO,
            player.id,
            "${player.name} finished #$place.",
        )
        val remaining = state.players.map { it.id }.filter { it !in ranking }
        if (remaining.size > 1) return current
        val finalRanking = ranking + remaining
        val winner = state.player(finalRanking.first())
        current = current.copy(
            ranking = finalRanking,
            phase = GamePhase.GAME_OVER,
            winnerPlayerId = winner.id,
            turn = current.turn.copy(phase = TurnPhase.GAME_OVER, message = "${winner.name} wins!"),
        )
        return appendEvent(current, GameEventType.GAME_OVER, winner.id, "${winner.name} wins!")
    }

    fun validateState(state: GameState): List<String> = GameStateValidator.validate(state)

    /**
     * Keys of gottis that a legal move of the active player could cut right
     * now. Used by the UI's "Saved" medal to point at the lucky gottis.
     */
    fun savablePieceKeys(state: GameState): Set<PieceKey> {
        val player = state.activePlayer
        val keys = mutableSetOf<PieceKey>()
        for (action in legalActions(state).filter { it.kind == LegalActionKind.MOVE }) {
            if (action.toProgress > BoardTopology.LAST_RING_PROGRESS) continue
            val cell = BoardTopology.ringIndexFor(player.color, action.toProgress) ?: continue
            if (BoardTopology.isSafeRingIndex(cell)) continue
            for (owner in state.players.filter { it.id != player.id }) {
                owner.pieces
                    .filter {
                        it.status == PieceStatus.TRACK &&
                            BoardTopology.ringIndexFor(owner.color, it.progress) == cell
                    }
                    .forEach { keys += it.key }
                state.stacks
                    .filter { it.ownerId == owner.id && it.cell == cell }
                    .forEach { keys += it.pieceKeys }
            }
        }
        return keys
    }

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
        captures = state.captures,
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
            captures = baseline.captures,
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
        // The opening rolls are spent only now, when a gotti really leaves
        // the yard. They never return, even if all gottis go back to base.
        if (current.turn.openingAttemptActive) current = turnManager.consumeOpeningPrivilege(current)
        current = appendEvent(current, GameEventType.MOVE, player.id, "${player.name} moved a piece out of the yard.")
        current = Achievements.firstInGame(current, player.id, Achievement.EARLY_BIRD)
        return current
    }

    private fun applyMove(state: GameState, action: LegalAction, player: PlayerState): GameState {
        // Actual squares travelled. For a stack this is face / rank, which is
        // already encoded in toProgress; using the face here would teleport
        // the formation past its destination.
        val distance = action.toProgress - action.fromProgress
        val to = action.toProgress
        val movedKeys = action.targetPieceKeys
        var current = state.copy(
            players = state.players.map { owner ->
                owner.copy(
                    pieces = owner.pieces.map { piece ->
                        if (piece.key !in movedKeys) piece
                        else {
                            // Clamped defensively: legality already forbids
                            // passing home, so this only protects rendering
                            // and persistence from a malformed transition.
                            val progress = (piece.progress + distance)
                                .coerceAtMost(BoardTopology.HOME_PROGRESS)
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
            if (!BoardTopology.isSafeRingIndex(cell)) {
                val result = captureResolver.captureAt(current, player, cell, movedKeys.size)
                current = result.state
                if (result.capturedCount > 0) {
                    if (current.settings.cutBonusEnabled) {
                        // Exactly one Cut-tee bonus run per elimination, even
                        // when a stack stamp-eliminates another stack.
                        current = queueBonus(current, BonusType.CUT_TEE)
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
            current = Achievements.firstInGame(current, player.id, Achievement.FIRST_HOMIE)
            if (current.player(player.id).piecesHome >= 2) {
                current = Achievements.award(current, player.id, Achievement.GHAR_WAPSI)
            }
            if (current.settings.homeBonusEnabled) current = queueBonus(current, BonusType.HOME_EE)
        } else {
            if (to == BoardTopology.HOME_PROGRESS - 1) {
                // One square from home: a close call worth a medal.
                current = Achievements.award(current, player.id, Achievement.CLOSE_CALL)
            }
            current = appendEvent(
                current,
                GameEventType.MOVE,
                player.id,
                "${player.name} moved ${movedKeys.size} piece(s) by $distance.",
            )
        }
        // Every gotti out of the yard, and several players sharing a square.
        val mine = current.player(player.id)
        if (mine.pieces.all { it.status != PieceStatus.BASE }) {
            current = Achievements.award(current, player.id, Achievement.SWADES)
        }
        val ownersPerCell = current.players
            .flatMap { owner -> owner.pieces.map { owner.id to it } }
            .filter { it.second.status == PieceStatus.TRACK }
            .groupBy { BoardTopology.ringIndexFor(current.player(it.first).color, it.second.progress) }
            .mapValues { entry -> entry.value.map { it.first }.distinct().size }
        if (ownersPerCell.values.any { it >= 3 }) {
            current = Achievements.award(current, player.id, Achievement.WELCOME)
        }
        return current
    }

    /** Owners whose gottis stand where [action] would land and could be cut. */
    private fun capturableOwners(state: GameState, action: LegalAction): List<Int> {
        if (action.kind != LegalActionKind.MOVE) return emptyList()
        val to = action.toProgress
        if (to > BoardTopology.LAST_RING_PROGRESS) return emptyList()
        val player = state.activePlayer
        val cell = BoardTopology.ringIndexFor(player.color, to) ?: return emptyList()
        if (BoardTopology.isSafeRingIndex(cell)) return emptyList()
        return state.players.filter { it.id != player.id }.filter { owner ->
            owner.pieces.any { piece ->
                piece.status == PieceStatus.TRACK &&
                    BoardTopology.ringIndexFor(owner.color, piece.progress) == cell
            } || state.stacks.any { it.ownerId == owner.id && it.cell == cell }
        }.map { it.id }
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

    private fun appendEvent(
        state: GameState,
        type: GameEventType,
        playerId: Int?,
        message: String,
    ): GameState = GameEvents.append(state, type, playerId, message)
}
