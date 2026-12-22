# Implementation Plan

## Execution principles
Follow milestones in dependency order. Each milestone is independently verifiable. Do not begin UI polish before the rules model is stable. Use the acceptance criteria in `SRS.md` as the authoritative checklist and `ARCHITECTURE.md` for component boundaries.

## Milestone 0 — Repository and environment reconnaissance
**Objective:** Understand the existing repository and Windows/Android environment before changes.
- **Scope:** Inspect Git status/history, files, Gradle/JDK/Kotlin/Android SDK versions, Android Studio/tool availability, and connected device via ADB.
- **Prerequisites:** Repository access.
- **Expected files/components:** No application changes; concise environment note in `.agent/STATE.md`.
- **Dependencies:** None.
- **Tests:** Verify Gradle wrapper and `adb devices`; record toolchain and device API where available.
- **Completion:** Existing user changes preserved; actual toolchain constraints documented; no unnecessary SDK/JDK replacement.

## Milestone 1 — Specification reconciliation and project foundation
**Objective:** Establish the app skeleton and freeze implementable defaults.
- **Scope:** Confirm requirement ambiguities against OD-001–OD-011; if no human response is available, implement provisional defaults and isolate them. Create package/module structure, Gradle configuration, Compose entry point, `.gitignore`, baseline test setup.
- **Prerequisites:** Milestone 0.
- **Expected files/components:** Gradle project, app module, domain module/package, initial screen, test source sets, `.gitignore`.
- **Dependencies:** Toolchain discovery.
- **Tests:** Clean build; launch empty shell on connected device if available.
- **Completion:** Reproducible baseline build; app launches; toolchain versions documented.

## Milestone 2 — Domain model and standard board rules
**Objective:** Implement deterministic Ludo state and standard movement foundations.
- **Scope:** Board topology, players, pieces, base/track/home positions, turn ownership, legal moves, win condition, event/state model.
- **Prerequisites:** Milestone 1.
- **Expected files/components:** Pure Kotlin domain models, board definition, game reducer/engine, unit tests.
- **Dependencies:** None beyond project foundation.
- **Tests:** Unit tests for entry, movement, safe squares/capture baseline, home lane, win condition, invalid actions.
- **Completion:** Domain tests pass without Android runtime; state transitions are deterministic.

## Milestone 3 — Bihari rules engine
**Objective:** Implement the differentiating rule set and rule precedence.
- **Scope:** Stack formation/rank, divisibility movement, blocking, stamp policy, three-sixes transactional rollback, dice-token allocation, bonus queues, frozen killer, opening attempts.
- **Prerequisites:** Milestone 2.
- **Expected files/components:** Rule settings, policy implementations, turn/sequence state, move planner, rollback support, extensive table-driven tests.
- **Dependencies:** Stable board model.
- **Tests:** All FR-003–FR-013 branches; combinations and precedence; regression tests for rollback and bonus interactions.
- **Completion:** Each relevant requirement has passing tests; ambiguous policies are named/configurable; no rule is implemented only in UI.

## Milestone 4 — Dice profiles and gesture outcome pipeline
**Objective:** Implement the on-screen shake/drag input and profile-based dice outcome service.
- **Scope:** Gesture sampling/normalization, minimum gesture threshold, outcome provider, four profiles, hidden assignment lifecycle, deterministic test entropy, motion-linked animation events.
- **Prerequisites:** Milestones 1 and 3 (domain interface can be stubbed until engine integration).
- **Expected files/components:** Gesture coordinator, dice profile model, outcome sampler, tests, profile configuration.
- **Dependencies:** Product confirmation of probability weights is preferred; if unavailable, use conservative documented provisional constants and label them provisional.
- **Tests:** Gesture normalization; same-seed reproducibility; profile weight ordering; statistical sanity tests; hidden-assignment secrecy at UI boundary.
- **Completion:** No tap-only roll path is the default; gesture contributes to roll request; all four profiles are covered by tests.

## Milestone 5 — Audio/haptics and dice interaction UX
**Objective:** Deliver tactile dice-container interaction.
- **Scope:** Preloaded rattle sound, gesture-responsive playback, container animation, optional haptics, mute/volume preferences, lifecycle cleanup.
- **Prerequisites:** Milestone 4.
- **Expected files/components:** Audio controller, haptics adapter, Compose dice container, settings controls.
- **Dependencies:** Audio assets; no network assets.
- **Tests:** Unit tests for controller lifecycle where possible; instrumented test for sound toggle and interaction; manual latency/listening check on physical device.
- **Completion:** Sound responds to movement, stops correctly, and does not block gameplay; fallback works without audio/haptics.

