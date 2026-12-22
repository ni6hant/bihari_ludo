# Technical Architecture

## 1. Architectural summary
Use a **native, single-process Android application** with a platform-independent Kotlin game core. Do not introduce a backend or microservices for the initial offline pass-and-play scope.

```mermaid
flowchart TD
    UI[Jetpack Compose UI] --> VM[Game ViewModel]
    VM --> CORE[Pure Kotlin Game Engine]
    VM --> DICE[Dice Interaction Coordinator]
    DICE --> GESTURE[Gesture Motion Sampler]
    DICE --> PROFILE[Dice Profile / Outcome Service]
    DICE --> AUDIO[Dice Audio + Haptics]
    CORE --> STORE[Local Game Repository]
    STORE --> DB[(App-private persistence)]
    VM --> UI
```

The game engine owns rules and state transitions. Android-facing code gathers input and renders state; it must not duplicate rules in composables.

## 2. Technology selection
### Recommended stack
- **Kotlin:** best fit for Android, strong type system, null safety, coroutines, mature tooling, and direct framework access.
- **Jetpack Compose + Material 3:** declarative Android UI, state-driven rendering, accessibility semantics, and test support.
- **ViewModel + StateFlow:** lifecycle-aware presentation state.
- **Kotlin coroutines:** asynchronous audio/resource and persistence operations without blocking UI.
- **Android pointer input / gesture APIs:** primary dice-container motion input. The requirement is an on-screen gesture, so hardware accelerometer input is not mandatory. Optionally sample device sensors only if usability testing shows it materially improves the experience.
- **SoundPool or equivalent low-latency playback:** short repeated rattle samples; preload audio before interaction.
- **DataStore:** user preferences. Use Room only if structured saved-game/history queries justify it; otherwise a versioned JSON/protobuf snapshot in app-private storage is simpler.
- **JUnit, kotlinx-coroutines-test, Compose UI tests, Android instrumentation:** layered verification.

### Alternatives considered
- **Flutter/Dart:** viable cross-platform UI, but Android-specific touch/audio/haptics and an Android-only target make native Kotlin simpler.
- **Unity:** useful for rich 3D physics/game visuals, but adds engine/runtime complexity unnecessary for a 2D board game.
- **Godot:** reasonable for a game-first product, but the project benefits more from native Android lifecycle, accessibility, and audio integration than a separate game engine.
- **Rust core via JNI:** unnecessary initially; rules logic is not computationally demanding. Consider only if later profiling or cross-platform reuse justifies FFI complexity.
- **Backend/multiplayer services:** out of scope; would add operational and security burden without a stated requirement.

## 3. Component responsibilities and boundaries
### 3.1 Presentation
- Compose screens: player setup, rule configuration, board/game, pause/resume, post-game summary.
- Render immutable `GameUiState`; collect state from ViewModel.
- Dispatch intents (roll gesture completed, dice value dropped on a piece, gotti tap to assign the selected value, setting changed).
- Display legal actions supplied by the domain layer; never calculate authoritative legality independently.

### 3.2 Application coordinator
- ViewModel/use-case layer coordinates new game, roll lifecycle, move allocation, bonus runs, persistence, and UI state.
- Converts gesture samples into a roll request.
- Ensures one roll operation is active at a time and handles lifecycle cancellation.
- Exposes player-safe state only; hidden profile assignment is withheld until game end.

### 3.3 Domain/game engine
Pure Kotlin module/package, no Android dependencies.
Core concepts:
- `GameState`, `PlayerState`, `PieceState`, `StackState`, `TurnState`.
- `RuleSettings`, `DiceProfile`, `HiddenAssignment`.
- `GameEvent` (roll resolved, piece moved, capture, home reached, stack formed/broken, turn passed).
- `LegalAction` and `MovePlan`.
- Policies: `StackMovementPolicy`, `StackBlockingPolicy`, `StampPolicy`, `OpeningAttemptPolicy`, `BonusTurnPolicy`, `SixSequencePolicy`.
- `GameReducer` or equivalent deterministic transition API: `(state, event) -> validated next state`.
- Sequence transaction/snapshot mechanism to roll back pending actions when three consecutive sixes occurs.

