# Bihari Ludo — Implementation Notes

This file records the concrete interpretations shipped in the Android implementation. The SRS remains authoritative; entries marked provisional follow its open-decision register until a product decision replaces them.

## Code organization

- `GameEngine` is the public rules facade. `MoveRules`, `CaptureResolver`, `TurnManager`, `StackNormalizer`, `GameStateValidator` and `GameEvents` own separate concerns.
- `GameViewModel` coordinates the session. `GameUiProjector` produces the player-safe UI state and legal actions, `GameSaveQueue` serializes disk writes, `DebugGameSession` owns debug-state mutations, `SetupEditor` owns pre-game setup changes and `GameSummaryFactory` owns end-game disclosure.
- Compose files are grouped by feature: setup screen/sections, board renderer/tokens, player dock/indicators and debug menu shell/sections.

## Board convention (A-002, OD-011)

- Board is a 15 × 15 cross-shaped grid.
- Colour positions are **Red (bottom-left), Blue (bottom-right), Yellow (top-right), Green (top-left)**. Turn order is Red → Blue → Yellow → Green, while gottis move **clockwise** around the ring.
- Around a shared phone, seats are mapped **Red left, Blue bottom, Yellow right, Green top**, matching each colour's corner. The active-player control dock is placed on that side and oriented toward the seat (top 180°, right −90°, left 90°). Left/right use a vertical dock so interactive dice and value targets stay inside real layout bounds. Dock placement uses a pinwheel offset so it does not cover the active player's own base pieces.
- The 52-cell ring runs in that play direction.
- Home-spawn indices on the ring are Red 39, Blue 26, Yellow 13, Green 0. Starts are 13 cells apart. Each player's Pakki (safe/rest) star is eight clockwise cells ahead at ring 47, 34, 21 and 8 respectively. Both stars are safe.
- Safe ring cells are every start and the cell eight steps after it (eight safe cells total). Safe cells use a star shape as well as colour.
- A piece walks 51 ring cells (`progress` 0..50), six home-lane cells (51..56), then home (57). Exact value is required to finish; overshooting is illegal.
- Ring direction and home-lane entries are aligned so a piece's 51st ring cell is adjacent to its own home lane.
- The home lane has six cells in the middle row/column just inside the arm tip. It does not overlap the shared ring, so ring and home-lane tokens cannot occupy the same board square by accident.
- Base yards, home lanes and the centre use the same Red/Blue/Yellow/Green positions. Inactive player colours are muted.

## Players and visual identity (FR-001, FR-002, FR-014)

- No name entry is shown. Colour is the player identity and the engine display name is derived from the colour.
- Two players default to Red + Yellow; three players can choose **RBY**, **RBG** or **RYG**; four players use all colours.
- Seating is sorted into Red → Blue → Yellow → Green before a game starts, regardless of the order used while choosing colours.
- Rule options, player-count choices, audio/haptic controls and the start action use custom Compose vector pictograms. Dice profiles use rendered dice faces with the relevant six or one marked in red.
- Home gottis are rendered individually inside the centre home triangles. Player badges intentionally omit a numeric home counter, so the remaining gottis are counted from the board.

## Pieces, stacks and capture (FR-003–FR-005, A-005, OD-001, OD-008)

- Pieces begin in the base. A six is required to enter at progress 0. That six is consumed for entry and does not also move the gotti six places.
- Stacks exist only on the ring. A same-owner group on one ring cell is a stack of 2–4, subject to the independently enabled stack-size settings.
- A stack moves as one formation and advances every member by the full dice value. The value must be divisible by the stack rank. A stack may not move into the home lane.
- A higher opposing stack blocks a lower formation or single when **Allow lower stacks to pass** is OFF. Equal/higher rank may pass. Exact landing is checked separately and is not “passing”.
- Landing exactly is legal on a safe cell even against a higher stack (both coexist, no capture). On a non-safe cell a formation cannot land on a higher opposing formation.
- Capture eligibility is rank-based: the mover's rank must be at least the defender's rank. A safe cell never captures.
- The provisional stamp policy (isolated behind `StampPolicy`) captures the whole opposing stack as a unit when an eligible landing occurs. This removes all stack movement/blocking state. No residual stack is left.
- A capture queues Cut-tee bonus runs. A normal capture earns one. A stacked formation that cuts an opposing stack earns **two** runs (the requested 2-stack-vs-2-stack double); the exact bias is provisional and isolated in the bonus queueing code. Captured pieces return to base, and one killer-freeze applies regardless of run count.

## Turn sequence and dice allocation (FR-008–FR-013)

