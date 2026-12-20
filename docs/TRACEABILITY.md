# Requirement Traceability

Status values: **Implemented and verified**, **Implemented but not yet verified**, **Not implemented**, **Blocked**, **Deferred**. Evidence was produced on Windows 10 with JDK 21, Gradle 8.11.1 and a Xiaomi M2101K6P on Android API 36. Latest recorded run: **61 engine tests, 47 app JVM tests, 12 connected UI tests; 120 total, 0 failures**.

## Functional requirements

| ID | Implementation | Evidence | Status |
|---|---|---|---|
| FR-001 New game/player setup | `SetupScreen`, `GameViewModel.startGame`, `GameEngine.newGame` | `BoardAndSetupTest`, `SetupScreenTest` (colour-only setup, no name field, fixed 2/3/4 colour line-ups); manual 2- and 4-player starts on device | Implemented and verified |
| FR-002 Pre-game rule configuration | `SetupScreen`, `RuleSettings`, `RulesAndSettingsDialog`, `GameIcons` | Defaults shown with vector pictograms; engine uses locked immutable settings; defaults asserted in setup/engine tests | Implemented and verified |
| FR-003 Stack creation/movement | `StackNormalizer`, `StackMovementPolicy`, `MoveRules.movementDistance` (face ÷ rank), base-entry logic | `MovementAndStackTest` + `StackSemanticsTest` (divided movement for 2/3/4, no formation on spawn/Pakki stars, break on star and in final five home squares, stack survives on progress 51, disabled size, six-only entry, entry does not advance six) | Implemented and verified |
| FR-004 Stack blocking/passing | `StackBlockingPolicy`, `pathBlocked`, `canLandOn`, `BlockedPathDetector` | `MovementAndStackTest` + `StackSemanticsTest` (pass ON/OFF, exact landing on safe and on a higher non-safe stack coexists, blocking resumes after the stack moves, same-colour pass-over and rank-raising merge); `BlockedPathDetectorTest` for the red path/cross reasons | Implemented and verified |
| FR-005 Stamp breaks stack | `StampPolicy`, `CaptureWholeStackStampPolicy`, `captureAt` | `MovementAndStackTest.stampCapturesWholeStack...`; state validation | Implemented and verified |
| FR-006 Gesture dice interaction | `GestureNormalizer`, `diceGestureInput`, `BaseDiceConsole`, `DiceAudioController` | `GestureNormalizerTest` (small/large/tap/slow/shake), `GameScreenTest` base-die shake for different seats; device shake smoke; audio lifecycle code-reviewed | Implemented and verified |
| FR-007 Four dice profiles | `DiceWeights`, `DefaultDiceOutcomeProvider`, `HiddenAssignmentFactory` | `DiceOutcomeProviderTest`, `HiddenAssignmentFactoryTest`, `SummaryScreenTest`, `GameSummaryFactoryTest` | Implemented and verified |
| FR-008 Three consecutive sixes | `GameEngine.roll`, `TurnBaseline`, `restoreBaseline`, `ThreeSixesNotice` overlay + fail sound | `SixOpeningBonusTest` rollback/forfeit, setting OFF; roll records marked void; `GameScreenTest.threeSixesNoticeShowsInPlayerSquare`; one-second notice played in the player's square | Implemented and verified |
| FR-009 Chained values/manual allocation | `LegalAction`, `GameEngine.legalActions`, large draggable `DiceValueChip`s, `GameViewModel.onValueDropped`, no auto-apply | `ManualAllocationAndDeterminismTest`, `StackSemanticsTest.yellowSixSixFourCanUseFourFirstAndMovesForward` (6-6-4 regression: the 4 is spent first and moves forward exactly 4), `StackSemanticsTest.sixCanMoveAnExistingGottiInsteadOfBringingOneOut`, `GameUiProjectorTest` (no re-roll while a value waits, re-roll after use), `GameScreenTest` drag-value-onto-piece dispatch; ambiguous taps never guess a token | Implemented and verified |
| FR-010 Home-ee bonus | `queueBonus`, `settleSequence` | `SixOpeningBonusTest` home with six/non-six, exactly one bonus; `CorrectionRound2Test` Home-ee is kept behind the six-continue and after a later value is spent, and all queued values can carry one gotti exactly home | Implemented and verified |
| FR-011 Cut-tee bonus/freeze | `queueBonus`, `frozenPieceKeys`, `settleSequence`, capture celebration + knife/return sounds | `SixOpeningBonusTest` capture, freeze ON/OFF, exactly one Cut-tee for a stacked formation stamping a stack; `CorrectionRound2Test` triple/quad kills also earn exactly one; `StackSemanticsTest.cutTeeEliminatedGottiReturnsToItsOwnBaseSquare`; `GameScreenTest.captureCelebrationShowsInCentreSquares` and `returningGottiShowsOnItsWayHome` | Implemented and verified |
| FR-012 Three-sixes precedence | Baseline restore before bonus settlement | `SixOpeningBonusTest.threeSixesRollsBackCapture...` | Implemented and verified |
| FR-013 Opening attempts | `ThreeIndividualOpeningAttempts` (eligible only until the opening six), `TurnManager` | `SixOpeningBonusTest` three tries until first exit, six consumes them for good; `CorrectionRound2Test.eliminatedBackToBaseGetsOnlyOneRollNotOpeningThree` | Implemented and verified |
| FR-014 Piece interaction/feedback | `LudoBoard`, `BoardTokens` highlight levels, `BaseDiceConsole` (wider pickup), `DiceValueChip` (number-only previews), legal-action highlighting, per-colour direction arrows (diagonal ring turn + curved home-lane turn), blocked-path overlay, step taps, home-gotti clustering | `GameScreenTest` piece tap/drag, number-only preview, celebration and notice semantics; `BlockedPathDetectorTest`; `BoardTokensHighlightTest` for assignment highlighting and hover strengthening; `BoardAndSetupTest.cornerTurnArrowsSitBesideEachBaseAndHomeTurnIsAtTheArmTip`; manual rendering on device | Implemented and verified |
| FR-015 Explicit deterministic state | `GameState`, `TurnState`, `Transition`, validation | `ManualAllocationAndDeterminismTest`, `FullGameSimulationTest`, `GameSnapshotCodecTest` | Implemented and verified |
| FR-016 Completion/post-game disclosure | Win detection, `GameSummaryFactory`, `SummaryScreen` | `MovementAndStackTest.allPiecesHomeEndsGame`, `FullGameSimulationTest`, `SummaryScreenTest`, `GameSummaryFactoryTest` | Implemented and verified |
| FR-017 Audio/haptics/accessibility controls | `DiceAudioController`, `AppPreferences`, semantics, toggles | Device shake smoke with no crash; controls visible; no audio-latency measurement; see NFR-011 limitation | Implemented and verified |
| FR-018 Preferences/recovery | `AppPreferences`, `GameRepository`, `GameSnapshotCodec`, resume dialog | `GameSnapshotCodecTest`; manual save, force-stop, relaunch and resume on device | Implemented and verified |

