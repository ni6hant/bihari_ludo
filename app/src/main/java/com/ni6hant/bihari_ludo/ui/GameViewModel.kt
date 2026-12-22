package com.ni6hant.bihari_ludo.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.ni6hant.bihari_ludo.data.AppPreferences
import com.ni6hant.bihari_ludo.data.GameRepository
import com.ni6hant.bihari_ludo.data.GameSaveQueue
import com.ni6hant.bihari_ludo.data.SnapshotDecodeResult
import com.ni6hant.bihari_ludo.data.UserPreferences
import com.ni6hant.bihari_ludo.debug.DebugGameSession
import com.ni6hant.bihari_ludo.ui.game.BlockedPathDetector
import com.ni6hant.bihari_ludo.ui.game.MovePath
import com.bihariludo.engine.GameEventType
import com.ni6hant.bihari_ludo.ui.theme.displayName
import com.ni6hant.bihari_ludo.dice.DefaultDiceOutcomeProvider
import com.ni6hant.bihari_ludo.dice.DiceRollRequest
import com.ni6hant.bihari_ludo.dice.EntropySource
import com.ni6hant.bihari_ludo.dice.GestureFeatures
import com.ni6hant.bihari_ludo.dice.HiddenAssignmentFactory
import com.ni6hant.bihari_ludo.dice.SecureEntropySource
import com.bihariludo.engine.Achievement
import com.bihariludo.engine.BoardTopology
import com.bihariludo.engine.BonusType
import com.bihariludo.engine.GameEngine
import com.bihariludo.engine.GamePhase
import com.bihariludo.engine.GameState
import com.bihariludo.engine.HiddenRole
import com.bihariludo.engine.LegalAction
import com.bihariludo.engine.LegalActionKind
import com.bihariludo.engine.NewGameConfig
import com.bihariludo.engine.PieceKey
import com.bihariludo.engine.PieceStatus
import com.bihariludo.engine.PlayerColor
import com.bihariludo.engine.PlayerConfig
import com.bihariludo.engine.PlayerState
import com.bihariludo.engine.RollMetadata
import com.bihariludo.engine.RuleSettings
import com.bihariludo.engine.Transition
import java.util.UUID
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class GameViewModel(application: Application) : AndroidViewModel(application) {
    private val engine = GameEngine()
    private val repository = GameRepository(application.filesDir)
    private val preferenceStore = AppPreferences(application)
    private val entropy: EntropySource = SecureEntropySource()
    private val diceOutcomeProvider = DefaultDiceOutcomeProvider(entropy)
    private val debugSession = DebugGameSession(entropy)
    private val setupEditor = SetupEditor()
    private val projector = GameUiProjector(engine)

    private val _uiState = MutableStateFlow(GameUiState())
    val uiState = _uiState.asStateFlow()
    private val saveQueue = GameSaveQueue(repository, viewModelScope) { message ->
        _uiState.update { it.copy(diceHint = message) }
    }

    private var preferences = UserPreferences()
    private var currentGame: GameState? = null
    private var savedGame: GameState? = null
    private var destroyedJob: Job? = null
    private var moveAnimationJob: Job? = null
    private var celebrationJob: Job? = null
    private var blockedJob: Job? = null
    private var returnJob: Job? = null
    private var threeSixesJob: Job? = null
    private var fadedJob: Job? = null
    private var reminderJob: Job? = null
    private var undoJob: Job? = null
    private var undoState: GameState? = null
    private var autoRunJob: Job? = null
    private var nextCelebrationId = 1L
    private var nextBlockedId = 1L
    private var nextReturnId = 1L
    private var nextNoticeId = 1L
    private var nextFadedId = 1L
    private var nextAchievementToastId = 1L
    private var achievementJob: Job? = null
    private var savedSavableKeys: Set<PieceKey> = emptySet()
    private val achievementQueue = ArrayDeque<Pair<PlayerState, Achievement>>()
    private var nextReminderId = 1L

    init {
        preferences = preferenceStore.load()
        _uiState.update {
            it.copy(
                soundEnabled = preferences.soundEnabled,
                hapticsEnabled = preferences.hapticsEnabled,
                volume = preferences.volume,
                background = preferences.background,
            )
        }
        viewModelScope.launch {
            val loaded = withContext(Dispatchers.IO) { repository.load() }
            if (currentGame == null && _uiState.value.resumePrompt == null) {
                when (loaded) {
                    is SnapshotDecodeResult.Valid -> {
                        savedGame = loaded.state
                        _uiState.update {
                            it.copy(
                                resumePrompt = ResumePrompt(
                                    canResume = true,
                                    message = "A saved game was found. Resume it or discard it?",
                                ),
                            )
                        }
                    }
                    is SnapshotDecodeResult.Invalid -> {
                        _uiState.update {
                            it.copy(
                                resumePrompt = ResumePrompt(
                                    canResume = false,
                                    message = "A saved game could not be restored (${loaded.reason}). It was preserved for diagnosis. Start a new game.",
                                ),
                            )
                        }
                    }
                    null -> Unit
                }
            }
        }
    }

    fun setPlayerCount(count: Int) {
        _uiState.update { it.copy(setup = setupEditor.setPlayerCount(it.setup, count)) }
    }

    fun updateSettings(transform: (RuleSettings) -> RuleSettings) {
        _uiState.update { it.copy(setup = setupEditor.updateSettings(it.setup, transform)) }
    }

    fun setSoundEnabled(enabled: Boolean) {
        updatePreferences(preferences.copy(soundEnabled = enabled))
    }

    fun setHapticsEnabled(enabled: Boolean) {
        updatePreferences(preferences.copy(hapticsEnabled = enabled))
    }

    fun setVolume(volume: Float) {
        updatePreferences(preferences.copy(volume = volume.coerceIn(0f, 1f)))
    }

    fun setBackground(id: String) {
        updatePreferences(preferences.copy(background = id))
    }

    fun showSettings(show: Boolean) {
        _uiState.update { it.copy(showSettings = show) }
    }

    fun startGame() {
        val setup = _uiState.value.setup
        if (setup.players.map { it.color }.distinct().size != setup.players.size) {
            setHint("Choose a different colour for every player.")
            return
        }
        val seated = setup.players.sortedBy { BoardTopology.turnOrder.indexOf(it.color) }
        val hidden = HiddenAssignmentFactory.create(
            playerIds = seated.indices.toList(),
            profile = setup.settings.diceProfile,
            entropy = entropy,
        )
        val transition = engine.newGame(
            NewGameConfig(
                gameId = UUID.randomUUID().toString(),
                createdAtEpochMillis = System.currentTimeMillis(),
                players = seated.map { PlayerConfig(it.color.displayName(), it.color) },
                settings = setup.settings,
                hiddenAssignment = hidden,
            ),
        )
        when (transition) {
            is Transition.Rejected -> setHint(transition.reason)
            is Transition.Applied -> {
                savedGame = null
                currentGame = transition.state
                persist(transition.state)
                _uiState.update { it.copy(resumePrompt = null) }
                openGame(transition.state)
            }
        }
    }

    fun resumeSavedGame() {
        val state = savedGame ?: return
        savedGame = null
        currentGame = state
        _uiState.update { it.copy(resumePrompt = null) }
        openGame(state)
    }

    fun discardSavedGame() {
        savedGame = null
        saveQueue.delete()
        _uiState.update { it.copy(resumePrompt = null) }
    }

    fun rollDice(features: GestureFeatures) {
        val state = currentGame ?: return
        if (_uiState.value.moveTrail != null) return
        // The next roll ends any undo window.
        clearUndo()
        clearCelebration()
        clearFadedLastRoll()
        if (!projector.canRoll(state)) {
            setHint("Wait for the current value to be used.")
            return
        }
        val result = diceOutcomeProvider.roll(
            DiceRollRequest(
                playerId = state.activePlayerId,
                profile = state.settings.diceProfile,
                hiddenAssignment = state.hiddenAssignment,
                gesture = features,
            ),
        )
        val debug = _uiState.value.debug
        val forced = debug.forcedFace.takeIf { debug.active }
        val face = forced ?: result.face
        val transition = engine.roll(
            state,
            face,
            RollMetadata(
                gestureIntensity = features.intensity.toDouble(),
                gestureDurationMs = features.durationMs,
                auditId = if (forced != null) "debug-forced-$forced" else result.auditId,
            ),
        )
        when (transition) {
            is Transition.Rejected -> setHint(transition.reason)
            is Transition.Applied -> {
                showDestroyed(DestroyedValueDetector.detect(state, transition.state))
                val threeSixes = transition.state.events.drop(state.events.size)
                    .any { it.type == GameEventType.THREE_SIXES }
                if (threeSixes) {
                    showThreeSixes(state)
                } else if (transition.state.activePlayerId != state.activePlayerId) {
                    // The roll ended with nothing to run and the turn passed:
                    // leave a faded reminder of the value in the roller's base.
                    showFadedLastRoll(state.activePlayer.color, face)
                }
                showAchievements(state, transition.state)
                updateGame(transition.state)
            }
        }
    }

    fun reportGestureInvalid(message: String) {
        setHint(message)
    }

    /**
     * Values are spent by dragging the exact value chip onto a gotti. This is
     * deliberately token-explicit: with values such as 6-6-4 the player may
     * spend the 4 on an ahead gotti before either 6, and the engine receives
     * precisely the token that was dropped.
     */
    fun onValueDropped(tokenId: Int, pieceKey: PieceKey) {
        val state = currentGame ?: return
        if (_uiState.value.moveTrail != null) return
        clearCelebration()
        val piece = state.players.flatMap { it.pieces }.firstOrNull { it.key == pieceKey } ?: return
        if (state.turn.consecutiveSixes > 0) {
            // A six is still open: nothing may move until the player rolls again.
            showRollReminder(pieceKey)
            setHint("Six! Roll again before using any value.")
            return
        }
        val action = _uiState.value.legalActions.firstOrNull {
            it.tokenId == tokenId && it.matches(piece)
        }
        if (action == null) {
            val face = state.turn.tokens.firstOrNull { it.id == tokenId }?.face
            if (face != null) showBlocked(state, face, pieceKey)
            else setHint("That value is no longer available.")
            return
        }
        clearBlocked()
        applyActionInternal(action)
    }

    fun selectToken(tokenId: Int) {
        val state = currentGame ?: return
        if (state.turn.tokens.none { it.id == tokenId }) return
        clearCelebration()
        // Select for tap-to-assign: the highlighted gottis then take exactly
        // this value (never a different one).
        _uiState.update { it.copy(selectedTokenId = tokenId, diceHint = null) }
    }

    fun onPieceTapped(pieceKey: PieceKey) {
        val state = currentGame ?: return
        if (_uiState.value.moveTrail != null) return
        clearCelebration()
        val piece = state.players.flatMap { it.pieces }.firstOrNull { it.key == pieceKey } ?: return
        if (state.turn.consecutiveSixes > 0) {
            showRollReminder(pieceKey)
            setHint("Six! Roll again before using any value.")
            return
        }
        val actions = _uiState.value.legalActions
        val selected = _uiState.value.selectedTokenId
        if (selected != null && state.turn.tokens.any { it.id == selected }) {
            // Tap-to-assign uses exactly the highlighted value.
            val action = actions.firstOrNull { it.tokenId == selected && it.matches(piece) }
            if (action != null) {
                clearBlocked()
                applyActionInternal(action)
            } else {
                val face = state.turn.tokens.first { it.id == selected }.face
                showBlocked(state, face, pieceKey)
            }
            return
        }
        // With a single value in hand there is nothing to choose between, so
        // tapping a gotti that can use it always moves it.
        val chosen = TapAllocation.choose(actions, piece, state.turn.tokens.size)
        if (chosen != null) {
            clearBlocked()
            applyActionInternal(chosen)
            return
        }
        val matching = actions.filter { action ->
            action.targetPieceKeys.contains(piece.key) ||
                (action.kind == LegalActionKind.ENTER_BASE &&
                    piece.status == PieceStatus.BASE &&
                    piece.ownerId == action.primaryPieceKey.playerId)
        }
        if (matching.size > 1) {
            // Never guess which token the player means. Picking the first
            // matching token here was the root cause of the reported
            // Yellow 6-6-4 incident: intending the 4, the code silently
            // pre-selected a 6 and applied it on the next tap, sending
            // the gotti six squares instead of four.
            setHint("Tap a value first, then the gotti.")
        } else {
            val face = state.turn.tokens.firstOrNull()?.face
            if (face != null) showBlocked(state, face, pieceKey)
            else setHint("No legal move for that gotti with the current values.")
        }
    }

    private fun showBlocked(state: GameState, face: Int, pieceKey: PieceKey) {
        val detected = BlockedPathDetector.detect(state, face, pieceKey, nextBlockedId++)
        if (detected == null) {
            setHint("No legal move for that gotti with the current values.")
            return
        }
        blockedJob?.cancel()
        _uiState.update {
            it.copy(
                blockedPath = BlockedPath(
                    id = detected.id,
                    cells = detected.cells,
                    blockerCell = detected.blockerCell,
                    reason = detected.reason,
                ),
                diceHint = detected.reason,
            )
        }
        blockedJob = viewModelScope.launch {
            delay(2_600)
            clearBlocked()
        }
    }

    private fun clearBlocked() {
        blockedJob?.cancel()
        blockedJob = null
        if (_uiState.value.blockedPath != null) {
            _uiState.update { it.copy(blockedPath = null) }
        }
    }

    private fun showCelebration(before: GameState, after: GameState) {
        val newEvents = after.events.drop(before.events.size)
        val finishedPlayer = after.players.firstOrNull { player ->
            after.rankOf(player.id) != null && before.rankOf(player.id) == null
        }
        val type = when {
            finishedPlayer != null -> CelebrationType.WIN
            newEvents.any {
                it.type == GameEventType.CAPTURE || it.type == GameEventType.STACK_STAMPED
            } -> CelebrationType.CAPTURE
            newEvents.any { it.type == GameEventType.HOME } -> CelebrationType.HOME
            else -> return
        }
        celebrationJob?.cancel()
        val event = BoardCelebration(
            id = nextCelebrationId++,
            type = type,
            playerColor = finishedPlayer?.color ?: before.activePlayer.color,
        )
        _uiState.update { it.copy(celebration = event) }
        celebrationJob = viewModelScope.launch {
            // A win gets a five-second party; any player action cancels it.
            delay(
                when (type) {
                    CelebrationType.WIN -> 5_000
                    CelebrationType.HOME -> 2_800
                    CelebrationType.CAPTURE -> 1_700
                },
            )
            if (_uiState.value.celebration?.id == event.id) {
                _uiState.update { it.copy(celebration = null) }
            }
        }
    }

    /** The celebration never blocks play: any action clears it at once. */
    private fun clearCelebration() {
        celebrationJob?.cancel()
        celebrationJob = null
        if (_uiState.value.celebration != null) {
            _uiState.update { it.copy(celebration = null) }
        }
    }

    /** Eliminated gottis fly back to their own base square over ~0.5s. */
    private fun showReturning(before: GameState, after: GameState) {
        val captured = before.players.flatMap { player ->
            player.pieces.filter { piece ->
                piece.status == PieceStatus.TRACK &&
                    after.player(piece.ownerId).pieces.first { it.index == piece.index }
                        .status == PieceStatus.BASE
            }.map { piece -> player.color to piece }
        }
        if (captured.isEmpty()) return
        returnJob?.cancel()
        val returning = captured.map { (color, piece) ->
            ReturningGotti(
                id = nextReturnId++,
                key = piece.key,
                playerColor = color,
                fromCell = BoardTopology.cellFor(color, piece),
                toCell = BoardTopology.baseSlots(color)[piece.index],
                fraction = 0f,
            )
        }
        _uiState.update { it.copy(returningGottis = returning) }
        returnJob = viewModelScope.launch {
            repeat(12) { step ->
                delay(45)
                val fraction = (step + 1) / 12f
                _uiState.update { current ->
                    current.copy(
                        returningGottis = current.returningGottis.map { it.copy(fraction = fraction) },
                    )
                }
            }
            delay(60)
            _uiState.update { it.copy(returningGottis = emptyList()) }
            returnJob = null
        }
    }

    /** One-second notice in the offending player's base square, with fail sound. */
    private fun showThreeSixes(before: GameState) {
        threeSixesJob?.cancel()
        val notice = ThreeSixesNotice(
            id = nextNoticeId++,
            playerId = before.turn.playerId,
            playerColor = before.activePlayer.color,
        )
        _uiState.update { it.copy(threeSixesNotice = notice) }
        threeSixesJob = viewModelScope.launch {
            delay(1_400)
            if (_uiState.value.threeSixesNotice?.id == notice.id) {
                _uiState.update { it.copy(threeSixesNotice = null) }
            }
        }
    }

    /** Faded reminder of the last value in the roller's base for a few seconds. */
    private fun showFadedLastRoll(color: PlayerColor, face: Int) {
        fadedJob?.cancel()
        val faded = FadedLastRoll(nextFadedId++, color, face)
        _uiState.update { it.copy(fadedLastRoll = faded) }
        fadedJob = viewModelScope.launch {
            delay(3_000)
            if (_uiState.value.fadedLastRoll?.id == faded.id) {
                _uiState.update { it.copy(fadedLastRoll = null) }
            }
        }
    }

    /** Queues medal banners for anything newly earned and shows them one by one. */
    private fun showAchievements(before: GameState, after: GameState) {
        val earned = after.players.flatMap { player ->
            val previous = before.players.firstOrNull { it.id == player.id }?.achievements ?: emptyList()
            player.achievements.filter { it !in previous }.map { player to it }
        }
        if (earned.isEmpty()) return
        // A new medal replaces whatever is on screen immediately.
        achievementQueue.clear()
        achievementQueue.addAll(earned)
        achievementJob?.cancel()
        savedSavableKeys = engine.savablePieceKeys(before)
        showNextAchievement()
    }

    private fun showNextAchievement() {
        val next = achievementQueue.removeFirstOrNull() ?: return
        val toast = AchievementToast(
            id = nextAchievementToastId++,
            playerName = next.first.name,
            playerColor = next.first.color,
            achievement = next.second,
            // The "Saved" medal points at the gottis that could have been cut.
            pieceKeys = if (next.second == Achievement.SAVED) savedSavableKeys else emptySet(),
        )
        _uiState.update { it.copy(achievementToast = toast) }
        achievementJob = viewModelScope.launch {
            delay(4_700)
            if (_uiState.value.achievementToast?.id == toast.id) {
                _uiState.update { it.copy(achievementToast = null) }
            }
            showNextAchievement()
        }
    }

    private fun clearFadedLastRoll() {
        fadedJob?.cancel()
        fadedJob = null
        if (_uiState.value.fadedLastRoll != null) {
            _uiState.update { it.copy(fadedLastRoll = null) }
        }
    }

    /** Wiggles the gotti the player tried to use while a six is still open. */
    private fun showRollReminder(pieceKey: PieceKey) {
        val state = currentGame ?: return
        val piece = state.players.flatMap { it.pieces }.firstOrNull { it.key == pieceKey } ?: return
        reminderJob?.cancel()
        val reminder = RollReminder(
            id = nextReminderId++,
            pieceKey = pieceKey,
            playerColor = state.player(piece.ownerId).color,
        )
        _uiState.update { it.copy(rollReminder = reminder) }
        reminderJob = viewModelScope.launch {
            delay(1_600)
            if (_uiState.value.rollReminder?.id == reminder.id) {
                _uiState.update { it.copy(rollReminder = null) }
            }
        }
    }

    fun showRules(show: Boolean) {
        _uiState.update { it.copy(showRules = show) }
    }

    fun leaveGame() {
        val state = currentGame ?: return
        moveAnimationJob?.cancel()
        moveAnimationJob = null
        if (_uiState.value.debug.active) {
            currentGame = null
            _uiState.update {
                it.copy(
                    screen = AppScreen.SETUP,
                    game = null,
                    legalActions = emptyList(),
                    selectedTokenId = null,
                    canRoll = false,
                    summary = null,
                    resumePrompt = null,
                    debug = DebugUiState(),
                )
            }
            return
        }
        persist(state)
        savedGame = state
        currentGame = null
        _uiState.update {
            it.copy(
                screen = AppScreen.SETUP,
                game = null,
                legalActions = emptyList(),
                selectedTokenId = null,
                canRoll = false,
                summary = null,
                resumePrompt = ResumePrompt(true, "Game saved. Resume it when you are ready."),
                debug = DebugUiState(),
            )
        }
    }

    fun newGameFromSummary() {
        currentGame = null
        _uiState.update {
            it.copy(
                screen = AppScreen.SETUP,
                game = null,
                summary = null,
                legalActions = emptyList(),
                selectedTokenId = null,
                canRoll = false,
                debug = DebugUiState(),
            )
        }
    }

    fun openDebugMenu() {
        val state = currentGame ?: return
        _uiState.update {
            it.copy(
                debug = it.debug.copy(
                    menuOpen = true,
                    validationErrors = engine.validateState(state),
                    hiddenRoles = debugHiddenRoles(state),
                ),
            )
        }
    }

    fun closeDebugMenu() {
        _uiState.update { it.copy(debug = it.debug.copy(menuOpen = false)) }
    }

    fun debugSetForcedFace(face: Int?) {
        if (face != null && face !in 1..6) return
        _uiState.update {
            it.copy(
                debug = it.debug.copy(
                    active = true,
                    forcedFace = face,
                    message = if (face == null) "Dice outcome is random again." else "Next rolls use $face.",
                ),
            )
        }
    }

    fun debugRollNow() {
        val state = currentGame ?: return
        if (!projector.canRoll(state)) {
            _uiState.update {
                it.copy(debug = it.debug.copy(active = true, message = "Cannot roll in the current phase."))
            }
            return
        }
        val forced = _uiState.value.debug.forcedFace
        val actual = forced ?: diceOutcomeProvider.roll(
            DiceRollRequest(
                playerId = state.activePlayerId,
                profile = state.settings.diceProfile,
                hiddenAssignment = state.hiddenAssignment,
                gesture = DEBUG_GESTURE,
            ),
        ).face
        when (val transition = engine.roll(
            state,
            actual,
            RollMetadata(
                gestureIntensity = 0.5,
                gestureDurationMs = 200,
                auditId = if (forced != null) "debug-forced-$actual" else "debug-random-$actual",
            ),
        )) {
            is Transition.Rejected ->
                _uiState.update { it.copy(debug = it.debug.copy(active = true, message = transition.reason)) }
            is Transition.Applied -> {
                if (transition.state.events.drop(state.events.size)
                        .any { it.type == GameEventType.THREE_SIXES }
                ) {
                    showThreeSixes(state)
                }
                applyDebugState(transition.state, "Debug rolled $actual.")
            }
        }
    }

    fun debugSetActivePlayer(playerId: Int) {
        val state = currentGame ?: return
        if (state.players.none { it.id == playerId }) return
        applyDebugMutation(debugSession.setActivePlayer(state, playerId))
    }

    fun debugNextPlayer() {
        val state = currentGame ?: return
        applyDebugMutation(debugSession.nextPlayer(state))
    }

    fun debugSetPieceProgress(playerId: Int, pieceIndex: Int, progress: Int) {
        val state = currentGame ?: return
        if (state.players.none { it.id == playerId && it.pieces.any { piece -> piece.index == pieceIndex } }) return
        applyDebugMutation(debugSession.setPieceProgress(state, playerId, pieceIndex, progress))
    }

    fun debugStepPiece(playerId: Int, pieceIndex: Int, delta: Int) {
        val state = currentGame ?: return
        if (state.players.none { it.id == playerId && it.pieces.any { piece -> piece.index == pieceIndex } }) return
        applyDebugMutation(debugSession.stepPiece(state, playerId, pieceIndex, delta))
    }

    fun debugUpdateSettings(transform: (RuleSettings) -> RuleSettings) {
        val state = currentGame ?: return
        applyDebugMutation(debugSession.updateSettings(state, transform))
    }

    fun debugAddToken(face: Int) {
        if (face !in 1..6) return
        val state = currentGame ?: return
        applyDebugMutation(debugSession.addToken(state, face))
    }

    fun debugClearTokens() {
        val state = currentGame ?: return
        applyDebugMutation(debugSession.clearTokens(state))
    }

    fun debugGrantExtraRoll() {
        val state = currentGame ?: return
        applyDebugMutation(debugSession.grantExtraRoll(state))
    }

    fun debugQueueBonus(type: BonusType) {
        val state = currentGame ?: return
        applyDebugMutation(debugSession.queueBonus(state, type))
    }

    fun debugClearFrozen() {
        val state = currentGame ?: return
        applyDebugMutation(debugSession.clearFrozen(state))
    }

    fun debugSetOpeningAttempts(active: Boolean, attempts: Int) {
        val state = currentGame ?: return
        applyDebugMutation(debugSession.setOpeningAttempts(state, active, attempts))
    }

    fun debugResetTurnPhase() {
        val state = currentGame ?: return
        applyDebugMutation(debugSession.resetTurnPhase(state))
    }

    fun debugDeclareWinner(playerId: Int) {
        val state = currentGame ?: return
        if (state.players.none { it.id == playerId }) return
        applyDebugMutation(debugSession.declareWinner(state, playerId))
    }

    private fun applyDebugMutation(mutation: DebugGameSession.Mutation) {
        applyDebugState(mutation.state, mutation.message)
    }

    private fun applyDebugState(state: GameState, message: String) {
        moveAnimationJob?.cancel()
        moveAnimationJob = null
        currentGame = state
        val actions = engine.legalActions(state)
        val errors = engine.validateState(state)
        val roles = debugHiddenRoles(state)
        val summary = if (state.phase == GamePhase.GAME_OVER) GameSummaryFactory.build(state) else null
        _uiState.update {
            it.copy(
                screen = if (state.phase == GamePhase.GAME_OVER) AppScreen.SUMMARY else AppScreen.GAME,
                game = state.copy(hiddenAssignment = null),
                legalActions = actions,
                selectedTokenId = ValueSelection.current(state.turn.tokens, it.selectedTokenId),
                canRoll = projector.canRoll(state),
                summary = summary,
                diceHint = null,
                moveTrail = null,
                celebration = null,
                blockedPath = null,
                returningGottis = emptyList(),
                debug = it.debug.copy(
                    active = true,
                    message = message,
                    validationErrors = errors,
                    hiddenRoles = roles,
                ),
            )
        }
    }

    private fun debugHiddenRoles(state: GameState): List<HiddenDisclosure> =
        state.hiddenAssignment?.entries?.map { entry ->
            val player = state.player(entry.playerId)
            HiddenDisclosure(player.id, player.name, player.color, entry.role)
        } ?: emptyList()

    private fun updatePreferences(value: UserPreferences) {
        preferences = value
        preferenceStore.save(value)
        _uiState.update {
            it.copy(
                soundEnabled = value.soundEnabled,
                hapticsEnabled = value.hapticsEnabled,
                volume = value.volume,
                background = value.background,
            )
        }
    }

    private fun openGame(state: GameState) {
        destroyedJob?.cancel()
        moveAnimationJob?.cancel()
        moveAnimationJob = null
        returnJob?.cancel()
        returnJob = null
        threeSixesJob?.cancel()
        threeSixesJob = null
        val projection = projector.project(state)
        _uiState.update {
            it.copy(
                destroyedValues = emptyList(),
                destroyedForPlayerId = null,
            )
        }
        _uiState.update {
            it.copy(
                screen = if (state.phase == GamePhase.GAME_OVER) AppScreen.SUMMARY else AppScreen.GAME,
                game = projection.playerSafeState,
                legalActions = projection.legalActions,
                selectedTokenId = ValueSelection.current(state.turn.tokens, null),
                canRoll = projection.canRoll,
                diceHint = null,
                summary = projection.summary,
                debug = DebugUiState(),
                moveTrail = null,
                celebration = null,
                blockedPath = null,
                returningGottis = emptyList(),
                threeSixesNotice = null,
            )
        }
        maybeAutoRun()
    }

    private fun updateGame(state: GameState) {
        currentGame = state
        persist(state)
        val projection = projector.project(state)
        // Surface a just-started bonus run so its extra roll is never missed
        // (e.g. Home-ee queued behind a six-continue roll), and tell the
        // player that a rolled 6 must be rolled out before allocating.
        val bonusHint = state.turn.message.takeIf {
            state.turn.tokens.isEmpty() && state.turn.extraRollsAvailable > 0 && it.contains("bonus run")
        }
        val sixChainHint = "Six! Roll again before using any value.".takeIf {
            state.turn.tokens.isNotEmpty() && state.turn.consecutiveSixes > 0
        }
        val hint = sixChainHint ?: bonusHint
        // The selected value advances first-to-last as values are spent; a
        // manual pick stays while that value is still available.
        val selection = ValueSelection.current(state.turn.tokens, _uiState.value.selectedTokenId)
        _uiState.update {
            it.copy(
                screen = if (state.phase == GamePhase.GAME_OVER) AppScreen.SUMMARY else AppScreen.GAME,
                game = projection.playerSafeState,
                legalActions = projection.legalActions,
                selectedTokenId = selection,
                canRoll = projection.canRoll,
                summary = projection.summary,
                diceHint = hint,
                blockedPath = null,
            )
        }
        maybeAutoRun()
    }

    /**
     * Runs a move automatically only when every legal allocation is identical
     * (same value, kind and destination), e.g. two same-colour gottis sharing
     * a square. Any real choice waits for the player.
     */
    private fun maybeAutoRun() {
        if (_uiState.value.debug.active) return
        if (_uiState.value.moveTrail != null) return
        // If another roll is possible, the player still has a choice (roll
        // more or allocate), so never auto-run then.
        if (_uiState.value.canRoll) return
        val action = AutoRun.choose(_uiState.value.legalActions) ?: return
        if (autoRunJob?.isActive == true) return
        autoRunJob = viewModelScope.launch {
            delay(400)
            autoRunJob = null
            if (_uiState.value.moveTrail != null) return@launch
            if (_uiState.value.canRoll) return@launch
            if (_uiState.value.legalActions.contains(action)) applyActionInternal(action)
        }
    }

    private fun applyActionInternal(action: LegalAction) {
        val state = currentGame ?: return
        if (moveAnimationJob?.isActive == true) return
        // Any new move ends the undo window for the previous one.
        clearUndo()
        if (_uiState.value.debug.active) {
            commitAction(state, action)
            return
        }
        val path = MovePath.cells(state.activePlayer.color, action.fromProgress, action.toProgress)
        if (path.isEmpty()) {
            commitAction(state, action)
            return
        }
        val trail = MoveTrail(
            playerColor = state.activePlayer.color,
            pieceKeys = action.targetPieceKeys,
            cells = path,
            visibleSteps = 1,
            face = action.face,
        )
        _uiState.update {
            it.copy(
                moveTrail = trail,
                canRoll = false,
                selectedTokenId = null,
            )
        }
        moveAnimationJob = viewModelScope.launch {
            for (index in path.indices) {
                if (currentGame != state) return@launch
                _uiState.update {
                    it.copy(moveTrail = it.moveTrail?.copy(visibleSteps = index + 1))
                }
                delay(if (path.size == 1) 90 else 140)
            }
            if (currentGame != state) return@launch
            _uiState.update { it.copy(moveTrail = null) }
            commitAction(state, action)
            moveAnimationJob = null
        }
    }

    private fun commitAction(state: GameState, action: LegalAction) {
        // Only a real decision can be undone (never a forced/auto move).
        val canUndo = UndoPolicy.canUndo(engine.legalActions(state))
        when (val transition = engine.applyAction(state, action)) {
            is Transition.Rejected -> setHint(transition.reason)
            is Transition.Applied -> {
                showDestroyed(DestroyedValueDetector.detect(state, transition.state, action.tokenId))
                showCelebration(state, transition.state)
                showReturning(state, transition.state)
                showAchievements(state, transition.state)
                updateGame(transition.state)
                if (canUndo) {
                    if (UndoPolicy.earnedMissedOpportunity(state, transition.state)) {
                        // No undo, or the medal could be farmed by skipping a cut.
                        setHint(UndoPolicy.SAVED_BLOCK_REASON)
                    } else {
                        offerUndo(state)
                    }
                }
            }
        }
    }

    fun undoLastMove() {
        val restored = undoState ?: return
        clearUndo()
        // Stop any animation or overlay from the undone move.
        moveAnimationJob?.cancel()
        moveAnimationJob = null
        celebrationJob?.cancel()
        celebrationJob = null
        returnJob?.cancel()
        returnJob = null
        threeSixesJob?.cancel()
        threeSixesJob = null
        fadedJob?.cancel()
        fadedJob = null
        reminderJob?.cancel()
        reminderJob = null
        currentGame = restored
        persist(restored)
        val projection = projector.project(restored)
        _uiState.update {
            it.copy(
                screen = AppScreen.GAME,
                game = projection.playerSafeState,
                legalActions = projection.legalActions,
                selectedTokenId = ValueSelection.current(restored.turn.tokens, null),
                canRoll = projection.canRoll,
                summary = null,
                diceHint = "Move undone. Your values are unchanged.",
                blockedPath = null,
                celebration = null,
                returningGottis = emptyList(),
                threeSixesNotice = null,
                fadedLastRoll = null,
                moveTrail = null,
            )
        }
    }

    private fun offerUndo(before: GameState) {
        undoJob?.cancel()
        undoState = before
        _uiState.update { it.copy(canUndo = true) }
        undoJob = viewModelScope.launch {
            delay(5_000)
            clearUndo()
        }
    }

    private fun clearUndo() {
        undoJob?.cancel()
        undoJob = null
        undoState = null
        if (_uiState.value.canUndo) {
            _uiState.update { it.copy(canUndo = false) }
        }
    }

    private fun showDestroyed(values: DestroyedDiceValues?) {
        if (values == null) return
        destroyedJob?.cancel()
        _uiState.update {
            it.copy(
                destroyedValues = values.faces,
                destroyedForPlayerId = values.playerId,
            )
        }
        destroyedJob = viewModelScope.launch {
            delay(3_500)
            _uiState.update { it.copy(destroyedValues = emptyList(), destroyedForPlayerId = null) }
        }
    }

    private fun persist(state: GameState) {
        if (_uiState.value.debug.active) return
        saveQueue.save(state)
    }

    private fun setHint(message: String) {
        _uiState.update { it.copy(diceHint = message) }
    }

    private fun LegalAction.matches(piece: com.bihariludo.engine.PieceState): Boolean {
        if (kind == LegalActionKind.ENTER_BASE) {
            val owner = primaryPieceKey.playerId
            return piece.status == PieceStatus.BASE && piece.ownerId == owner
        }
        return piece.key in targetPieceKeys
    }

    override fun onCleared() {
        destroyedJob?.cancel()
        moveAnimationJob?.cancel()
        celebrationJob?.cancel()
        blockedJob?.cancel()
        returnJob?.cancel()
        threeSixesJob?.cancel()
        autoRunJob?.cancel()
        fadedJob?.cancel()
        saveQueue.close()
        super.onCleared()
    }

    private companion object {
        val DEBUG_GESTURE = GestureFeatures(
            pathLength = 120f,
            displacement = 120f,
            durationMs = 200,
            peakSpeed = 1f,
            averageSpeed = 0.6f,
            directionChanges = 1,
            intensity = 0.5f,
        )
    }
}

fun HiddenRole.label(): String = when (this) {
    HiddenRole.ADVANTAGED -> "Advantaged (higher six chance)"
    HiddenRole.DISADVANTAGED -> "Disadvantaged (lower six chance)"
    HiddenRole.NEUTRAL -> "Neutral"
}
