# Software Requirements Specification (SRS)

## 1. Purpose and conventions
This document specifies the initial Android Bihari Ludo release. The supplied project description is the primary source. Labels:
- **Confirmed**: directly stated in the project description.
- **Assumption**: a practical interpretation needed to make the specification implementable.
- **Recommendation**: quality or safety behaviour proposed for a robust implementation.
- **Open decision**: a point whose exact semantics need confirmation; use the provisional rule below until then.

Requirements use stable IDs. Acceptance criteria are included with each requirement or requirement group.

## 2. Product scope and actors
### 2.1 Actors
- **Player**: participates in a local game and operates the dice container and pieces.
- **Game host/device**: the Android device running a pass-and-play game.
- **Implementation/test agent**: builds and verifies the app; not a runtime actor.

### 2.2 Scope assumptions
- **A-001:** Initial release is offline local pass-and-play on one Android device, supporting 2–4 players.
- **A-002:** Standard Ludo board geometry, safe squares, home lanes, entry rules, and win condition are used unless a Bihari rule below overrides them.
- **A-003:** The game supports individual players in the first release. Cross-board/team mode is not a confirmed feature; the hidden profile can be assigned per player or per team only if team mode is later implemented.
- **A-004:** Game settings are selected before a new game and locked for that game.
- **A-005:** A “stamp” means a game event that breaks a stack. Its precise trigger is not fully defined; provisionally, a stamp occurs when an opposing piece lands on a stacked formation and captures/stamps it according to standard capture eligibility. The agent must isolate this rule behind a named policy and document the provisional interpretation.

## 3. Functional requirements

### FR-001 — New game and player setup
**Priority:** Must. **Source:** Assumption needed for playable Ludo.
The app shall allow the user to start a local game with 2-4 players. (Superseded by the post-review decisions in section 12: no player names are requested and the colour line-ups are fixed - Player 1 is Red, 2 players are Red+Yellow, 3 are RBY, 4 use all colours - so there is no colour picker.)
**Acceptance:** A game can be started with each supported player count; invalid counts are rejected; each player has a distinct colour; a new game receives a fresh game state.

### FR-002 — Pre-game rule configuration
**Priority:** Must. **Source:** Confirmed.
Before each game, the app shall present the configurable Bihari rule options and their defaults:
- Doubling, tripling and quadrupling are covered by a single “Allow stacking” setting (product decision; supersedes the earlier independent toggles).
- Whether lower-ranked stacks may pass a blocking stack: enabled by default only in the sense that the blocking rule is active; default behaviour is **lower ranks cannot pass**, unless they land exactly on the stack. This wording is clarified in the UI as “Allow lower stacks to pass?” default OFF.
- Three consecutive sixes void the turn: ON by default.
- Home-ee bonus: configurable; default ON unless product owner changes it.
- Cut-tee bonus: configurable; default ON unless product owner changes it.
- Freeze the captured/cut piece for the remainder of that bonus run: ON by default.
- Four dice profiles: selectable; exact default profile should be fair/equal profile.
The app shall clearly explain each setting before play.
**Acceptance:** Settings are visible before starting; defaults match this specification; selected settings are immutable during the game; the active settings can be inspected during play.

### FR-003 — Stack creation and movement
**Priority:** Must. **Source:** Confirmed.
When stacking is enabled, two, three, or four pieces of the same colour may occupy one shared track position as a double, triple, or quadruple stack. A stack may only be moved by a dice value divisible by its stack size: double by 2, triple by 3, quadruple by 4.
**Assumption:** A stack moves as one formation and all member pieces advance together by the qualifying dice value. A non-divisible value cannot move that stack.
**Acceptance:** For each enabled stack size, divisible values permit movement and non-divisible values do not; disabled stack sizes cannot be formed; legal movement updates every member piece consistently; invalid movement is rejected without state mutation.

