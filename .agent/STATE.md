# Agent Implementation State

## Project status
- Phase: Milestones 0–8 complete plus post-review UX/rule refinements; Milestone 9 documentation refresh and local checkpoint.
- Overall status: Feature-complete offline local Android Ludo app. No critical blocker.
- Latest build: `.\gradlew.bat --offline :app:assembleDebug` successful.
- Latest tests: engine 42/42, app JVM 31/31, connected Android UI 8/8. Total 81 tests, 0 failures.

## Environment (verified 2026-12-19)
- Windows 10 (10.0.19045), PowerShell 7.7.1, JDK 21 (Temurin 21.0.10).
- Gradle wrapper 8.11.1; AGP 8.10.1; Kotlin 2.0.21; Compose BOM 2025.05.00.
- Android SDK `C:\Android`; platforms 34/35/36; adb 37.0.0.
- Connected USB device: Xiaomi M2101K6P, API 36 (`ab082808`, authorized).
- Android Studio is not installed. The offline dependency cache requires pinned compatible test dependencies in `app/build.gradle.kts`.
- The shell wrapper prints an unrelated `cmd_aliases.cmd` warning and reports exit code 1 even when Gradle prints `BUILD SUCCESSFUL`; Gradle task outcomes are authoritative.

## Completed work
- Milestones 0–3: repo/environment recon, Compose foundation, pure-Kotlin engine, board topology, Bihari stack/block/stamp/six/bonus/opening rules, rollback, validation and tests.
- Milestone 4: four dice profiles with provisional documented weights, hidden assignment factory, entropy boundary, gesture normalization and outcome provider.
- Milestone 5: generated preloaded rattle WAV, SoundPool controller, board-wide shake gesture, die overlay animation, haptics and preferences.
- Milestone 6: setup screen, board renderer, active-seat docks, manual dice allocation, single-action auto-apply, rules dialog and turn UI.
- Milestone 7: versioned V2 snapshot repository, validation, corruption preservation, resume/discard and post-game summary with hidden disclosure.
- Milestone 8: API 36 device validation, save/force-stop/resume, process-death persistence, 4-player order/layout inspection, connected Compose tests.
- Latest refinements:
  - Board colours/turn order Red → Blue → Yellow → Green; seats Red left, Blue bottom, Yellow right, Green top.
  - Active dock follows the player's seat and is oriented to that side; pinwheel placement avoids covering the active base.
  - No permanent dice box: shaking anywhere on the board takes out a floating die that tumbles and settles with the result.
  - Home lane sits inside its arm and no longer overlaps the shared ring; the floating die is smaller and tumbles after release before settling, keeping the roller's colour.
  - Base entry requires a 6, consumes it, and does not also advance the gotti six places.
  - A stacked formation cutting a stack earns a double Cut-tee; normal capture remains one run.
  - Player badges no longer show a numeric home counter; home gottis render individually inside the centre home triangles so remaining pieces can be counted from the board.
  - Home Spawn and Pakki stars use the checked positions: spawns at ring 12/25/38/51 and safe/rest stars eight cells behind at 4/17/30/43. Both stars are safe.
  - Debug-build sandbox added: force/roll dice values, edit any piece, switch turns, add values/extra rolls/bonuses, change all rule settings and profiles mid-game, and declare a winner. Debug sessions are memory-only and never overwrite the saved snapshot; hidden roles are visible only inside the explicit debug menu.
  - Player name entry removed; colours (Red/Blue/Yellow/Green) are the identities, with turn seating still fixed by colour. Three-player setup offers RBY, RBG and RYG palettes.
  - Vector pictograms added alongside rule toggles, player-count choices, sound/haptic options and the start action; the rules dialog and summary reuse the same rule icons.
  - Modularization pass: engine collaborators (`MoveRules`, `CaptureResolver`, `TurnManager`, `StackNormalizer`, `GameStateValidator`, `GameEvents`), app services (`GameUiProjector`, `GameSaveQueue`, `DebugGameSession`, `SetupEditor`) and split Compose files for setup, board rendering/tokens, player dock/indicators and debug shell/sections. Added JVM tests for setup editing and the save queue.
  - README, SRS, ARCHITECTURE, IMPLEMENTATION, AGENT_PROMPT, implementation notes and traceability refreshed with the current behaviour and evidence.

## Current task
- No active feature task; the app is feature-complete and the local checkpoint is current.
- Requirement evidence is in `docs/TRACEABILITY.md`.

## Next steps
1. Await further product-owner corrections; no code blocker exists.
2. Re-run the documented verification commands after any change.

## Important decisions
- Board: 15×15 cross; play order Red → Blue → Yellow → Green; 52-cell ring in play direction; spawn/start indices 12/25/38/51; Pakki safe stars are eight cells behind at 4/17/30/43; progress 0..50 ring, 51..56 home lane, 57 home.
- Home lane uses the middle row/column inside the arm. It does not share cells with the ring, so a gotti can never be confused between ring and home-lane occupancy.
- Stacks exist only on the ring. A stack moves every member by the full divisible value. Provisional stamp policy captures the whole opposing formation as a unit.
- Opening privilege is three individual rolls, consumed permanently on a six or after three failures.
- Three-sixes rollback preserves the consumed opening privilege but restores pieces, stacks, tokens, extras and queued bonuses from before the first six.
- Home-ee queues one bonus per home event. Cut-tee queues one normally, or two for stacked-vs-stacked capture.
- Killer freeze (when enabled) lasts the rest of the turn and bonus runs.
- Dice weights are provisional: Balanced 100 each; Red Six/One 135 for the favoured face; Hidden 135 advantaged six, 100 neutral, 65 disadvantaged.
- Hidden assignment stays in internal/snapshot state only; UI state nulls it and `GameSummaryFactory` refuses pre-game-over use.
- Preferences use SharedPreferences because the offline cache lacked DataStore.

## Known blockers / limitations
- No critical blocker. Product-owner confirmation is still outstanding for exact bias percentages, stamp semantics, freeze details and some bonus interpretations.
- Audio latency/quality, FPS, memory and full accessibility touch-target sizing were not objectively measured. Dense board tokens can be below 48dp.
- Only one API 36 device was available; API 26–35 and landscape/tablet behaviour are unverified.
- Hidden Advantage disclosure is verified by summary/factory/unit tests rather than a complete manual hidden-profile game.
- Team/cross-board mode is deferred and not implemented.

## Verification
- Commands:
  - `.\gradlew.bat --offline :engine:test :app:testDebugUnitTest :app:assembleDebug :app:assembleDebugAndroidTest`
  - `.\gradlew.bat --offline :app:connectedDebugAndroidTest`
- Results: BUILD SUCCESSFUL; engine 42, app JVM 31, connected UI 8; all passed.
- Device: installed/launched on API 36; seat-oriented dock inspected for Red (left) and Blue (bottom); board-wide shake with floating die; rules dialog; save/resume across force-stop; no fatal/SoundPool errors.
- Privacy: aapt2 shows no network permission.
- State version: 2 (`BIHARI_LUDO_STATE_V2`); V1 snapshots are refused and preserved for diagnosis.