## Non-functional requirements

| ID | Evidence | Status |
|---|---|---|
| NFR-001 Performance | Pure engine transitions are fast in tests; no FPS frame profiling was performed on device | Implemented but not yet verified |
| NFR-002 Audio latency | SoundPool preloads the generated rattle and stops on lifecycle events; latency was not measured | Implemented but not yet verified |
| NFR-003 Determinism | `ManualAllocationAndDeterminismTest`, deterministic full-game simulation | Implemented and verified |
| NFR-004 Reliability | Immutable transitions, validation, transactional three-sixes rollback tests | Implemented and verified |
| NFR-005 Compatibility | minSdk 26, compile/target 36; installed and exercised on API 36 device. Other API levels not tested | Implemented and verified |
| NFR-006 Maintainability | `:engine` is pure Kotlin with no Android imports; engine collaborators, app services and Compose sections are separated by responsibility | Implemented and verified |
| NFR-007 Testability | Engine, gesture, profile, gesture-normalizer and snapshot tests run without UI | Implemented and verified |
| NFR-008 Usability | Each configurable rule has a description and visible default; rules sheet available in-game | Implemented and verified |
| NFR-009 Privacy | `aapt2 dump permissions`: no network permission; no analytics/backend code | Implemented and verified |
| NFR-010 Resource use | Audio is released on dispose and stopped on pause; no persistent background work. No profiler run | Implemented but not yet verified |
| NFR-011 Accessibility | Text/shape/icon indicators, content descriptions, large controls. Dense board tokens can be below 48dp, a known limitation | Implemented but not yet verified |
| NFR-012 Reproducibility | Versioned snapshot, safe roll metadata, profile/gesture summary, hidden assignment excluded from records | Implemented and verified |