### FR-004 — Stack blocking and passing
**Priority:** Must. **Source:** Confirmed, with wording clarified.
A stacked formation blocks lower-ranked formations and single pieces from passing it when the “Allow lower stacks to pass?” option is OFF. A moving piece/formation may land exactly on the blocking formation's position. A formation of equal or greater rank may pass it. When the option is ON, lower-ranked formations may pass as configured.
**Acceptance:** Tests cover single/double/triple/quadruple rank comparisons, exact landing, crossing, and both option states. A move that crosses a blocking stack is rejected; exact landing is handled according to stacking/capture rules and does not count as passing through.

### FR-005 — Stamp breaks a stack
**Priority:** Must. **Source:** Confirmed, trigger interpretation open.
A stack shall break when a qualifying stamp event occurs. After breaking, the pieces no longer receive the stack's shared movement/blocking properties and must be stacked again through legal play.
**Open decision:** “Stamp” is not defined precisely in the source. Use A-005 provisionally and keep the trigger in a replaceable rule policy.
**Acceptance:** A qualifying stamp removes stack status; each piece's resulting position/state is correct; no stale stack movement/blocking remains; pieces can subsequently be re-stacked.

### FR-006 — Gesture-driven dice container
**Priority:** Must; explicitly identified as very important.
The player shall roll by rapidly moving/shaking an on-screen dice container using touch gestures. A tap-only computer roll shall not be the primary interaction. The user shall be able to make a small or large movement. Gesture magnitude and dynamics (at minimum displacement and velocity; optionally acceleration/direction changes) shall contribute to the dice-roll input.
The container shall animate in response to the gesture and play a satisfying, low-latency dice-rattling sound while moving. Sound shall stop promptly when the gesture ends/roll resolves. Haptic feedback is recommended where supported and user-enabled.
**Recommendation:** Do not map gesture distance directly to a predictable face. Combine normalized motion features with a robust entropy source and the selected profile. Explain that gesture influence is an interaction mechanic, not a guarantee of physical-dice-grade randomness.
**Acceptance:** Small and large gestures are both accepted; a rapid gesture triggers a roll; animation and sound respond during movement; no duplicate roll occurs from one gesture; a too-short/invalid gesture gives clear feedback and no roll; audio is stopped on cancellation, lifecycle pause, and completion; tests validate gesture normalization and roll service inputs.

### FR-007 — Dice profile selection
**Priority:** Must. **Source:** Confirmed.
The pre-game screen shall offer four distinct dice profiles:
1. **Balanced**: equal probability for all faces.
2. **Red Six**: slight bias toward 6; visually distinguish the 6 side in red.
3. **Red One**: slight bias toward 1; visually distinguish the 1 side in red.
4. **Hidden Advantage**: one player/team receives a reduced probability of 6 and another receives an increased probability of 6; the assignment remains undisclosed until the game ends.
The first three profiles' visual identities shall be distinguishable. The hidden assignment and its results shall be disclosed in a post-game summary.
**Open decision:** Bias percentages, whether profile is chosen once for the whole game or separately per player, and the exact assignment model are unspecified. Provisional design: profile is selected for the game; Red Six/Red One apply uniformly to all players; Hidden Advantage secretly assigns advantaged/disadvantaged roles to eligible players, balanced across a game. Bias values must be named configuration constants, documented, and adjustable without rewriting the rules engine. Balanced is the default.
**Acceptance:** Four profiles are selectable and visually distinct; Balanced produces uniform configured weights; biased profiles use documented weights; hidden assignment is not shown during play; post-game summary reveals assignment and recorded outcomes; no hidden profile is silently enabled when Balanced is selected.

### FR-008 — Three consecutive sixes
**Priority:** Must; checked by default.
When the option is enabled, three sixes in a row within the same player's consecutive roll sequence void all three sixes and forfeit that player's turn. Any piece moved using those sixes must be restored to its pre-sequence state, including any piece that was captured or entered home during the sequence. The next player then takes the turn.
**Acceptance:** 6-6-6 causes forfeiture and rollback; no bonus run from those sixes survives; the next player becomes active; a sequence interrupted by a non-six does not trigger this rule; disabled option allows the configured alternative behaviour.

