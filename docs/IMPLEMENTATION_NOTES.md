# Bihari Ludo — Implementation Notes

This file records the concrete interpretations shipped in the Android implementation. The SRS remains authoritative; entries marked provisional follow its open-decision register until a product decision replaces them.

## Code organization

- `GameEngine` is the public rules facade. `MoveRules`, `CaptureResolver`, `TurnManager`, `StackNormalizer`, `GameStateValidator` and `GameEvents` own separate concerns.
- `GameViewModel` coordinates the session. `GameUiProjector` produces the player-safe UI state and legal actions, `GameSaveQueue` serializes disk writes, `DebugGameSession` owns debug-state mutations, `SetupEditor` owns pre-game setup changes and `GameSummaryFactory` owns end-game disclosure.
- Compose files are grouped by feature: setup screen/sections, board renderer/tokens, base dice console/value chips, blocked-path detector and board overlays, and debug menu shell/sections.

## Board convention (A-002, OD-011)

- Board is a 15 × 15 cross-shaped grid.
- Colour positions are **Red (bottom-left), Blue (bottom-right), Yellow (top-right), Green (top-left)**. Turn order is Red → Blue → Yellow → Green, while gottis move **clockwise** around the ring.
- Around a shared phone, seats are mapped **Red left, Blue bottom, Yellow right, Green top**, derived from each colour's arm (`PlayerSide.forArm`). Only the console's glyph content is oriented toward the seat (top 180°, right −90°, left 90°); the layout itself is never rotated, so hit targets stay in real bounds. The console sits in the empty centre of the active player's own base yard.
- The 52-cell ring runs in that play direction.
- Home-spawn indices on the ring are Red 39, Blue 26, Yellow 13, Green 0. Starts are 13 cells apart. Each player's Pakki (safe/rest) star is eight clockwise cells ahead at ring 47, 34, 21 and 8 respectively. Both stars are safe.
- Safe ring cells are every start and the cell eight steps after it (eight safe cells total). Safe cells use a star shape as well as colour.
- A piece walks 51 ring cells (`progress` 0..50), five home-lane cells (51..55), then home (56). Home is the centre marker: no lane box lies inside the triangle, so a gotti three boxes from home needs exactly a 3. Exact value is required to finish; overshooting is illegal.
- Ring direction and home-lane entries are aligned so a piece's 51st ring cell is adjacent to its own home lane.
- The home lane has five cells in the middle row/column just inside the arm tip (51..55), ending at the edge of the centre triangle. It does not overlap the shared ring, so ring and home-lane tokens cannot occupy the same board square by accident.
- Base yards, home lanes and the centre use the same Red/Blue/Yellow/Green positions. Inactive player colours are muted.
- Gotti colours are the exact primaries: Red `#FF0000`, Blue `#0000FF`, Yellow `#FFFF00`, Green `#00FF00` (`ui/theme/Theme.kt`). Dark-theme accents are derived by lightening each base colour.

## Players and visual identity (FR-001, FR-002, FR-014)

- No name entry is shown. Colour is the player identity and the engine display name is derived from the colour.
- Player 1 is always Red. Two players are Red + Yellow; three players are only **RBY**; four players use all colours. There is no colour picker.
- Seating is sorted into Red → Blue → Yellow → Green before a game starts, regardless of the order used while choosing colours.
- Rule options, player-count choices, audio/haptic controls and the start action use custom Compose vector pictograms. Dice profiles use rendered dice faces with the relevant six or one marked in red.
- Home gottis are rendered individually inside the centre home triangles and are locked winners: `MoveRules` never offers them again, and board/persistence guard against progress past home. Player badges show a small kill counter (player-coloured gotti with a slash) and death counter (cracked outline) so eliminations are visible per player. The counters live in `PlayerState.kills/deaths` and are restored by the three-sixes rollback.

## Pieces, stacks and capture (FR-003–FR-005, A-005, OD-001, OD-008)

- Pieces begin in the base. A six is required to enter at progress 0. That six is consumed for entry and does not also move the gotti six places. A rolled 6 may instead move a gotti that is already out; both choices are offered while the turn stays in allocation.
- A same-owner group is a stack of 2–4 only on a non-star ring square, when the single "Allow stacking" setting is on. Stacks never form on star/rest squares (home-spawn or Pakki) and break as soon as they enter the home lane: gottis there are always singles (`StackNormalizer` enforces this after every move).
- A stack moves as one formation by the dice value divided by its rank (double: half, triple: third, quadruple: quarter). The value must still be divisible by the rank. `LegalAction.toProgress` encodes the divided distance and the engine advances pieces by `toProgress - fromProgress`, never by the raw face.
- A higher opposing stack blocks a lower formation or single from passing over it when **Allow lower stacks to pass** is OFF; the attempted move is illegal and the UI draws its path in red with a cross. Equal/higher rank may pass, and same-colour gottis pass over their own stack freely. An exact landing on the stack is allowed (not passing): on a safe cell everything coexists with no capture; off a star it captures/stamps by rank, or — when the lander is lower-ranked — coexists on the square with the defender stack intact. When the defender stack later moves away, blocking resumes behind it. An exact same-colour landing raises the rank (2-stack + 1 = triple).
- Capture eligibility is rank-based: the mover's rank must be at least the defender's rank. A safe cell never captures.
- The provisional stamp policy (isolated behind `StampPolicy`) captures the whole opposing stack as a unit when an eligible landing occurs. This removes all stack movement/blocking state. No residual stack is left.
- Saved is awarded to every owner whose gotti was capturable before the move but not after it (including when another gotti was captured instead). Safe stars are never capturable, so they never earn it.
- A capture queues exactly one Cut-tee bonus run, including when a stacked formation stamp-eliminates another stack (the earlier double run for stack-vs-stack was removed after product review). Every eliminated gotti returns to its own base square (progress −1, its own base slot), and one killer-freeze applies regardless of how many gottis were eliminated.

