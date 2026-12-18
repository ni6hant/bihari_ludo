# Agent Implementation State

## Project status
- Phase: Milestones 0-3 (recon, foundation, domain model, Bihari rules engine) implemented.
- Overall status: Engine builds and its 38 unit tests pass; Android shell builds and launches. Full game UI, dice pipeline, audio, persistence and device validation remain.
- Latest build: `:engine:test` and `:app:assembleDebug` successful (offline Gradle 8.11.1).
- Latest test status: 38 engine tests pass. No app tests yet.

## Environment (verified 2026-12-19)
- Windows 10 (10.0.19045), PowerShell 7.7.1, JDK 21 (Temurin 21.0.10).
- Gradle wrapper 8.11.1 (offline distribution cached); AGP 8.10.1; Kotlin 2.0.21; Compose BOM 2025.05.00.
- Android SDK at `C:\Android`; platforms 34/35/36; build-tools 28.0.3/34/35; adb 37.0.0.
- Connected USB device: Xiaomi M2101K6P, API 36 (`ab082808`, authorized).
- No Android Studio installation; builds use the Gradle wrapper. No engine JVM plugin marker in the offline cache, so `settings.gradle.kts` maps the Kotlin JVM plugin id to the cached implementation module.

## Completed work
- Milestone 0: inspected existing docs-only repo, Git history, toolchain, SDK and device; preserved existing docs.
- Milestone 1: Gradle/Compose Android skeleton, pure-Kotlin `:engine` module, wrapper, `.gitignore`, theme/resources, placeholder activity; debug APK installed and launched on the device.
- Milestone 2: standard 15x15 cross board topology, 52-cell ring, starts/safe cells, home lanes, piece/player/stack/turn/state models, deterministic reducer, win detection and state validation.
- Milestone 3: stack formation/divisibility, rank blocking/pass option, isolated stamp policy, three-sixes transactional rollback, manual token allocation state, Home-ee/Cut-tee queues, killer freeze, one-time opening attempts, capture/freeze rules and extensive tests.
- Requirement IDs covered by engine tests: FR-001 to FR-005, FR-008 to FR-013, FR-015, FR-016 (engine side), NFR-003, NFR-004, NFR-007, SEC-003 (engine records).

## Current task
- Milestone 4: dice profiles, gesture normalization and outcome pipeline; then audio/haptics, game UI, persistence and device verification.

## Next steps
1. Implement dice profile weights, hidden assignment factory, seeded outcome provider and gesture normalizer with JVM tests.
2. Add preloaded rattling audio, haptics and lifecycle-safe dice-container interaction.
3. Build setup/game/summary Compose screens and ViewModel; enforce manual allocation and single-action auto-apply.
4. Add Gson snapshot persistence with corruption recovery and tests.
5. Add Compose/instrumentation tests, install on device, exercise full workflows, update traceability and take a final Git checkpoint.

## Important decisions
- Board convention: 51 ring positions (progress 0..50), six home-lane cells (51..56), home at 57; ring starts at indices 0/13/26/39 for Red/Green/Yellow/Blue; safe indices are each start and +8.
- Stacks exist only on the ring; a stack entering the home lane is rejected. Stack movement advances every member by the full divisible value.
- Provisional stamp policy captures the whole opposing stack as a unit; capture eligibility is rank-based. Killer freeze applies to all moved pieces for the rest of the turn.
- Base entry requires a six. The opening privilege counts three individual rolls and is permanently consumed on a six or after three failures.
- Hidden profile data stays in `GameState` for end-game disclosure but must be filtered from UI state and logs.
- Defaults: all stack sizes enabled, lower-rank pass OFF, three-sixes ON, Home-ee ON, Cut-tee ON, freeze ON, Balanced profile.

## Known blockers
- Exact product-owner approvals for dice bias percentages, stamp semantics and bonus details are unavailable; documented provisional constants/policies are used.
- Compose UI/instrumentation tests still to be added; device is available but was temporarily in use.

## Verification
- Last successful build: `.\gradlew.bat --offline :app:assembleDebug` (2026-12-19).
- Last successful tests: `.\gradlew.bat --offline :engine:test` -> 38 tests, 0 failures.
- Device: debug APK installed and `MainActivity` resumed on API 36 device.
- Outstanding: dice/gesture/audio/UI/persistence tests; end-to-end gameplay verification; final acceptance traceability.