### FR-009 — Chained dice values and manual allocation
**Priority:** Must. **Source:** Confirmed.
When multiple dice values are earned in one turn, the app shall present the values as individually selectable/movable tokens and require the player to assign them to eligible pieces in the chosen order. The app shall not automatically apply the sequence merely because a conventional order exists. A move runs automatically only when every legal allocation is identical (no real choice), for example the only possible move or two identical gottis on one square.
**Open decision:** Source text says “two sixes and another number except 5” but its example is 6-5-6. Provisional interpretation: all values earned in the current sequence, including 5, are separate resources and may be assigned in any legal order; the example 6-5-6 is authoritative over the ambiguous “except 5” phrase. Confirm with product owner.
**Acceptance:** With multiple legal allocations, no value is applied until selected/assigned; player can assign values to different eligible pieces; the example sequence can be manually allocated; even a single legal action waits for the player's drag/tap; no new roll is accepted while an earned value is still usable; illegal or duplicate assignment is prevented.

### FR-010 — Home-ee bonus run
**Priority:** Must when enabled.
When a piece reaches its home destination, the player earns a bonus run. If the home event was achieved with a six, the current roll sequence continues and its remaining values are retained; after the current sequence is resolved, the bonus run begins.
**Acceptance:** Home event grants exactly one configured bonus run; non-six home arrival also grants the configured bonus; six-based home arrival preserves the current sequence; bonus cannot be duplicated by replaying an event.

### FR-011 — Cut-tee bonus run
**Priority:** Must when enabled.
When a player captures/eliminates an opponent piece, the player earns a bonus run. If the capture was achieved with a six, the current sequence continues and remaining values are retained; after that sequence is resolved, the bonus run begins.
The player may not move the piece that performed the capture during the remainder of the current turn/bonus sequence, as stated in the source. If “Freeze cut-tee goti this run” is enabled, the captured piece shall remain unavailable for the bonus run as well; provisional interpretation: the killer piece is frozen for the remainder of the entire turn, including the bonus run.
**Acceptance:** A qualifying capture grants one bonus run; the killer cannot be moved again in the applicable frozen interval; the captured piece returns to its start/base position; freeze option behaviour is tested ON and OFF; chained six values are retained unless the three-sixes rule voids them.

### FR-012 — Three-sixes precedence and rollback
**Priority:** Must.
If a sequence eventually reaches three consecutive sixes, the three-sixes forfeiture rule takes precedence over pending Home-ee/Cut-tee bonuses generated by that sequence. Any home/capture event provisionally generated by the voided sequence is rolled back, and the bonus run is cancelled.
**Acceptance:** A six-based home/capture followed by enough sixes to reach 6-6-6 restores the affected pieces and cancels bonuses; no partial state from the voided sequence remains.

### FR-013 — Opening attempts
**Priority:** Must. **Source:** Confirmed.
At the beginning of a player's game, while none of that player's pieces has entered the track, the player receives up to three opening roll attempts. If the player does not obtain a qualifying six in those attempts, the turn passes. The three-attempt privilege is consumed after that initial opening opportunity and shall not reset when all pieces later return to base. Subsequent turns use one roll attempt, subject to bonus rules.
**Open decision:** The source says “if he doesn't get 6-6-6 which is null and void” in the context of three chances. Provisional interpretation: the three attempts are three individual rolls to seek a six; 6-6-6 means three consecutive sixes and is void under FR-008, but the opening privilege does not renew. Clarify whether the opening attempts are three single rolls or a three-roll sequence; implement a state machine so this can be changed.
**Acceptance:** Initial player with no pieces out receives at most three attempts; after the privilege is consumed it never resets; a later return of all pieces to base does not grant three attempts; three consecutive sixes are handled by FR-008.

### FR-014 — Piece interaction and board feedback
**Priority:** Must.
Players shall be able to select and move eligible pieces using touch interaction. The UI shall visually distinguish legal and illegal moves, selected dice values, stacked formations, blocked paths, safe positions, home, and captured pieces.
**Acceptance:** Legal moves can be completed by touch; illegal moves cannot mutate game state; important statuses are visually distinguishable without relying on colour alone.