## Ranking and game end

- Rivalry medals use `GameState.captures`, an append-only record of (killer, victim, victim gotti); it is part of the turn baseline so a void turn restores it.
- Achievement audio: every medal maps to `res/raw/ach_<achievement_lowercase>.wav` (looked up by name), with the shared fanfare/pop/sad-trombone stings as fallback. Replacing a medal's sound means overwriting that file - no code change.
- The summary adds fun superlatives from the final state and roll history: top killer (most eliminations), most eliminated (most deaths), six magnet, void magnet (three-sixes), busiest roller and one magnet. Ties share a line and zero-value categories are omitted.
- A player who brings all four gottis home is added to `GameState.ranking` (first finisher = winner) and their turn ends. The game continues while more than one player is unfinished; `passTurn` skips ranked players and player badges show their place.
- When only one player is left, they are appended last and the game ends: the last person who did not get their gottis in comes last. The summary shows the full standings.

## Turn sequence and dice allocation (FR-008–FR-013)

- Opening rolls: three individual rolls are available only until a gotti first leaves the yard. They are consumed when the gotti actually enters (never by the six itself), and a 6-6-6 void keeps them for the next turn. A non-six rolled after a six chain is kept as a value so the chain can be settled. The opening six is consumed for entry; afterwards the three tries never return, even if every gotti is later eliminated back to base (that case gets one normal roll). Failing all three rolls passes the turn but does not consume the opening phase.
- A roll of 6 opens a chain that must be rolled out: no value may be allocated while the last roll was a 6 (the engine returns no legal actions). Trying anyway (dragging a chip or tapping a gotti) wiggles that gotti with a pulsing roll icon for ~1.6s and shows the roll-again hint. The player keeps rolling until a non-6 ends the chain or the third six voids the turn; then all accumulated values are assignable in any order. Bonus runs start only after pending values are used.
- Every earned value, including 5, is individually assignable and is applied only when the player drags or taps it onto a gotti. A run is automatic only when every legal allocation is identical (same value, kind and destination). Six sequences may be rolled completely first (6, 6, 4) and allocated in any order; bonus runs start only after pending values are used. With the **Use every roll** option ON (default), a value that cannot be used makes the whole turn null and void: the state from before the turn's first roll is restored (moves, captures, home arrivals, kill/death counters, queued bonuses and extra rolls) and the player is skipped. With it OFF, unused values are discarded and extra rolls continue.
- Three consecutive sixes (when enabled) restore the baseline from before the first six, mark those roll records void, cancel queued bonuses, discard the sequence and pass the turn. Opening-privilege consumption is deliberately preserved. With the setting OFF, the sequence continues with extra rolls and no rollback.
- Home-ee queues one bonus run per home arrival. The six-continue roll is settled first, then the queued bonus starts as an extra roll, so both the six's continue and Home-ee are kept. Spending a later value never discards a queued bonus. If earned with a six, the current sequence (remaining values and extra rolls) resolves first.
- With **Freeze the capturing piece** ON, every piece of the capturing formation is frozen for the rest of the turn and any bonus runs. It clears when the turn passes. With it OFF, no freeze is applied.
- The turn ends only when values, extra rolls and queued bonuses are exhausted.

## Dice and gesture pipeline (FR-006, FR-007, OD-003, OD-004, OD-010)