## Milestone 6 — Game UI and manual dice allocation
**Objective:** Implement setup, board, player interaction, and chained-value assignment.
- **Scope:** Player setup, rule configuration, board/piece rendering, legal move highlighting, dice-token tray, manual allocation (auto-run only when every allocation is identical), turn/bonus messaging.
- **Prerequisites:** Milestones 2–5.
- **Expected files/components:** Compose screens/components, ViewModels, UI state mappers, accessibility semantics.
- **Dependencies:** Stable engine and dice pipeline contracts.
- **Tests:** Compose UI tests for setup, settings defaults, move allocation, blocked moves, turn transitions, bonus indicators.
- **Completion:** Primary workflow playable from new game through movement; UI never bypasses domain legality.

## Milestone 7 — Persistence, lifecycle, and post-game summary
**Objective:** Make the app robust to interruption and provide end-of-game disclosure.
- **Scope:** Preferences, optional saved game snapshot, state migration, resume/discard flow, post-game summary including hidden profile assignment and settings.
- **Prerequisites:** Milestone 6.
- **Expected files/components:** Repository implementation, serializers/migrations, resume UI, summary UI.
- **Dependencies:** Stable state schema.
- **Tests:** Snapshot round-trip, corrupt snapshot handling, process/lifecycle interruption, hidden assignment disclosed only after game completion.
- **Completion:** Saved state restores consistently or fails safely; post-game report is correct.

## Milestone 8 — Integration, device validation, and hardening
**Objective:** Verify the complete application against all acceptance criteria.
- **Scope:** Full end-to-end playthroughs, edge-case regression, performance, accessibility, privacy/permission review, audio and gesture tuning.
- **Prerequisites:** Milestones 0–7.
- **Expected files/components:** Test suite, bug fixes, updated docs, release notes/build instructions.
- **Dependencies:** Physical Android device where available.
- **Tests:** Full build/test suite; install/launch with ADB; play representative games including 6-6-6 rollback, stack block/stamp, home/cut bonuses, hidden profile reveal, and opening attempts.
- **Completion:** All Must requirements classified with evidence; no unresolved critical defect; environment-limited tests documented.

## Milestone 9 — Final verification and local Git checkpoint
**Objective:** Produce a reproducible, documented project state.
- **Scope:** Clean build, run tests, inspect Git diff/status, review secrets and `.gitignore`, update README/architecture/SRS traceability and `.agent/STATE.md`, create final meaningful local commit.
- **Prerequisites:** Milestone 8.
- **Expected files/components:** Final documentation, state file, verified APK only if appropriate to repository policy.
- **Dependencies:** All implementation milestones.
- **Tests:** Repeat relevant clean build and test commands; verify install/run result.
- **Completion:** Final report includes requirement status, test/build evidence, device result, Git report, and known limitations.

## Cross-cutting test matrix
| Area | Test type | Required evidence |
|---|---|---|
| Stack rules | Unit/property | Divisibility, rank pass/block, exact landing, stamp break |
| Six sequence | State-machine | 6-6-6 rollback and turn forfeiture; non-six reset |
| Bonuses | Unit/integration | Home/cut bonus, killer freeze, sequence precedence |
| Opening | State-machine | Three initial attempts only; no reset after all pieces return |
| Dice profiles | Unit/statistical | Weight ordering, deterministic seeded behaviour, hidden assignment |
| Gesture | Unit/UI/device | Threshold, motion features, no duplicate roll, responsiveness |
| Audio/haptics | Instrumented/manual | Start/stop, mute, lifecycle cleanup, device fallback |
| UI allocation | Compose UI | Manual allocation for every value; six sequences may be rolled completely first (6, 6, 4); a run auto-applies only when every allocation is identical |
| Persistence | Unit/instrumented | Round-trip and corrupt-state recovery |
| Security/privacy | Review | No unnecessary network permission, no hidden assignment leak |

## Requirement traceability
Maintain a table or machine-readable checklist mapping FR/NFR/SEC IDs to implementation modules, tests, and status. Update it as requirements are completed. Use status values required by `AGENT_PROMPT.md`: implemented and verified; implemented but not yet verified; not implemented; blocked; deferred.