### FR-015 — Turn and game state
**Priority:** Must.
The application shall maintain an explicit deterministic game state including active player, piece positions, stack membership, dice sequence, consecutive-six count, opening privilege status, pending bonus runs, frozen pieces, selected profile, hidden profile assignment, and event history.
**Acceptance:** A state snapshot can be serialized and restored; a sequence of accepted game events deterministically produces the same state; invalid events are rejected.

### FR-016 — Game completion and post-game disclosure
**Priority:** Must.
The app shall detect the standard Ludo win condition and display a game summary. If Hidden Advantage was used, disclose the hidden assignments and relevant roll statistics after the game, not during play.
**Acceptance:** Winner is correctly identified; post-game summary shows game settings and hidden assignment; hidden data is not exposed in in-game UI or ordinary logs visible to players.

### FR-017 — Audio, haptics, and accessibility controls
**Priority:** Must for audio; recommendation for haptics.
Provide sound enable/disable and volume control. Haptics shall respect Android system settings and an in-app toggle. The game shall remain playable with sound disabled. Support scalable text and non-colour indicators for dice/profile and piece status.
**Acceptance:** Sound can be disabled without affecting gameplay; no audio leaks after leaving the roll screen; important information is not conveyed only by colour.

### FR-018 — Game settings and recovery
**Priority:** Should.
Persist user preferences. Preserve an in-progress local game across ordinary process interruption where feasible, with a clear resume/discard choice.
**Acceptance:** Preferences survive relaunch; saved game restores a consistent state or offers a safe discard if migration/restore fails.

## 4. Non-functional requirements
- **NFR-001 Performance:** Core rules operations should complete synchronously within a frame budget for ordinary turns; UI interactions should remain responsive, targeting 60 FPS on supported mid-range Android devices.
- **NFR-002 Audio latency:** Dice-rattle playback should begin promptly after gesture movement and stop promptly after release/roll completion; avoid loading audio assets on the gesture hot path.
- **NFR-003 Determinism:** Given the same initial state, rule settings, dice outcomes, and accepted player actions, the rules engine shall produce identical state transitions.
- **NFR-004 Reliability:** Illegal actions must not partially mutate state. Multi-step roll sequences must support transactional rollback for the three-sixes rule.
- **NFR-005 Compatibility:** Support a documented minimum Android API selected after inspecting installed SDK and device; target the current stable target SDK supported by the installed toolchain.
- **NFR-006 Maintainability:** Keep game rules independent from UI and Android framework code; isolate uncertain rules behind policies/configuration.
- **NFR-007 Testability:** Rules engine and dice profile calculations shall be testable without Android UI or physical sensors.
- **NFR-008 Usability:** Every configurable non-standard rule shall have a concise explanation and visible default.
- **NFR-009 Privacy:** No account, network connection, analytics, or external data transmission is required for the initial release. Do not collect personal data beyond optional local player display names.
- **NFR-010 Resource use:** Audio, animation, and sensor/gesture processing must not create persistent background work or prevent normal Android lifecycle handling.
- **NFR-011 Accessibility:** Important state must use text/icon/shape in addition to colour; controls should have accessible labels and adequate touch targets.
- **NFR-012 Reproducibility:** Store enough local event metadata to reproduce and diagnose a game, while not exposing hidden assignments before game end.

## 5. Security and privacy requirements
- **SEC-001:** No network permissions or backend are required for the initial release; add neither without an approved scope change.
- **SEC-002:** Do not store credentials or secrets. Keep local settings and game state within app-private storage.
- **SEC-003:** Hidden Advantage assignment must not be shown in player-facing screens or debug output during play. Debug builds may expose test hooks only behind explicit developer-only controls.
- **SEC-004:** Validate all player actions and persisted state before applying/restoring them.
- **SEC-005:** Do not use destructive file/Git operations without explicit authorisation.

## 6. Inputs and outputs
**Inputs:** player count/names/colours; pre-game options; gesture motion samples; selected dice profile; player piece selections and dice-token assignments; audio/haptics preferences.

**Outputs:** dice faces; animated dice-container movement; dice-rattle audio/haptics; legal-move indicators; board/piece state; turn/bonus notifications; winner and post-game hidden-profile disclosure.