- A roll requires a quick shake/drag **on the active base die square only**. The gesture must meet minimum path, speed and duration-sanity thresholds. A short but quick flick is accepted even below the normal path length. Taps and tiny jitter never roll.
- There is no permanent dice box. The active die sits in the empty centre of that player's base; only that die square accepts the shake/drag, and its pickup area is larger than the visible die so the player does not need to be precise. Once picked up, the die follows the finger anywhere on screen. On release it flies to the screen edge in the flick direction, tumbling with decelerating face changes, settles on the engine result, holds the face briefly and then fades away (sooner when choices are waiting). It is always neutral ivory, never tinted by player colour.
- When the roll sequence ends and legal choices exist, the die fades to near-invisible over ~0.7s (and the flying die fades fully out) so the earned values are the focus.
- The turn die is drawn isometrically and shivers while a roll is possible (`IsometricDie`). The winning gotti's party is drawn on the summary screen (shared `PartyConfetti`) because the game screen leaves the composition in the same frame, and the summary fanfare uses `home_party` through `MediaPlayer`. Value chips wobble when they need a decision. A home arrival shows a 2.8s confetti/ring party in the centre with the home party fanfare; the ViewModel clears it on the next roll, drop or tap, so it never blocks play.
- In the base, the die sits at the top, earned values in the exact centre and status at the bottom, all drawn under the gottis, so gottis are always tappable. While a six chain is open the values are dimmed previews that cannot be tapped or dragged, and the die is drawn above them.
- Earned values appear large (up to three across, underlined numbers only, no pip dots) in the base centre and are spent by dragging the exact value chip onto a gotti, in any order, or by tapping a gotti (tap-to-assign): the first value is selected automatically and advances first-to-last as values are spent, a tap on a gotti assigns exactly the selected value, and tapping another chip selects it. With a single value in hand a tap on any gotti that can use it always moves it (`TapAllocation`). (Pre-selecting the first matching token was the root cause of the reported Yellow 6-6-4 incident; a regression test now spends the 4 first.) Shaking again while a settled face is held starts the next roll instead of being swallowed.
- While values are being assigned, every gotti of the active player is highlighted; those with a legal move are stronger, and dragging a value strengthens exactly the targets of that value. Drop zones are padded beyond the gotti, most generously for home-lane gottis. Home gottis are drawn inside a smaller rectangle at the centre of their triangle rather than on its edge.
- Accepted moves step around the board one square at a time with a ghost gotti before the engine commits the action, with a slight tap sound per square. Non-active colours fade, the active home yard gets a white highlight, and values lost to three-sixes or no legal move appear in red. Ordinary squares carry no chevrons; each colour instead has a diagonal travel arrow at the ring turn beside its base and a curved arrow at its arm tip turning into its home lane, and the first home-lane square is the neutral entry square.
- A value dropped on a gotti it cannot move draws a red line along the attempted path with a red cross on the blocking square and a text reason (`BlockedPathDetector`). Captures and home arrivals trigger a centre-board celebration (knife slash / gold ring and check) plus sound, driven by the engine events appended by that move. Home arrivals play the home chime from the game screen, and the winning gotti's fanfare plays on the summary screen (the game screen is replaced in the same frame, so it would otherwise never sound). Eliminated gottis additionally slide back to their base square over about half a second, and three consecutive sixes show a one-second notice in the player's base square. When a roll ends with nothing to run and the turn passes, a faded die and value chip stay in that player's base for about three seconds as a reminder of the last roll.
- Edge gestures: the board area is passed to `Modifier.systemGestureExclusion()` so edge swipes while dragging gottis are not taken as the system back gesture (subject to Android's per-edge 200dp cap). Back is intercepted: the first press shows a small Toast "Swipe twice for back button", a second press within two seconds opens the leave dialog. The home/recent gesture belongs to the system and cannot be disabled by an app.
- Gesture normalization is pure Kotlin and records path length, displacement, duration, peak/average speed, direction changes and a bounded intensity.
- The outcome provider mixes quantized gesture features into a `SecureRandom` draw using a documented FNV-style mix, then samples weighted faces. It is not a distance-to-face mapping and is not claimed to be physical-dice randomness.
- Same entropy seed + same motion + same profile is deterministic for tests.
- Red Six and Red One bias the die equally for every player; only Hidden Advantage is per player, and only it uses a secret assignment. Each roll is an independent secure draw, so one player's sixes never reduce another's chance (verified by `DiceFairnessTest`). A lopsided short game is variance, not a per-player bias.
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

- Generated short WAVs are preloaded with `SoundPool`: the dice rattle loops only while a gesture is moving and stops on release, cancellation, pause/stop, rules dialog teardown and container disposal. One-shot sounds play through the same controller and respect the sound/volume settings: a step tap per moved square, a knife swoosh for elimination, a home chime, a funny descending slide while an eliminated gotti returns to base, and a distinct fail buzz for three sixes.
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
- Preferences use a private `SharedPreferences` store (the offline toolchain had no cached DataStore artifact). They hold sound, haptics, volume and the chosen background id.
- Table backgrounds are the product owner's six photographs, centre-cropped to 1080 x 2400, EXIF-stripped, JPEG-compressed into `drawable-nodpi` (`bg_*.jpg`) and selected through `GameBackground`. A gear-symbol settings sheet in the game header offers volume, vibration and the background choice; the photo fills the screen behind a 62% black scrim so the board stays readable.
- An in-progress game is saved as a versioned Gson snapshot in app-private files. It is validated by the engine before resume; corrupt content is preserved with a `.corrupt-<timestamp>` name and the UI offers a safe new-game path.
- Android backup is disabled. No credentials, player names beyond optional local display names, or hidden assignments are sent anywhere.
- Hidden assignment is excluded from player-safe UI state, roll records and events. It appears only in the summary after game completion.