- Opening rolls: while every gotti is in the yard, the player gets three individual rolls each turn. A six brings a gotti out; failing all three passes the turn. The same three rolls are available again on a later turn if every gotti is back in the yard.
- Sixes grant an extra roll. Values remain as individual tokens and the player may roll again while an extra roll is available, producing chained values such as 6, 6 or 6, 5.
- Every earned value, including 5, is individually assignable. A value is applied only when the player assigns it, except that the ViewModel auto-applies when exactly one legal action exists.
- Three consecutive sixes (when enabled) restore the baseline from before the first six, mark those roll records void, cancel queued bonuses, discard the sequence and pass the turn. Opening-privilege consumption is deliberately preserved. With the setting OFF, the sequence continues with extra rolls and no rollback.
- Home-ee queues one bonus run. Cut-tee queues one, or two when a stacked formation cuts an opposing stack. If earned with a six, the current sequence (remaining values and extra rolls) resolves first. Each bonus run is then started as an extra roll.
- With **Freeze the capturing piece** ON, every piece of the capturing formation is frozen for the rest of the turn and any bonus runs. It clears when the turn passes. With it OFF, no freeze is applied.
- The turn ends only when values, extra rolls and queued bonuses are exhausted.

## Dice and gesture pipeline (FR-006, FR-007, OD-003, OD-004, OD-010)

- A roll requires a quick shake/drag **anywhere over the board**. The gesture must meet minimum path, speed and duration-sanity thresholds. Taps and tiny jitter never roll.
- There is no permanent dice box. The active die sits in the empty centre of that player's base; only that die square accepts the shake/drag. On release the die is taken out over the board, tumbles with decelerating face changes and settles on the engine result. It is always neutral ivory, never tinted by player colour.
- Earned values appear as boxes in the same base square. They blink when more than one legal decision exists, are selected manually and assigned to highlighted pieces; the game auto-applies only when exactly one legal action exists.
- Accepted moves step around the board one square at a time with a ghost gotti before the engine commits the action. Non-active colours fade, the active home yard gets a white highlight, and values lost to three-sixes or no legal move appear in red.
- Gesture normalization is pure Kotlin and records path length, displacement, duration, peak/average speed, direction changes and a bounded intensity.
- The outcome provider mixes quantized gesture features into a `SecureRandom` draw using a documented FNV-style mix, then samples weighted faces. It is not a distance-to-face mapping and is not claimed to be physical-dice randomness.
- Same entropy seed + same motion + same profile is deterministic for tests.
- Four profiles are available; Balanced is the default. Bias weights are named constants in `DiceWeights` and are **provisional**:

| Profile | Weight rule |
|---|---|
| Balanced | 100 for every face |
| Red Six | 6 = 135, others 100 |
| Red One | 1 = 135, others 100 |
| Hidden Advantage | 6 = 135 advantaged, 100 neutral, 65 disadvantaged |

- Hidden Advantage assigns exactly one advantaged and one disadvantaged player (others neutral) from the entropy boundary. The assignment is stored only in the internal game state and app-private snapshot; the UI receives `hiddenAssignment = null` during play. It is disclosed on the post-game summary.
- The board, player badge, white home-box highlight and die location identify the active player; colour is never the only indicator.

## Audio, haptics and lifecycle (FR-017, NFR-002, NFR-010)

- A generated short WAV rattle is preloaded with `SoundPool`; it loops only while a gesture is moving and stops on release, cancellation, pause/stop, rules dialog teardown and container disposal.
- Audio focus is transient/ducking and abandoned when playback stops. Failure to load audio is non-fatal.
- Haptics use the Compose platform feedback API, respect the in-app toggle and the system's own haptic settings. No `VIBRATE` permission is needed for view haptic feedback.
- Sound and haptics never gate gameplay.

## Debug sandbox (developer-only, SEC-003)

- Debug builds expose a **Debug** action in the game header (`BuildConfig.DEBUG` guard). Release builds do not show the entry.
- The sandbox can force the next dice value or roll it immediately, switch the active player, add/clear dice values, grant extra rolls, queue Home-ee/Cut-tee bonuses, clear frozen pieces, reset the turn phase, change opening attempts, set any gotti's progress from base through home, change every rule/profile setting mid-game, and declare a winner for summary testing.
- It is intentionally unrestricted: invalid combinations are allowed and shown as validation warnings. Stack membership is rebuilt from piece positions after edits.
- Once a debug change is made, snapshots are no longer written for that session. Leaving the game discards the debug state and preserves the last pre-debug saved snapshot. Debug changes never survive process death.
- Hidden Advantage roles may be displayed inside the explicit debug menu only, as permitted for debug builds by SEC-003.

## Persistence and privacy (FR-018, SEC-001–SEC-005, NFR-009)

- The initial release declares **no permissions** and contains no network or analytics code.
- Preferences use a private `SharedPreferences` store (the offline toolchain had no cached DataStore artifact).
- An in-progress game is saved as a versioned Gson snapshot in app-private files. It is validated by the engine before resume; corrupt content is preserved with a `.corrupt-<timestamp>` name and the UI offers a safe new-game path.
- Android backup is disabled. No credentials, player names beyond optional local display names, or hidden assignments are sent anywhere.
- Hidden assignment is excluded from player-safe UI state, roll records and events. It appears only in the summary after game completion.