## Current execution status (2026-12-20)

| Milestone | Status | Evidence |
|---|---|---|
| 0 Repository/environment reconnaissance | Complete | Windows 10, JDK 21, Gradle 8.11.1, SDK 36, API 36 device documented in `.agent/STATE.md` |
| 1 Specification reconciliation/foundation | Complete | Compose project, `:engine` module, wrapper and baseline build |
| 2 Domain model/standard board rules | Complete | Engine models, topology, validation and JUnit suite |
| 3 Bihari rules engine | Complete | Stack/block/stamp, six rollback, allocation, bonuses, freeze, opening tests |
| 4 Dice profiles/gesture pipeline | Complete | Four profiles, hidden assignment, seeded outcome and gesture tests |
| 5 Audio/haptics/dice UX | Complete | SoundPool rattle/tap/knife/home sounds, lifecycle stop/release, base-die gesture, held settled face, board die overlay |
| 6 Game UI/manual allocation | Complete | Setup, seat-oriented base console, board with per-colour direction arrows, large draggable value chips (any order), blocked-path overlay, centre celebrations, manual allocation with six accumulation and identical-outcome auto-run, rules dialog |
| 7 Persistence/lifecycle/summary | Complete | V7 snapshot, corruption handling, resume/discard, hidden summary, final standings |
| 8 Integration/device/hardening | Complete | API 36 install/run, process-death resume, Compose UI tests including drag-to-gotti |
| 9 Final verification/checkpoint | Complete | Documentation and local Git checkpoints; no critical defect known |
| 10 Play Store correction round + signed release | Complete | Divided stack movement, star/final-five stack breaking, optional-6 and Yellow 6-6-4 regressions, signed APK/AAB at versionCode 3 / 1.2.0 |
| 11 Second correction round + signed release | Complete | Number-only previews, wider die/drop targets, assignment highlighting, home-gotti clustering, return-slide + three-sixes notices, opening-only-at-start, exact home entry, Home-ee behind six-continue, single Cut-tee, screen-clamped die flight; signed APK/AAB at versionCode 4 / 1.3.0 |
| 12 Direction arrows + release | Complete | Per-colour diagonal ring-turn and curved home-lane arrows; signed APK/AAB at versionCode 6 / 1.5.0 |
| 13 App identity + Play Store package | Complete | App id `com.ni6hant.bihari_ludo` (v1.6.0); `playstore/` listing assets, privacy policy, screenshots and publishing checklist; first store AAB/APK at versionCode 8 / 1.7.0 |
| 14 Use-every-roll + allocation/UX round | Complete | Use-every-roll option, roll-then-allocate sequences, kills/deaths badges, underlined values, home lock, stack break in the home lane, home-drop crash fix; signed APK/AAB at versionCode 9 / 1.8.0 |
| 15 Six-lock + home geometry round | Complete | Six chains must be rolled out before allocation; five-box home lane with home at the centre marker; V4 snapshots; signed APK/AAB at versionCode 10 / 1.9.0 |
| 16 Seat blueprint + auto-run | Complete | `BoardTopology.Seat` drives every colour; auto-run covers every no-choice state |
| 17 Settings, backgrounds and menu | Complete | Gear settings sheet (volume, vibration, background), six owner photos, New Game/Continue at the top, back-gesture lock |
| 18 Rank system + winner celebration | Complete | Play continues after the first winner; five-second win party, per-colour jingles, "Winner 1st" labels |
| 19 Achievements + fun stats | Complete | Twelve medals with banner, stings, spoken lines and end-screen recap; six superlatives on the end screen |
| 20 Visual cue round | Complete | Isometric shivering die, wobbling decision values, slow die fade, larger gottis, pale home pads, free die drag, small-flick rolls |

Latest verification commands:

```text
.\gradlew.bat --offline :engine:test :app:testDebugUnitTest :app:assembleDebug :app:assembleDebugAndroidTest
.\gradlew.bat --offline :app:connectedDebugAndroidTest
.\gradlew.bat --offline :app:assembleRelease :app:bundleRelease
```

Latest recorded result: **180 tests, 0 failures** (85 engine, 67 app JVM, 28 connected UI). Remaining known limitations are tracked in `docs/TRACEABILITY.md` (audio/performance profiling, dense-board touch targets, single device API level, provisional product weights).