Keep uncertain rules behind policies, so OD-001/OD-006/OD-007 can be changed without rewriting the board engine.

### 3.4 Dice interaction
Separate four responsibilities:
1. **Gesture sampler:** captures pointer displacement, duration, velocity, and direction changes; normalizes to a bounded motion feature vector. Distinguish intentional shake from accidental tap.
2. **Outcome service:** accepts normalized gesture features, profile settings, player identity, and entropy source; returns one or more face values plus reproducibility metadata.
3. **Profile policy:** maps Balanced/Red Six/Red One/Hidden Advantage to probability weights.
4. **Animation/audio controller:** animates container and dice; starts/stops preloaded rattle audio and optional haptics.

**Important fairness design:** A motion gesture cannot reliably guarantee unbiased randomness by itself. Use a cryptographically strong platform entropy source (e.g. `SecureRandom`) for unpredictable variation, with gesture features contributing a documented influence to the outcome mapping. Avoid a simple “distance equals face” mapping, which is predictable and gameable. Make the mapping deterministic when supplied a test seed. Do not claim physical-dice equivalence. Record profile, normalized gesture summary, outcome, and a non-secret audit identifier locally. Do not log hidden assignment in player-visible logs.

The probability profiles should be represented as explicit weights, e.g. six face weights per profile. Exact percentages are an open product decision, not to be invented as confirmed. Balanced uses equal weights. Red Six increases the six weight modestly; Red One increases the one weight modestly. Hidden Advantage applies different six weights to assigned roles while keeping assignment secret until game end. Use statistical tests with seeded runs and tolerances, not exact counts.

### 3.5 Audio and haptics
- Preload short rattle samples; optionally vary playback rate/volume by gesture intensity within safe limits.
- Avoid continuous high-volume playback; obey Android audio focus and app lifecycle.
- Stop sound on gesture end, cancellation, pause, navigation, or roll completion.
- Provide mute and volume controls. Haptics are optional and must respect system settings.
- Audio failure is non-fatal.

### 3.6 Persistence
Store:
- Versioned game snapshot (if resume is implemented).
- User preferences.
- Optional local event history for diagnostics and post-game summary.
Do not persist unnecessary sensor traces. Persist only normalized summary fields needed for reproducibility/diagnostics. Use app-private storage and schema versioning.

## 4. Dice outcome model
Represent profile probabilities as normalized integer weights to avoid floating-point ambiguity. For each face `i`, `p(i) = w(i) / sum(w)`. The profile policy chooses weights; the outcome sampler chooses a face using an entropy draw. Gesture features influence the selection in a documented bounded manner, such as a motion-derived mixing input to the entropy selection, but must not make outcomes trivially predictable. Keep this algorithm behind `DiceOutcomeProvider` and test:
- Equal weights for Balanced.
- Relative probability ordering for biased profiles.
- Hidden role isolation and end-game disclosure.
- Same seed + same motion + same profile gives same output in tests.
- Statistical distribution over a sufficiently large deterministic sample.

Product owner must approve actual weights and degree of gesture influence before release. Do not silently choose aggressive biases.

## 5. Domain state and event flow
```mermaid
sequenceDiagram
    participant P as Player
    participant UI as Compose UI
    participant VM as ViewModel
    participant D as Dice Coordinator
    participant E as Game Engine
    P->>UI: Shake/drag dice container
    UI->>D: Motion samples
    D->>D: Normalize gesture; animate/rattle
    D->>D: Resolve outcomes using profile policy
    D->>VM: Dice result
    VM->>E: RollResolved event
    E->>VM: Validated state + legal actions
    VM->>UI: Dice tokens and legal moves
    P->>UI: Assign value to piece
    UI->>VM: Move intent
    VM->>E: MoveRequested event
    E->>VM: Next state / queued bonus
    VM->>UI: Updated board
```

Three-sixes handling should be transactional: retain a baseline snapshot for the active roll sequence; if the third consecutive six is reached, restore the baseline and pass the turn. Bonus events generated by the voided sequence are discarded. The engine, not UI animation, determines whether a move is committed.