## Security and privacy requirements

| ID | Evidence | Status |
|---|---|---|
| SEC-001 No network/backend | Manifest declares no network permission; aapt2 confirms only AndroidX's private dynamic-receiver permission | Implemented and verified |
| SEC-002 No credentials; app-private storage | No secrets in source; preferences and snapshot live in app-private storage; backup disabled | Implemented and verified |
| SEC-003 Hidden assignment secrecy | UI projection sets `hiddenAssignment = null`; summary factory refuses to run before game over; roll records/events exclude roles; tests assert no role text. Debug roles appear only in the `BuildConfig.DEBUG`-gated sandbox, whose changes are never persisted | Implemented and verified |
| SEC-004 Validate actions/persisted state | Engine revalidates every action; snapshot prefix/version and engine state validation; corrupt snapshot preserved | Implemented and verified |
| SEC-005 No destructive operations | Only local Git checkpoints; no remotes or history-rewriting commands were used | Implemented and verified |

## Known limitations and open items

- Product-owner approval is still missing for exact dice weights, stamp trigger details, freeze interpretation and bonus semantics. Documented provisional policies are used.
- Audio and haptics work through platform APIs and are non-fatal when unavailable, but audible latency and quality were not objectively measured.
- Performance, memory and 60 FPS targets were not profiled.
- Board piece touch targets are constrained by the dense 15×15 board; semantics and the dice-value tray provide alternate information, but this is an accessibility limitation.
- Hidden Advantage disclosure is verified by summary/factory/unit tests, not by completing a full hidden-profile game manually on the device.
- Only one physical device (Android 16 / API 36) was available. API 26–35 and landscape/tablet behaviour are unverified.
- Board direction is shown by two arrows per colour (diagonal ring turn beside each base, curved turn into the home lane at each arm tip); there are no per-square chevrons. The home lane (progress 51 entry square plus the final five coloured squares) is kept off the shared ring to avoid ambiguous token overlap.
- The reported Yellow 6-6-4 backward move was traced to the old select-a-value-then-tap flow, which silently pre-selected the first matching token (a 6) instead of the intended 4. Allocation is now drag-the-exact-value, taps never guess between tokens, and `StackSemanticsTest.yellowSixSixFourCanUseFourFirstAndMovesForward` covers the scenario. The related "6 with a gotti inside home lost the choice" report is covered by `sixWithGottiInHomeLaneKeepsTurnAndOffersBothChoices` and `sixCanMoveAnExistingGottiInsteadOfBringingOneOut`: a 6 always offers both entry and moving an out gotti while the turn stays in allocation.
- Opening three-roll tries apply only until the first gotti ever leaves the yard; after that a player eliminated back to base gets one normal roll. Home-ee earned with a 6 is settled after the six-continue roll and is never discarded by spending a later value. Each capture earns exactly one Cut-tee run regardless of stack ranks.
- Team/cross-board mode is deferred and not implemented.
- The shell environment prints an unrelated `cmd_aliases.cmd` warning; Gradle itself reports `BUILD SUCCESSFUL` for the commands listed in `.agent/STATE.md`.
