# Bihari Ludo — Project Specification Package

## Overview
Bihari Ludo is an Android implementation of Ludo with configurable regional rules and a distinctive gesture-driven dice experience. At the beginning of each game, players configure stacking, six-handling, bonus-turn, opening-turn, and dice-profile rules. Dice outcomes are influenced by the player's physical interaction with an on-screen dice container rather than being presented as an ordinary tap-to-roll random animation.

This package specifies the application for an implementation agent. It does **not** contain application source code.

## Problem and objectives
The project aims to preserve familiar Ludo play while supporting the supplied Bihari-style mechanics: divisible-value movement for stacks, stack blocking and stamp breakage, three consecutive sixes forfeiture, manual allocation of chained dice values, home/cut bonus runs, opening attempts, and selectable dice profiles.

Primary objectives:
- Implement rule behaviour deterministically and make it testable.
- Make dice interaction tactile, responsive, audible, and visibly connected to the roll.
- Expose game variants before play, with documented defaults.
- Keep hidden dice-profile assignments hidden during play and disclose them at game end.
- Provide an Android application that can be built and tested on a connected device.

## Target users
People familiar with Ludo, especially players who want the supplied Bihari-style variants. The initial product assumption is local, pass-and-play play on one Android device.

## Scope
**Initial release:** Android phone/tablet, local pass-and-play, 2–4 players, one board, configurable game rules, gesture-driven dice, sound/haptics, game state persistence sufficient to survive ordinary app interruption, and automated tests.

**Not assumed for the initial release:** online matchmaking, accounts, cloud sync, advertisements, purchases, chat, or server-authoritative play. These are future options only.

## Key features
- Pre-game rule configuration with defaults defined in [SRS.md](SRS.md).
- Stacking modes: doubling, tripling, quadrupling; divisibility movement; pass/block rules; stamp breaks stacks.
- Manual allocation of chained dice values, with automatic animated allocation only when there is exactly one legal move.
- Three consecutive sixes void the complete sequence and forfeit the turn.
- Home-ee and Cut-tee bonus runs, with optional freeze of the cut piece for the bonus run.
- Three opening attempts only while the player has no piece on the track and has not yet used the opening privilege.
- Four selectable dice profiles, including two visibly marked biased profiles and a hidden asymmetric profile.
- On-screen dice-container movement with motion-linked sound and optional haptic feedback.

## High-level architecture
A native Android application separates the deterministic game/rules engine from UI, gesture sensing, audio/haptics, and persistence. The rules engine is platform-independent Kotlin where practical. The UI is implemented with Jetpack Compose. The dice interaction produces a structured motion sample; a dice-outcome service converts it into outcomes under the selected profile and records enough event data to reproduce and audit a game.

## Proposed technology stack
- Kotlin, current stable Android Gradle Plugin and Kotlin versions compatible with the installed Android SDK.
- Android SDK, Jetpack Compose, Material 3.
- Kotlin coroutines/Flow for state and asynchronous effects.
- Android Sensor/gesture APIs as appropriate; on-screen pointer gesture is the required primary input.
- Android SoundPool or an equivalent low-latency sound API for dice rattling; Android haptics where supported.
- Room only if structured persistent game history/settings are required; DataStore for preferences.
- JUnit and coroutine testing, Compose UI tests, and Android instrumentation tests.

The stack is selected for native Android integration, maintainability, and direct access to touch, audio, haptics, and device testing. See [ARCHITECTURE.md](ARCHITECTURE.md).

## Documentation index
| File | Purpose |
|---|---|
| [SRS.md](SRS.md) | Functional/non-functional requirements and acceptance criteria |
| [ARCHITECTURE.md](ARCHITECTURE.md) | Components, data flow, decisions, and deployment |
| [IMPLEMENTATION.md](IMPLEMENTATION.md) | Dependency-ordered milestones and verification |
| [AGENT_PROMPT.md](AGENT_PROMPT.md) | Operational instructions for the coding agent |
| [.agent/STATE.md](.agent/STATE.md) | Initial implementation checkpoint |

## Current status
Specification package generated. Application implementation has not started. Several gameplay details are explicitly marked as assumptions or decisions requiring product confirmation in the SRS; the agent should use documented defaults unless a genuinely architecture-changing ambiguity is discovered.