## 6. Data model outline
| Entity | Important fields |
|---|---|
| GameState | gameId, players, activePlayerId, settings, board, turn, phase, eventSequence |
| RuleSettings | stack options, pass policy, threeSixes, homeBonus, cutBonus, freezeKiller, diceProfile |
| PlayerState | id, displayName, colour, pieces, openingPrivilegeConsumed |
| PieceState | id, ownerId, boardPosition/base/home, stackId?, status |
| StackState | id, ownerId, pieceIds, rank, position |
| TurnState | rollSequence, consecutiveSixes, availableDiceTokens, usedTokens, pendingBonuses, frozenPieceIds, sequenceBaseline |
| DiceRollRecord | faces, profile, motionSummary, playerId, timestamp, auditId |
| HiddenAssignment | player/role mapping, concealed until game end |

Use stable IDs rather than relying on list order. Ensure serialization is versioned.

## 7. API/interface contracts (internal)
Suggested domain boundaries:
- `GameEngine.newGame(config): GameState`
- `GameEngine.legalActions(state): List<LegalAction>`
- `GameEngine.apply(state, action): TransitionResult`
- `DiceOutcomeProvider.roll(request): DiceRollResult`
- `GestureNormalizer.normalize(samples): GestureFeatures`
- `GameRepository.save(snapshot)` / `load(): Snapshot?`
- `GameSettingsRepository.read()` / `write(settings)`

These are conceptual contracts, not a mandate for a specific class layout. Keep public interfaces small and avoid abstractions without multiple real consumers.

## 8. Security, privacy, and fairness
- No network/backend required.
- No external telemetry or analytics by default.
- Keep hidden assignment out of normal player UI and routine logs.
- Use platform entropy; do not use `Random()` seeded only from wall-clock time for gameplay.
- Keep diagnostic data local and minimal.
- Explain dice profiles clearly so players understand that some modes intentionally alter probabilities. Hidden Advantage must be disclosed after the game; it should not be represented as fair/equal dice.
- Because hidden bias can undermine trust, consider a pre-game notice that a secret asymmetric profile is active without revealing assignments.

## 9. Deployment and environment
- Build a standard Android APK/debug build from Android Studio/Gradle.
- Inspect Windows 10, installed JDK, Android SDK, Gradle wrapper availability, emulator/device API, and connected USB device before choosing minimum SDK or changing toolchain.
- Use `adb devices` to verify device availability; do not assume a particular device identity.
- Install/run debug build on connected device when authorized and available.
- Do not require cloud infrastructure or online services.

## 10. Architecture decisions
| ADR | Decision | Rationale | Trade-off |
|---|---|---|---|
| ADR-001 | Native Kotlin Android app | Direct Android APIs, strong ecosystem, one target platform | No immediate iOS build |
| ADR-002 | Pure Kotlin rules engine | Determinism and unit testing independent of UI | Requires careful domain modelling |
| ADR-003 | Compose UI | State-driven UI and modern Android support | Compose learning/debug overhead if repo is legacy Views |
| ADR-004 | Local-only initial release | Matches stated scope; avoids backend complexity | No online play/sync |
| ADR-005 | Gesture-influenced dice outcome service | Meets distinctive interaction while keeping algorithm testable | Must tune influence and explain fairness limitations |
| ADR-006 | Policies for ambiguous rules | Isolates product decisions | Slight additional structure, justified by real ambiguity |

If an existing repository already uses a sound compatible UI stack, inspect it and preserve it unless a migration is demonstrably necessary.

## 11. As-built implementation update

The repository now contains the implemented Android application and the pure-Kotlin engine.

### Modules and runtime