## 7. Business rules and precedence
1. Validate action legality before state mutation.
2. A qualifying stack may move only when the dice value is divisible by its size.
3. Stack blocking is checked along the traversed path; exact landing is not passing.
4. A stamp breaks stack status according to the configured stamp policy.
5. Three consecutive sixes void the complete pending sequence and take precedence over bonus events from that sequence.
6. Home-ee and Cut-tee bonus runs are queued and resolved after the current sequence; do not interrupt allocation of already-earned values.
7. The capture/killer piece restriction applies for the configured freeze interval.
8. Opening attempts are a one-time privilege and never reset after the player's pieces return to base.
9. Hidden Advantage assignment is not disclosed until game completion.
10. Standard Ludo rules apply where not overridden, subject to explicit documentation of any board-specific assumptions.

## 8. Validation and error handling
- Reject invalid player counts, duplicate colours, invalid stack sizes, and moves crossing a blocker.
- Reject a dice-token assignment if the token is already used, the piece is ineligible, or the resulting move violates board/rule constraints.
- If gesture input is too weak/short, show a brief retry cue and do not silently fabricate a roll.
- If audio initialization fails, continue gameplay with sound unavailable and show a non-blocking status; never block a roll on sound.
- If saved state is corrupt or incompatible, preserve the file for diagnosis where safe and offer a new game rather than crashing.
- If a device lacks haptics, omit haptics without affecting gameplay.

## 9. Testing strategy and acceptance
The implementation plan defines test layers. At minimum:
- Unit tests for every FR rule branch and precedence.
- Property/table-driven tests for stack divisibility and rank blocking.
- State-machine tests for six sequences, bonuses, opening attempts, and rollback.
- Dice-profile distribution tests using deterministic seeded inputs and statistical sanity checks; statistical tests must use broad tolerances and must not be flaky.
- Gesture normalization tests independent of hardware.
- Instrumented/UI tests for setup, roll interaction, allocation, lifecycle, and game completion.
- Device verification on the supplied USB-connected Android device when available.

## 10. Open decisions register
| ID | Question / ambiguity | Provisional implementation |
|---|---|---|
| OD-001 | What exactly constitutes a “stamp”? | Use A-005 capture-trigger policy; isolate for replacement. |
| OD-002 | “Two sixes and another number except 5” conflicts with example 6-5-6. | Treat all earned values, including 5, as assignable tokens; example takes precedence. |
| OD-003 | Exact probabilities for Red Six/Red One/Hidden Advantage? | Define documented configurable weights; do not invent a user-confirmed percentage. Use balanced profile as default. |
| OD-004 | Is dice profile selected globally or per player? | Global profile; hidden assignment per player in individual play. |
| OD-005 | What is “cross board” team mode? | Excluded from initial scope; design hidden assignment abstraction to support teams later. |
| OD-006 | Does “three chances” mean three individual opening rolls or a sequence of three rolls? | Three individual opening attempts; implement as replaceable opening policy. |
| OD-007 | Does freeze apply to killer, captured piece, or both? | Killer is unavailable for the remainder of the turn/bonus run; captured piece returns to base. |
| OD-008 | Exact stack/stamp/capture interactions and whether stacks can be captured as a unit? | Apply standard Ludo capture eligibility with isolated Bihari stack policy; document tests. |
| OD-009 | Should Home-ee/Cut-tee defaults be ON? | ON, because the described mechanics are presented as core; make configurable. |
| OD-010 | How does the user physically “move the dice box” on screen? | Drag/shake gesture on a virtual container; gesture dynamics influence outcome. |
| OD-011 | Which Android versions/devices are required? | Choose minimum SDK after inspecting connected device and installed SDK; document decision. |

## 11. Definition of done
The release is done when all Must requirements have implementation evidence, automated tests pass, the app builds and runs on the available device (or limitations are documented), the primary local game workflow is verified, no critical known rule defect remains, and the requirement traceability report is current.

## 12. Post-review product decisions and implementation status

The Android implementation was completed and then refined from product-owner review. These decisions refine the provisional interpretations above; they do not remove the original requirement IDs.

