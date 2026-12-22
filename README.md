# Bihari Ludo

Native Android implementation of Ludo with configurable Bihari-style rules, local pass-and-play for 2–4 players, and gesture-driven dice that roll across the board.

Bihari Ludo is **open source**. The source code is available at [github.com/ni6hant/bihari_ludo](https://github.com/ni6hant/bihari_ludo).

The project started from the specification package in this repository. The Android application is now implemented alongside it; `SRS.md` remains the authoritative requirements document.

## Status

- Offline local play, no accounts, ads, purchases, analytics or network access.
- Pure-Kotlin rules engine with deterministic state transitions and unit tests.
- Jetpack Compose UI for setup, the 15×15 board, manual dice allocation, rules/settings and the post-game summary.
- Four dice profiles, including a Hidden Advantage assignment that is disclosed only after the game.
- Versioned local game persistence with engine validation and corrupt-snapshot preservation.
- Verified on the connected Xiaomi M2101K6P (Android API 36) during development.
- Latest verification: **85 engine tests, 69 app JVM tests, 28 connected UI tests - 182 tests, 0 failures**. See `.agent/STATE.md` for the current checkpoint.

## Features

- 2-4 local players with distinct board colours; colour names are the player identities. Player 1 is Red, 2 players are Red+Yellow, 3 players are RBY only, and 4 players use all colours.
- Fixed board turn order: **Red → Blue → Yellow → Green**.
- Double/triple/quadruple stacks that move by face ÷ rank (a double showing 4 moves 2 squares) and still require a divisible value. Stacks never form on star/rest squares and break anywhere in the home lane, and an opposing higher stack blocks passing (exact landing is allowed and coexists or captures by rank).
- Direction-of-travel arrows for every colour: a diagonal arrow at the ring's inner-corner turn beside each base, and a curved arrow at each arm tip turning from the ring into that colour's home lane. No per-square direction chevrons.
- Three consecutive sixes with transactional rollback of moves, captures, home arrivals and queued bonuses.
- Chained dice values accumulate before allocation: a rolled 6 cannot be used at all until the chain ends with a non-6 (roll 6, roll 6, roll 4, then spend them in any order). Values are shown large in the active base and spent by dragging the exact value onto a gotti. The first value is highlighted automatically (moving first to last as values are spent); tapping a gotti assigns exactly the highlighted value, or drag any value for free choice. Runs auto-apply only when there is no real choice (a single distinct outcome); taps never guess between tokens.
- **Use every roll** option (ON by default): an earned value that cannot be used makes the whole turn null and void - the board rolls back to before the turn and the player is skipped, exactly like three sixes.
- Home-ee and Cut-tee bonus queues, retaining sequence values when earned with a six. Every capture earns exactly one Cut-tee run, including stack-vs-stack stamps.
- Optional killer freeze for the remainder of the turn and bonus runs.
- Three opening rolls only until the first gotti ever leaves the yard; they are consumed by the gotti leaving, never by rolling a six - so a 6-6-6 void keeps them.
- Hard base-entry rule: only a 6 brings a gotti out; that 6 is consumed and does not also move the piece six.
- Four dice profiles: Balanced (default), Red Six, Red One and Hidden Advantage.
- Shake/drag only from the active player's base die square; the released die tumbles out over the board and settles, with motion-linked rattle audio and optional haptics.
- Turn controls sit in the active player's base yard, oriented toward their seat, with earned values in the same square. The turn die is an isometric cube that shivers while it is that player's turn, value chips shake when a decision is needed, the settled die face is held briefly and then fades, and the flying die travels to the screen edge in the flick direction.
- Home arrivals throw a short centre-square party (rings and confetti) with a fanfare; it never blocks play and any next action cancels it immediately. The final winning gotti celebrates on the summary screen, where it would otherwise be replaced before it could animate.
- A winning home fanfare plays whenever a gotti reaches home, including the final gotti on the summary screen.
- When a roll has nothing to run, the last die face and value stay faded in that player's base for a few seconds as a reminder. Once a roll has ended and the player has choices to allocate, the die fades away slowly so the earned values are the focus.
- Value previews show only the underlined number; the die pickup area is larger than the visible die; while assigning, every active-player piece is highlighted, and dragging a value strengthens exactly its legal targets. Drop zones are padded, largest for home-lane gottis, and home gottis cluster inside a smaller rectangle in their centre triangle.
- The board is excluded from the system back gesture where Android allows it, and the first back press shows a small "Swipe twice for back button" toast; a second back within two seconds opens the exit menu. The home/recent gesture is system-owned and cannot be disabled by an app.
- Accepted moves step gotti-by-gotti around the board with a slight tap sound per square; non-active colours fade, the active home yard gets a white highlight, and unusable values are shown in red.
- A blocked attempt draws a red line and cross on the blocking square with the reason; eliminations slide the gotti back to its base with a funny descending sound plus a centre slash animation and knife swoosh; home arrivals play a centre ring/check with a chime. Three sixes show a loud notice in the player's square with a distinct fail sound. Eliminated gottis return to their own base square.
- Opening three-roll tries occur only until the first gotti ever leaves the yard; a player later eliminated back to base gets a single roll. Home-ee earned with a 6 is kept behind the six-continue roll and is never lost. A capture always earns exactly one Cut-tee bonus run.
- Undo: after a move made from a real choice, an Undo button is offered for five seconds (or until the next roll). It restores the board and your unchanged values without allowing a re-roll; it never appears when the move was forced.
- Rank system: the game continues after the first player brings all four gottis in, with a five-second party and a colour-specific winning jingle for each finisher; their square shows "Winner 1st" or 2nd/3rd/4th.
- Achievements: twelve one-time medals per player, with the Saved medal outlining and pointing at the gottis that could have been cut (Shri Ganeshaya Namah|Kaun saala home kiya itna jaldi?|Ye hain is desh ka bhavishwya|Kripa bani hui hain.|Kripa ruki hui hain kahi|Saala Kismat hi kharab hain|Hum chale pardesh!|Churi mein bahut dhaar hain re!|Mere Karan Arjun Aayenge|Six addict|Kanthi|Chota Don) shown under each player's box, announced with a medal banner, a funny sting and an optional spoken line, and listed on the end screen.
- End-screen fun stats: top killer, most eliminated, six magnet, void magnet, busiest roller and one magnet (ties share a line, empty categories are hidden).
- Home gottis are locked winners and can never be moved or targeted again; player badges show kill/death counters and the finishing place.
- Six selectable table backgrounds from the owner's own photographs (mat, blanket, kota stone, gadda, chauki, painted bench) plus the plain default, shown dimmed behind the UI. Vector pictograms accompany rule toggles, player-count choices, sound/haptics options and the start action.
- Sound/haptics toggles and volume, respecting device capabilities, in a gear-symbol settings sheet in game (volume, vibration and table background).
- Resume/discard flow for an in-progress game; post-game hidden-assignment disclosure.
- Debug-build sandbox: force dice values, move any gotti, switch turns, add values/bonuses, and change rule settings mid-game. Debug changes are in-memory only and never overwrite the saved game.

## Versioning and Play Store builds

The build identity is stored in `gradle.properties`:

```properties
bihari.versionCode=15
bihari.versionName=1.11.0
```

| Build | versionCode | versionName | Notes |
|---|---:|---|---|
| Local development | 1 | 1.0 | Pre-release debug builds |
| Signed release | 2 | 1.1.0 | Signed APK + AAB for Play Store |
| Signed release | 3 | 1.2.0 | Stack/drag/blocked-path correction round |
| Signed release | 4 | 1.3.0 | Home/dice/opening/bonus corrections and animations |
| Signed release | 5 | 1.4.0 | Value-chip contrast, manual-only allocation, yard slots inside base |
| Signed release | 6 | 1.5.0 | Direction-of-travel arrows for every colour |
| Signed release | 7 | 1.6.0 | App id renamed to `com.ni6hant.bihari_ludo` |
| Signed release | 8 | 1.7.0 | First Play Store release package |
| Signed release | 9 | 1.8.0 | Use-every-roll option, roll-then-allocate, kill/death counters, home-lane and home-gotti fixes |
| Signed release | 10 | 1.9.0 | Sixes must be rolled out before any value is assigned; five-box home lane |
| Signed release | 11 | 1.9.1 | Closed testing build |
| Signed release | 12 | 1.9.2 | Open testing build |
| Signed release | 13 | 1.9.3 | Production release |
| Signed release | 14 | 1.10.0 | Never published; superseded by 1.11.0 |
| Current signed release | 15 | 1.11.0 | Achievements with medals/voice, fun stats, backgrounds and settings, New Game/Continue |

The application id is **`com.ni6hant.bihari_ludo`** (namespace and Kotlin package match). Changing an application id creates a new app identity: it installs alongside, and does not share data with, any build made under the old id.

**Every Play Store upload must increase `versionCode`.** Update `bihari.versionCode` and `bihari.versionName` in `gradle.properties`, add the new row to this table, then rebuild. Play rejects a bundle whose `versionCode` is not higher than every previously uploaded build.

Release signing uses `keystore.properties` (kept outside the project by default). The keystore, `keystore.properties` and signing passwords are local-only and git-ignored; never commit them.

Quick way to build both signed artifacts (outputs land in `dist\`):

```powershell
.\built_version.bat
```

`built_version.bat` + `signing.init.gradle` are a reusable pair: copy both into any Android project (even a brand-new one) and run the batch file - no project files need editing. The init script signs the release build, and the batch builds `assembleRelease` + `bundleRelease` and copies `dist\<project>-<version>.apk` / `.aab`.

Signing material is read from `D:\@Projects\@AndroidApps\@KeyStore\for_making_apps\keystore.properties` by default (one properties file per app; pass a folder or file to override). If it lives elsewhere:

```powershell
.\built_version.bat "D:\secure\bihari\keystore.properties"
```

or set `BIHARI_KEYSTORE_PROPERTIES`. `storeFile` inside the properties file may be absolute or relative to it.

Build the signed artifacts by hand:

```powershell
.\gradlew.bat --offline :app:assembleRelease :app:bundleRelease
```

Outputs:

- Signed APK: `app/build/outputs/apk/release/app-release.apk`
- Play Store AAB: `app/build/outputs/bundle/release/app-release.aab`

The APK is verified with APK Signature Scheme v2. Upload the AAB to Play Store; use the APK for direct device installation/testing. Versioned copies of the current artifacts are kept in `playstore/artifacts/` (git-ignored) alongside the rest of the publishing package in `playstore/`.

## Technology

- Kotlin 2.0.21, Jetpack Compose, Material 3
- Android Gradle Plugin 8.10.1, Gradle 8.11.1
- `minSdk` 26, `compileSdk`/`targetSdk` 36
- Gson for the versioned local snapshot envelope (validated by the engine on load)
- JUnit 4 for JVM tests, Compose UI testing + AndroidX Test for instrumentation tests
- Pure-Kotlin `:engine` module with no Android dependencies

## Build and test

Use the Gradle wrapper from the repository root (Windows PowerShell shown):

```powershell
.\gradlew.bat --offline :app:assembleDebug
.\gradlew.bat --offline :engine:test :app:testDebugUnitTest
.\gradlew.bat --offline :app:connectedDebugAndroidTest
```

`--offline` is used in this environment because the dependency cache is already populated. Remove it if your machine has network access and needs to resolve dependencies.

Install and launch the debug build:

```powershell
adb install -r app\build\outputs\apk\debug\app-debug.apk
adb shell am start -n com.ni6hant.bihari_ludo/.MainActivity
```

The debug APK is produced at `app/build/outputs/apk/debug/app-debug.apk`.

## Project layout

```text
app/                    Android app, Compose UI, dice/gesture pipeline, persistence
  src/main/java/...     UI, ViewModel, audio, data, dice
  src/test/...          JVM tests for dice, gesture and snapshot behaviour
  src/androidTest/...   Compose UI instrumentation tests
engine/                 Pure-Kotlin board topology, rules engine and unit tests
playstore/              Listing copy, privacy policy, graphics, screenshots, publishing checklist
tools/                  Developer scripts (device playthrough automation)
docs/                   Implementation conventions and rule interpretations
gradle/                 Wrapper and version configuration
.agent/STATE.md         Persistent implementation checkpoint
```

## Internal organization

- `:engine` exposes a small `GameEngine` facade backed by focused collaborators: `MoveRules`, `CaptureResolver`, `TurnManager`, `StackNormalizer`, `GameStateValidator` and `GameEvents`.
- `:app` keeps Android concerns in the ViewModel and Compose layer. `GameUiProjector` owns the player-safe UI projection, `GameSaveQueue` serializes persistence off the main thread, `DebugGameSession` owns debug mutations, `SetupEditor` owns setup state changes and `GameSummaryFactory` owns post-game disclosure.
- Compose screens are split by responsibility (setup sections, board rendering/tokens, base dice console, blocked-path/celebration overlays, debug shell/sections) rather than one monolithic file.

## Documentation

| File | Purpose |
|---|---|
| [SRS.md](SRS.md) | Authoritative functional, non-functional and security requirements |
| [ARCHITECTURE.md](ARCHITECTURE.md) | Component boundaries and architectural decisions |
| [IMPLEMENTATION.md](IMPLEMENTATION.md) | Dependency-ordered milestones and verification plan |
| [docs/IMPLEMENTATION_NOTES.md](docs/IMPLEMENTATION_NOTES.md) | Shipped rule, board, dice, audio and persistence interpretations |
| [docs/TRACEABILITY.md](docs/TRACEABILITY.md) | FR/NFR/SEC implementation evidence and known limitations |
| [AGENT_PROMPT.md](AGENT_PROMPT.md) | Operational instructions used to build the project |
| [playstore/README.md](playstore/README.md) | Play Store publishing package and checklist |
| [.agent/STATE.md](.agent/STATE.md) | Latest implementation checkpoint and verification evidence |

## Rules and open decisions

The SRS open-decision register (OD-001–OD-011) is followed with documented provisional interpretations. In particular:

- Stamp is isolated behind a policy and provisionally captures the whole opposing stack.
- Dice bias weights are named, modest constants; they are **not** user-approved final percentages.
- Hidden Advantage assigns one advantaged and one disadvantaged player, with disclosure only at game end.
- Lower-rank passing is OFF by default; Home-ee, Cut-tee, killer freeze and three-sixes forfeiture are ON by default.
- The first release is individual local play; hidden-role data is modelled so a team mode could be added later without being implemented now.

See `docs/IMPLEMENTATION_NOTES.md` for the exact conventions used by the code.

## Privacy

The app declares no Android permissions, has no network or telemetry code, stores only local preferences and an app-private game snapshot, and disables Android backup. Hidden dice assignments are excluded from player-facing UI state and ordinary roll records until the post-game summary.