- `:engine` is a Kotlin/JVM module with the board topology, models, policies, deterministic `GameEngine` facade, validation and JUnit tests. It has no Android dependency. The facade delegates to `MoveRules`, `CaptureResolver`, `TurnManager`, `StackNormalizer`, `GameStateValidator` and `GameEvents`.
- `:app` is a single-activity Compose application. `GameViewModel` owns the authoritative `GameState`, exposes a player-safe `GameUiState`, and dispatches intents into the engine. Supporting classes keep responsibilities separate: `GameUiProjector` (safe projection/legality), `GameSaveQueue` (serialized persistence), `DebugGameSession` (debug mutations), `SetupEditor` (setup state) and `GameSummaryFactory` (post-game disclosure).
- Compose screens: setup, game board, rules/settings dialog and post-game summary. `BaseDiceConsole` anchors the die and earned values to the active player's base yard, oriented toward their seat; its pickup area is larger than the visible die, only that square accepts shake/drag input, and once picked up the released die follows the finger and then flies to the screen edge in the flick direction, tumbling and holding its settled face. Earned value chips are large, number-only and draggable: `LudoBoard` resolves a drop point (in root coordinates, against each gotti's recorded bounds plus a padded drop zone) to a gotti and calls `GameViewModel.onValueDropped(tokenId, pieceKey)`, which revalidates through the engine. `MoveTrail` renders accepted moves one square at a time (with a tap sound per step); `BlockedPathDetector` explains illegal drops as a red path/cross overlay; engine capture/home events drive a centre-board celebration plus knife/chime sounds, eliminated gottis slide back to base, and three sixes raise a notice in the player's square. The board draws only two direction arrows per colour (a diagonal ring turn beside each base and a curved turn into the home lane at each arm tip), with no per-square chevrons; home gottis cluster inside their triangle.
- `SoundPool` plays a preloaded generated rattle. `DiceAudioController` handles audio focus and lifecycle release. Haptics use the Compose platform feedback API.
- Persistence uses a versioned Gson snapshot in app-private storage plus a `SharedPreferences` preference store. `GameSnapshotCodec` checks the version prefix and engine validation before resume; corrupt snapshots are preserved for diagnosis.
- Hidden Advantage data remains in internal state and the private snapshot. UI projection removes it during play, and the summary factory refuses to run before game over.
- A debug-only sandbox (`BuildConfig.DEBUG`) can mutate rules, pieces, turns and dice values in memory. Debug mutations are deliberately excluded from persistence.

### Compatibility and toolchain

- `minSdk` 26, `compileSdk`/`targetSdk` 36.
- Verified on a Xiaomi M2101K6P running Android API 36.
- Gradle 8.11.1, AGP 8.10.1, Kotlin 2.0.21, Compose BOM 2025.05.00, JDK 21.
- The offline dependency cache determined some pinned test dependencies; see `app/build.gradle.kts`.

### Additional decisions

| ADR | Decision | Rationale | Trade-off |
|---|---|---|---|
| ADR-007 | Debug sandbox is gated by `BuildConfig.DEBUG` and never persisted | Lets rules, rollback, bonuses and hidden disclosure be exercised without weakening normal play or corrupting saved state | Debug state is lost on exit/process death by design |
| ADR-008 | Use `SharedPreferences` for this build instead of DataStore | The offline toolchain cache had no DataStore artifact; preferences are small and native | Less structured than DataStore; isolated in `AppPreferences` for later replacement |
| ADR-009 | The active base die square is the only roll surface; the released die flies out and settles on the board | Keeps each player's control at their own seat while making the die a board object rather than a permanent box | Die outcome is still entropy-plus-motion, not physical-dice simulation |
| ADR-010 | Dice values are spent by dragging the exact chip onto a gotti (any order) or by tapping a gotti to assign the selected value (auto-advancing first-to-last); a run auto-applies only when every allocation is identical | Removes select-then-tap token guessing (the Yellow 6-6-4 bug) and auto-use of a lone 6; lets a player use a later value before a 6, or a 6 on an already-out gotti | Drag targets are dense board tokens; tap-to-assign is the accessible fallback |
| ADR-011 | Stacks move face ÷ rank (divisibility still required), never form on stars, and break on stars and anywhere in the home lane | Matches the corrected Bihari stack semantics while keeping one formation model in `MoveRules`/`StackNormalizer` | A stack on progress 51 uses `StackState.cell = -1` (shared ring cell index space is unchanged) |