- **Identity and setup:** Player names are not requested. Colour is the player identity (Red, Blue, Yellow, Green), and colour names are used as display names. Player 1 is always Red. Two players are Red and Yellow; three players are only **RBY**; four players use all colours. No colour picker is needed for those fixed line-ups.
- **Board order and seating:** Turn order is **Red → Blue → Yellow → Green**, while gottis move **clockwise** around the ring. Around a shared phone, seats are Red left, Blue bottom, Yellow right, Green top. The active controls are oriented toward the seat.
- **Spawn and Pakki:** Home-spawn ring indices are Red 39, Blue 26, Yellow 13, Green 0. Each player's Pakki (safe/rest) star is eight clockwise cells ahead at ring 47/34/21/8. Both stars are safe. Home lanes sit in the middle row/column inside each arm (Red bottom, Blue right, Yellow top, Green left) and do not overlap the shared ring.
- **Base entry:** Only a 6 brings a gotti out. The 6 is consumed for entry and does not also advance the gotti six places. A later 6 may bring out another gotti instead of moving an existing one.
- **Opening rolls:** Three individual rolls are available only until a gotti first leaves the yard. The opening six is then consumed and the three tries never return, even if every gotti is later eliminated back to base (that case gets the normal single roll).
- **Cut-tee:** A capture earns exactly one Cut-tee bonus run, whether a single gotti or a whole stack is eliminated. Stack-vs-stack stamping does not double it.
- **Ranking:** the game does not end at the first winner. Finishers are ranked in order (first to bring all four gottis in is the winner), turns skip them, and the last player still unfinished is ranked last when the game ends. The post-game summary lists the standings.
- **Home display:** Home gottis are shown individually in the centre home triangles. Player badges do not show a numeric home counter; remaining gottis are counted from the board.
- **Visual language:** Dice faces, gotti tokens, colour markers and rule pictograms accompany text options. The active die sits in the empty centre of that player's base; only that square accepts a shake/drag. The die is neutral-coloured, values appear in the same square, and values blink when a decision is required. The active player stays bright while other colours fade, the active home yard gets a white highlight, accepted moves step gotti-by-gotti around the board, and unusable values are shown in red.
- **Debug sandbox:** Debug builds expose a developer-only menu for forcing dice, editing pieces, changing turns, adding values/bonuses and changing settings mid-game. Debug changes are in-memory only and are never persisted.
- **2026 second correction round (refines the list above):**
  - Dice preview slots show only the number, no pip dots. The die's pickup area is larger than the visible die, so shaking does not require precision.
  - While values are assigned, every piece belonging to the active player is highlighted; legal pieces are stronger, and dragging a value strengthens exactly the targets of that value. Drop zones are padded, and home-lane gottis get the largest zone. Home gottis are drawn inside a smaller rectangle in the middle of their triangle, not on its edge.
  - An eliminated gotti visibly slides back to its own base square with a funny descending sound (about half a second), alongside the centre slash animation and knife sound. A home arrival gets the centre ring/check and chime.
  - Three consecutive sixes show a one-second notice in that player's base square with a distinct fail sound.
  - Home entry needs the exact value: a piece three squares from home needs exactly 3, and a 6 overshoots rather than entering. Remaining values stay usable (for another gotti or base entry), so at the end all values can still be spent.
  - The 6-continue roll and the Home-ee bonus are both kept: bringing a gotti home with a 6 grants the extra roll for the 6 and the queued Home-ee run, and spending a later value never discards the queued bonus.
  - The die's flight always travels to the outer edge of the board in the flick direction and never leaves the view.
  - The 6-6-4-style allocation order stays free: any earned value may be spent on any eligible gotti in any order.
- **2026 third correction round:**
  - Earned values are drawn as ivory chips with a dark number, so they are always readable; the preview box is never blank.
  - A move is applied only when the player drags or taps a value onto a gotti. The sole exception is when every legal allocation is identical (same value, kind and destination, e.g. two same-coloured gottis on one square): that run is automatic because there is no choice.
  - A rolled 6 locks allocation completely: the player keeps rolling until a non-6 ends the chain (values such as 6, 6, 4 accumulate) or the third six voids the turn. Only then may every value be spent, in any order. Bonus runs (Home-ee/Cut-tee) still start only after pending values are used.
  - Yard gottis wait at four slots inside the base's inner rounded square, not on its outer edge, for every colour; every slot of a colour in play shows that colour whether occupied or not.
