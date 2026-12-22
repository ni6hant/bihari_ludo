# Agent Implementation State

## Project status
- Phase: Milestones 0–20 complete (rules, UI, audio, persistence, device validation, post-review correction rounds); release 1.11.0 packaged for Play Store publishing.
- Overall status: Feature-complete offline local Android Ludo app. No critical blocker.
- Latest build: `.\gradlew.bat --offline :app:assembleRelease :app:bundleRelease` successful.
- Latest signed release: versionCode 15, versionName 1.11.0; AAB and APK produced and signature-verified.
- Latest tests: engine 98/98, app JVM 69/69, connected Android UI 28/28. Total 195 tests, 0 failures.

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
- Milestone 5: generated preloaded rattle WAV, SoundPool controller, base-die shake gesture, die overlay animation, haptics and preferences.
- Milestone 6: setup screen, board renderer, base-console controls, manual dice allocation, rules dialog and turn UI.
- Milestone 7: versioned V8 snapshot repository, validation, corruption preservation, resume/discard and post-game summary with hidden disclosure and final standings.
- Milestone 8: API 36 device validation, save/force-stop/resume, process-death persistence, 4-player order/layout inspection, connected Compose tests.
- Latest refinements:
  - Board colours/turn order Red → Blue → Yellow → Green; seats Red left, Blue bottom, Yellow right, Green top.
  - Active controls live in the empty centre of that player's base yard, oriented to their seat; only that die square accepts shake/drag input.
  - The die is neutral ivory (not tinted by player), tumbles after release and settles on its result. Earned values appear as boxes in the same base square and blink when a choice is required.
  - Home lane sits inside its arm and does not overlap the shared ring.
  - Base entry requires a 6, consumes it, and does not also advance the gotti six places.
  - Every capture earns exactly one Cut-tee bonus run, even when a stacked formation stamp-eliminates another stack.
  - Player badges no longer show a numeric home counter; home gottis render individually inside the centre home triangles so remaining pieces can be counted from the board.
  - Home Spawn and Pakki stars use the checked positions: spawns at ring 39/26/13/0 (Red/Blue/Yellow/Green) and Pakki stars eight cells ahead at 47/34/21/8. Both stars are safe.
  - Ring movement is clockwise. Home lanes are Red bottom, Blue right, Yellow top, Green left, matching each colour's home triangle.
  - Debug-build sandbox added: force/roll dice values, edit any piece, switch turns, add values/extra rolls/bonuses, change all rule settings and profiles mid-game, and declare a winner. Debug sessions are memory-only and never overwrite the saved snapshot; hidden roles are visible only inside the explicit debug menu.
  - Player name entry removed; colours (Red/Blue/Yellow/Green) are the identities. Player 1 is Red; 2 players are Red+Yellow; 3 players are only RBY; 4 players use all colours.
  - Vector pictograms added alongside rule toggles, player-count choices, sound/haptic options and the start action; the rules dialog and summary reuse the same rule icons.
  - Accepted moves now animate one board square at a time with a ghost gotti; non-active colours fade and the active home yard gets a white highlight. Invalid/lost values show in red.
  - Modularization pass: engine collaborators (`MoveRules`, `CaptureResolver`, `TurnManager`, `StackNormalizer`, `GameStateValidator`, `GameEvents`), app services (`GameUiProjector`, `GameSaveQueue`, `DebugGameSession`, `SetupEditor`) and split Compose files for setup, board rendering/tokens, base dice console and debug shell/sections. Added JVM tests for setup editing and the save queue.
  - README, SRS, ARCHITECTURE, IMPLEMENTATION, AGENT_PROMPT, implementation notes and traceability refreshed with the current behaviour and evidence.
  - Release signing configured from local `keystore.properties`; signed APK and AAB generated for versionCode 2 / versionName 1.1.0. Version identity is centralised in `gradle.properties` and documented in README.
  - 2026 Play Store correction round (versionCode 3 / 1.2.0): slight tap sound per gotti step; per-square chevrons removed, four coloured home-entry arrows at the arm tips only; settled die face held ~2s; earned values shown large (up to three across) and spent by dragging the exact chip onto a gotti in any order (select-then-tap removed — its first-matching-token preselection caused the reported Yellow 6-6-4 backward move; regression test spends the 4 first); stacks move face ÷ rank with divisibility preserved, never form on spawn/Pakki stars, break automatically on stars and in the final five coloured home squares (progress 51 may hold a stack, `StackState.cell = -1`); opposing higher stacks block passing with exact-landing coexistence/capture and resuming block after they move, same-colour pass-over and rank-raising merges; a 6 optionally enters base or moves an out gotti (turn never silently leaves allocation — regression tests cover a gotti in the home lane); cut-tee eliminations return to the eliminated gotti's own base square and show a centre slash animation + knife sound, home arrivals a centre ring/check + chime; blocked attempts draw a red path line + cross with the reason (`BlockedPathDetector`).
  - 2026 second correction round (versionCode 4 / 1.3.0): value previews show numbers only (no pips); die pickup area enlarged to 56dp around a 40dp die; assignment highlighting (all active pieces soft, legal pieces strong, dragged value's targets strongest); padded drop zones, largest for home-lane gottis; home gottis cluster inside a smaller rectangle in their triangle; eliminated gottis slide back to base over ~0.5s with a descending slide sound; three-sixes notice for ~1s in the player's square with a fail buzz; opening three-roll tries only until the first gotti ever leaves the yard (never restored after elimination); exact home entry (a 6 cannot overshoot; leftover values stay spendable); Home-ee kept behind the six-continue roll (regression: home with 6 then roll 2 no longer loses the bonus roll); exactly one Cut-tee per capture regardless of stack ranks; flying die clamped inside the screen.
  - 2026 third correction round (versionCode 5 / 1.4.0): value previews render as ivory chips with a dark number (a themed dark background had made them look blank); auto-apply removed and re-rolls refused while an earned value is usable (`GameUiProjector.canRoll` requires `AWAITING_ROLL`); yard gotti slots moved inside each base's inner rounded square and every slot of an in-play colour is always tinted with that colour.
  - 2026 fourth correction round (versionCode 6 / 1.5.0): direction-of-travel arrows mirrored for every colour — a diagonal arrow at the ring's inner-corner turn beside each base and a curved arrow at each arm tip turning into that colour's home lane (replacing the single straight home-entry arrows); `BoardTopology.cornerTurnIndex` derives the nearest diagonal ring turn per base.
  - App identity renamed to `com.ni6hant.bihari_ludo` (namespace, applicationId and Kotlin package; versionCode 7 / 1.6.0) to match the ni6hant.com owner. The engine module keeps its `com.bihariludo.engine` package. Old-id installs on a device are separate apps with separate saved games.
  - Play Store publishing package added under `playstore/`: 512px app icon and 1024x500 feature graphic (generated by `tools/generate-graphics.ps1`), four device screenshots, listing copy with data-safety answers, privacy policy HTML, release notes and a publishing checklist. First store artifacts built at versionCode 8 / versionName 1.7.0 (`playstore/artifacts/`, git-ignored): signed AAB for Play and signed APK for GitHub.
  - 2026 fifth correction round (versionCode 9 / 1.8.0): new **Use every roll** option (ON by default) forfeits the rest of the turn when an earned value has no legal move (earlier moves stand; earned Home-ee/Cut-tee still settle); six sequences roll completely and values are allocated in any order (6, 6, 4); a run auto-applies only when every legal allocation is identical; underlined value numbers; kill/death counters on player badges; home gottis are locked winners; the home lane breaks stacks; fixed a crash when assigning a value to a gotti already home.
  - Home geometry corrected: the home lane is five squares (progress 51..55) and home is progress 56 at the centre marker, so a gotti three boxes from home needs exactly a 3 (previously six lane squares with two boxes drawn inside the triangle, which needed a 4). State version bumped to 4 (`BIHARI_LUDO_STATE_V4`) because progress values changed. Demonstrated on the phone: a Red gotti at home lane 3 went home with a 3 and started its Home-ee run.
  - 2026 sixth round (versionCode 10 / 1.9.0): a rolled 6 locks allocation completely (`legalActions` is empty while `consecutiveSixes > 0`) - the player must keep rolling until a non-6 ends the chain or the third six voids the turn, then assign every accumulated value in any order; the UI shows "Six! Roll again before using any value."
  - Achievements: 33 one-time medals per player awarded in the engine (`PlayerState.achievements`, state V8) with tests. UI shows medal dots in each player's stats square, a non-blocking banner with a per-achievement jingle and TTS line, and a Medals card on the end screen.
  - End-screen fun stats: top killer, most eliminated, six magnet, void magnet, busiest roller and one magnet, computed in `GameSummaryFactory` (ties share a line, empty categories hidden).
  - Winner celebration: a player who brings all four gottis in gets a five-second centre party with a colour-specific winning jingle (four melodies for Red/Green/Yellow/Blue); their player square shows "Winner 1st" (or 2nd/3rd/4th), cancelled by the next action.
  - Fixed: the blocked-path cross for another player's gotti was drawn using the active player's colour mapping, putting it on a random square; it now uses the gotti owner's colour (regression test added).
  - Saved now compares threats before and after the move: a gotti that is no longer capturable earns it even if the player captured a different gotti (corner squares covered by a test).
  - Saved medal points at the gottis it is about: rings around each gotti that could have been cut with arrows from the banner, fading with it (`GameEngine.savablePieceKeys`, `SavedMedalOverlay`).
  - Value chips moved into the free centre band of the active base (die at top, status at bottom) and drawn under the gottis, so every gotti in the yard stays tappable and no chip covers one.
  - Medal banners linger longer (about 4.7s) and fade out slowly; a newly earned medal replaces the previous banner immediately.
  - The value selected for tap-assignment has a bold black ring (was a thin accent border); the debug sandbox now keeps the same selection rule as normal play.
  - Tap-to-assign: the current value is auto-highlighted (first to last), tapping a gotti assigns exactly that value, and the value chips shake instead of fading. Dragging still allows any legal value on any piece.
  - Main menu leads with New Game and Continue (Continue enabled only when a saved game exists, with a Discard action); the resume dialog was replaced by these buttons, and the bottom Start button was removed.
  - Visual cues: isometric shivering turn die, wobbling decision values, and a non-blocking home party (confetti + fanfare, 2.8s, cancelled by the next action); the final winning gotti celebrates on the summary screen with the party fanfare.
  - Uniform seat blueprint: `BoardTopology.seats` derives start index, base corner, home lane and centre marker for every colour from one arm-indexed list (no per-colour branches); UI seat sides and centre triangles also iterate that list. Auto-run now covers every no-choice state (single action included) and never fires while another roll is possible.
  - Saved is rank-aware (a lower formation coexisting with a higher stack is not a threat) and a gotti spared while another was cut earns Thank You instead of Saved.
  - Achievement batch 3 (rivalry): `GameState.captures` records every elimination (rolled back with the turn), powering Badla, Karan Arjun, Jaani Dushman, Garam Masala, Dushman, Phir Hera Pheri and Andaz Apna Apna; each has a placeholder jingle.
  - Achievement batch 2: 13 more medals (Ek Villain, Zero, Khel Khel Mein, Hattrick, Jackpot, Kismat Connection, Swades, Ghar Wapsi, Chak De India, Dhamaal, Singham, Mard Ko Dard Nahi Hota, Welcome) with engine triggers and tests; every achievement now has its own placeholder jingle `ach_<name>.wav` (resolved by name, user-replaceable).
  - Each player now has a name square plus its own coloured stats square (kills, deaths, medal dots and lost values), per the owner's sketch.
  - The board no longer shifts between turns: the header row (56dp) and player badge row (64dp) have fixed heights, so appearing Undo/Debug buttons, medals or counters cannot resize the board area; the title is single-line. Verified on device by measuring a token position before and after a turn (unchanged).
  - Undo is refused when the move earned the missed-opportunity (Saved) medal, with the reason shown in the hint line, so the medal cannot be farmed by undoing a skipped cut.
  - Undo: after a move made from a genuine choice (never a forced/auto move), an Undo button is shown for 5s or until the next roll; it restores the pre-move state (same values, no re-roll) and clears animations. `UndoPolicy` is unit-tested and the header button is covered by a connected test.
  - Saved is never awarded to a gotti that was actually eliminated in that move (only to gottis that escaped).
  - While a six chain is open the value chips are preview-only: dimmed, not clickable and not draggable, and the die is drawn above them so it can always be rolled. The die pickup shrank to 44dp and the chips are smaller so nothing overlaps in the small yard.
  - Opening rolls are lost only when a gotti actually leaves the yard: a 6 (or a 6-6-6 void) no longer consumes them, and a non-six that ends a six chain during opening is kept as a value (previously it was dropped, deadlocking the turn).
  - Single "Allow stacking" setting replaces the separate double/triple/quad switches (state V6).
  - In-game settings gear: a gear-symbol button opens a sheet with volume, vibration and a background picker. Six owner photographs were centre-cropped to 1080x2400, compressed and EXIF-stripped into `drawable-nodpi`, and the originals were deleted. The chosen background is persisted and drawn behind a dark scrim on every screen.
  - Exact gotti palette: Red #FF0000, Blue #0000FF, Yellow #FFFF00, Green #00FF00, with dark-theme accents derived by lightening; launcher icon and store graphics regenerated from the same palette.
  - Small flicks roll: a short but fast flick passes the gesture filter (new `flickMinPathLength`/`flickMinPeakSpeed` in `GestureConfig`) while taps and slow short drags stay rejected; unit-tested.
  - Roll-again reminder (no version change): trying to spend a value while a six chain is open wiggles the targeted gotti with a pulsing roll icon and the hint "Six! Roll again before using any value."; chips stay draggable and the active player's gottis tappable during the chain; connected test `tryingToMoveDuringASixChainShowsTheRollReminder`.
  - Rank system (no version change): play continues after the first winner; finishers are recorded in `GameState.ranking` (winner first), turns skip them, badges show their place, and the last unfinished player is ranked last when only one remains. Summary shows final standings. State version bumped to 5 (`BIHARI_LUDO_STATE_V5`) for the new field.
  - Winning home fanfare (no version change): a gotti reaching home plays the home chime, and the final winning gotti plays it on the summary screen (previously the game screen was replaced in the same frame, so the last gotti was silent). SummaryScreen now takes soundEnabled/volume.
  - Faded last-roll reminder (no version change): when a roll ends with no value to run and the turn passes, the rolled die face and value chip stay faded in the roller's base for ~3s (`FadedLastRoll`); connected test `fadedLastRollShowsInTheRollersBase`.
  - Single-value tap allocation (no version change): with exactly one earned value, tapping any gotti that can use it moves it, even when several identical targets exist (`TapAllocation`, unit-tested).
  - Edge-swipe protection (no version change): board registered with `Modifier.systemGestureExclusion()`; back is always two-press - the first shows a "Swipe twice for back button" toast and the second within 2s opens the exit menu (the header lock toggle was removed). Home/recent gesture is system-owned and cannot be disabled.

## Current task
- No active feature task; the app is feature-complete, v1.11.0 is built, and the Play Store publishing package is ready.
- Requirement evidence is in `docs/TRACEABILITY.md`; store copy and assets are in `playstore/`.

## Next steps
1. Upload `playstore/artifacts/bihari-ludo-1.11.0.aab` to a Play Console internal-testing track and complete the store forms from `playstore/README.md`.
2. Host `playstore/privacy-policy.html` and paste its URL into the listing.
3. Choose a `LICENSE` for the open-source repository and attach `bihari-ludo-1.11.0.apk` to the GitHub release.
4. Bump `versionCode` before every later upload.

## Important decisions
- Board: 15×15 cross; turn order Red → Blue → Yellow → Green; 52-cell ring moves clockwise; spawn/start indices 39/26/13/0; Pakki safe stars are eight cells ahead at 47/34/21/8; progress 0..50 ring, 51..55 home lane, 56 home (centre marker).
- Home lane uses the middle row/column inside the arm. It does not share cells with the ring, so a gotti can never be confused between ring and home-lane occupancy.
- Stacks exist only on non-star ring squares. A stack moves every member by face ÷ rank and needs a divisible value. Stacks never exist on stars or in the home lane. Provisional stamp policy captures the whole opposing formation as a unit when the lander’s rank is at least the defender’s; a lower-ranked exact landing coexists.
- Home is progress 56 (the centre marker) with a five-square home lane (51..55): a gotti three boxes from home needs exactly a 3. Overshooting is illegal, and unspent values remain usable on other gottis. A gotti that reached home is locked and can never move again.
- Use-every-roll (default ON): an unusable earned value makes the whole turn null and void - the pre-turn state is restored and the player is skipped. With it OFF, unused values are discarded and extra rolls continue.
- Six sequences may be rolled completely before allocation; a run auto-applies only when every legal allocation is identical.
- Release builds contain no reachable debug panel: the sandbox entry is gated by `BuildConfig.DEBUG` and was verified absent in the signed release APK.
- Opening tries: three individual rolls only until the first gotti ever leaves the yard; the opening six consumes them permanently. Later elimination of every gotti back to base gives one normal roll. Failing all three passes the turn without consuming the opening phase.
- Three-sixes rollback preserves the consumed opening privilege but restores pieces, stacks, tokens, extras and queued bonuses from before the first six.
- Home-ee queues one bonus per home event and is settled after the six-continue roll, so both rolls are kept. Cut-tee queues exactly one run per capture, including stack-vs-stack stamps.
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
- Results: BUILD SUCCESSFUL; engine 98, app JVM 65, connected UI 26; all passed.
- Full gameplay on device: an automated adb run played a complete 2-player game on the API 36 device - 186 rolls (Red 97 / 12 sixes, Yellow 89 / 16 sixes), 0 voided by three sixes, ending on the summary "Red wins!" with no crash or stuck state. The device USB link dropped once mid-game and the saved in-memory game was resumed after reconnect. Automation script: `tools/playthrough.ps1`.
- Device: installed/launched on API 36; base-console die and value flow inspected; six entry placed the gotti on spawn without advancing six; per-colour direction arrows (no per-square chevrons), held last-roll face and rotated home triangles inspected; rules dialog; save/resume across force-stop; no fatal/SoundPool errors. Connected run required uninstalling a release-signed build left on the device (signature mismatch blocks reinstall of the debug build).
- Release build check: the signed release APK shows no Debug entry on setup or in-game (the debug sandbox is `BuildConfig.DEBUG`-gated only).
- Privacy: aapt2 shows no network permission.
- Release signing: `apksigner verify` reports a valid APK Signature Scheme v2 signature; `jarsigner -verify` reports the AAB jar verified. Keystore material and passwords remain local and git-ignored.
- State version: 8 (`BIHARI_LUDO_STATE_V8`); older snapshots are refused and preserved for diagnosis.