- **2026 fourth correction round:**
  - **Use every roll** (option, ON by default): if an earned value has no legal move, the whole turn is null and void - the board is restored to the state before the turn's first roll (moves, captures, counters, queued bonuses, extra rolls) and the player is skipped, exactly like three sixes. With it OFF, unused values are discarded and extra rolls continue.
  - Values are shown with an underline so a rotated 6 cannot be mistaken for a 9.
  - Gottis that reached home are locked winners: they are never offered as targets again, and rendering/persistence guard against progress beyond home.
  - Stacks break automatically anywhere in the home lane (51-55); gottis there are always singles.
  - Player badges show small kill/death counters (gottis eliminated / times eliminated).
  - Fixed: assigning a value to a gotti already home crashed the app; it now explains that the gotti has finished.
  - Edge-swipe protection: the board is registered as a system-gesture exclusion area (Android's per-edge limit permitting), and back is always a two-press action - the first press shows a small "Swipe twice for back button" toast, a second within two seconds opens the exit menu. The home/recent gesture is owned by the system and cannot be disabled by an app.
  - Ordinary ring squares carry no direction chevrons. Each colour gets two mirrorable direction-of-travel arrows: a diagonal arrow at the ring's inner-corner turn beside its base, and a curved arrow at its arm tip turning from the ring into its home lane.
  - A stack moves by the dice value divided by its rank (double: half, triple: third, quadruple: quarter) and still requires a divisible value. Doubling/tripling/quadrupling never forms on star/rest squares (home-spawn or Pakki); a formation entering such a square or the home lane (progress 51–55) breaks into singles. Home is progress 56 at the centre marker, so the five lane boxes are the only boxes before it.
  - An opposing higher stack blocks passing over it. Landing exactly on it is allowed: it captures/stamps by rank, or coexists with the defender stack intact; when that stack later moves, blocking resumes behind it. Same-colour gottis pass over their own stack freely, and an exact landing raises the stack rank (2 + 1 = triple).
  - A rolled 6 is optional in use: it may bring a gotti out of base (consumed for entry only) or move a gotti that is already out. Cut-tee returns every eliminated gotti to its own base square.
  - Earned values are shown large (up to three across) in the active base and are spent by dragging the exact value onto a gotti, in any order - a later value may be used before a 6. Tap-to-assign is also available: the first value is selected automatically (advancing first-to-last as values are spent), tapping a gotti assigns exactly that selected value, and tapping another chip selects it. The UI never guesses a different token than the selected one for a tapped gotti (the root cause of the reported Yellow 6-6-4 mistake, now covered by a regression test). With a single value in hand, a tap always applies it.
  - The settled die face is held briefly and then fades, so the last rolled value stays readable without hiding the earned values.
  - A slight tap sound plays per square while a gotti steps around the board. An elimination shows a centre-board slash animation with a knife sound; a home arrival shows a centre-board ring/check animation with a chime. A move that cannot be taken draws a red line along the attempted path with a red cross on the blocking square and states the reason.

- **Release 1.11.0** consolidates everything above: rank system and final standings, achievements with medals/voice, five-second winner party with per-colour jingles, fun end-screen stats, in-game settings with photographic table backgrounds, New Game/Continue at the top of the menu, isometric shivering die, tap-to-assign values, small-flick rolls, free die dragging, larger gottis, pale home pads, two-press back, and the five-square home lane with home at the centre marker.

Implementation status: the local Android application, pure-Kotlin rules engine, persistence, audio/haptics, Compose UI and automated test suites are present. Verification evidence and known limitations are maintained in `docs/TRACEABILITY.md` and `.agent/STATE.md`. Latest recorded verification is 175 tests with 0 failures (84 engine, 65 app JVM, 27 connected UI) on the available API 36 device.
