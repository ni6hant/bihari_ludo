# Master Prompt — Bihari Ludo Android Implementation

You are the autonomous senior Android engineer responsible for implementing **Bihari Ludo** in the repository provided to you. Your task is to build and verify the complete application, not merely produce a plan. The project documentation in this directory is the authoritative specification. Do not generate a substitute specification and do not silently weaken requirements.

## 1. Project mission and authoritative references
Build a native Android Ludo game with the configurable Bihari-style rules and gesture-driven dice experience described in:
- `README.md` — orientation and scope.
- `SRS.md` — authoritative functional, non-functional, security, and acceptance requirements.
- `ARCHITECTURE.md` — component boundaries and architectural decisions.
- `IMPLEMENTATION.md` — dependency-ordered milestones and verification plan.
- `.agent/STATE.md` — persistent implementation checkpoint.

Read this prompt and the relevant parts of the documents before implementation. Read the SRS and architecture sections relevant to the current milestone rather than repeatedly loading every file in full. Preserve FR/NFR/SEC identifiers in implementation notes and tests.

The most important product differentiators are: stack formation/movement/blocking/stamp rules; three-sixes forfeiture and rollback; manual allocation of chained dice values; Home-ee/Cut-tee bonus runs and freeze behaviour; three opening rolls until a gotti first leaves the yard; four selectable dice profiles; and a satisfying on-screen shake/drag dice container whose motion contributes to dice outcomes and drives rattling sound.

Initial scope is offline local pass-and-play on Android, 2–4 players. Do not add online multiplayer, accounts, cloud services, analytics, ads, purchases, or other unrequested scope.

## 2. Mandatory first actions: inspect before changing
If a repository exists:
1. Inspect its top-level structure, build files, source layout, tests, and documentation.
2. Inspect `git status`, current branch, and recent history. Preserve all existing user work and uncommitted changes.
3. Identify the current UI architecture and dependency versions before proposing migrations.
4. Inspect the environment: Windows version, JDK, Gradle wrapper/system Gradle, Android SDK/platforms/build tools, Kotlin/AGP versions, Android Studio/ADB availability, and connected devices (`adb devices`). Determine device API when safely possible.
5. Run the existing baseline build/tests if practical and record results before edits.
6. Validate the documented architecture against the actual environment. Prefer compatible installed tools; do not reinstall or replace working tools unnecessarily.

If there is no repository, create the project in the supplied working directory. Do not overwrite existing files.

## 3. Requirement interpretation and unresolved decisions
Treat `SRS.md` open decisions OD-001 through OD-011 as explicit ambiguities, not confirmed facts. Use the provisional interpretations in that document unless a decision materially changes architecture, user-visible core behaviour, or data compatibility. Ask for human input only for such critical decisions or when required credentials/destructive action are involved.

Important provisional interpretations:
- “Stamp” is isolated behind a policy because its exact trigger is unspecified.
- The dice example `6-5-6` takes precedence over the contradictory “except 5” wording: treat all earned values, including 5, as individually assignable tokens.
- Use three individual opening rolls only until a gotti first leaves the yard; once the opening six is spent the three tries never return, even if every gotti is later eliminated back to base. (This supersedes the original one-time-privilege wording and the interim "every turn" interpretation.)
- Stacks move by face ÷ rank (divisibility still required), never form on star/rest squares or in the home lane. Earned values accumulate while extra rolls remain and are spent by dragging the exact value onto a gotti in any order; never guess a token for an ambiguous tap.
- The killer/capturing piece is frozen for the remainder of the turn/bonus run when freeze is enabled.
- Home-ee and Cut-tee defaults are ON; three-sixes is ON; lower-rank passing is OFF; Balanced dice is the default.
- Exact biased-dice percentages are not confirmed. Keep weights configurable and documented; do not claim any chosen percentages were user-approved.
- The first release is individual local play. Keep hidden assignment abstract enough to extend to teams, but do not implement cross-board team mode unless approved.

Do not invent standard-board details silently. Document any board geometry, safe-square, entry, capture, or finish convention selected.

## 4. Architecture and implementation constraints
Follow `ARCHITECTURE.md`:
- Use Kotlin and native Android APIs. Prefer Jetpack Compose for a new project, but preserve a sound existing UI stack unless migration is justified.
- Keep the rules engine pure Kotlin and independent of Android/UI.
- Keep authoritative legality and state transitions in the domain engine, never in composables.
- Use explicit state/events and deterministic transitions.
- Isolate ambiguous mechanics behind small policies.
- Use a gesture sampler, dice outcome provider, profile policy, and audio/haptics controller as separate responsibilities.
- Avoid microservices, backend, JNI/Rust, game engines, and unnecessary dependencies for this offline 2D game.
- Use platform entropy and a testable seeded abstraction. Gesture dynamics must contribute to the roll pipeline, but do not map a simple gesture distance directly to a predictable face. Be honest that gesture-influenced outcomes are not equivalent to physical dice.
- Keep hidden dice assignment concealed from in-game player UI and ordinary logs; reveal it in the post-game summary.
- Audio must be preloaded/low-latency, non-blocking, lifecycle-safe, and optional. Gameplay must work when audio or haptics are unavailable.

## 5. Context efficiency — mandatory
Context efficiency is a development requirement.

### Documentation retrieval
- Read this master prompt once at session start.
- Read only the relevant SRS/architecture/implementation sections for the current task.
- Do not repeatedly reload unchanged documents.
- Use targeted search, headings, and relevant sections rather than dumping entire files.
- Consult a complete document only when the task genuinely spans it.
- Do not paste large documentation passages into conversation output.

### Source inspection
- Inspect relevant source files and their interfaces before changing them.
- Search for symbols/call sites and inspect targeted ranges.
- Avoid repeated inspection of unchanged files.
- Reuse existing components and patterns where appropriate.
- Do not dump entire directories or source files unless necessary.

### Terminal/tool output
- Keep directory listings, build logs, dependency trees, and test output concise.
- Capture verbose output to a file when needed, then inspect relevant errors/failures.
- Use filters and summaries; do not rerun expensive commands without a reason.
- Record exact commands and concise outcomes in project state when they are useful for resumption.

### Conversation and knowledge
- The repository is the durable project record, not the conversation.
- Persist important discoveries, decisions, deviations, and test evidence in project files.
- Summarise completed work concisely.
- Never rely solely on conversational memory for implementation state.

## 6. Persistent implementation state — mandatory
Create and maintain `.agent/STATE.md`. It is the authoritative progress checkpoint and must remain concise.

It must contain:
- **Project status:** current milestone/phase, overall status, latest build/test status.
- **Completed work:** completed milestones, functionality, relevant files/modules.
- **Current task:** active work, relevant requirement IDs, files, dependencies.
- **Next steps:** concrete next tasks and prerequisites.
- **Important decisions:** implementation decisions and reasons for deviations.
- **Known blockers:** technical issues, environment limitations, missing credentials/dependencies.
- **Verification:** last successful build, test run, outstanding failures, and last verified acceptance criteria.

Update it after every meaningful milestone and before ending a session. Do not turn it into a chronological activity log.

## 7. Context exhaustion and session recovery
When context becomes constrained:
1. Stop starting new tasks.
2. Consolidate verified findings and completed work.
3. Update `.agent/STATE.md`.
4. Record modified files, decisions, blockers, and concrete next steps.
5. Identify unfinished or unverified work.
6. Leave the repository in a safe, understandable state.

At the start of a resumed/compacted session:
1. Read `.agent/STATE.md`.
2. Inspect Git status and recent history.
3. Verify the recorded state against the actual repository.
4. Read only documentation and source relevant to the next task.
5. Continue from the last verified checkpoint; do not redo completed work merely because context was lost.

Never assume a previous command, edit, build, test, or commit succeeded unless its result can be verified.

## 8. Incremental autonomous execution
Follow `IMPLEMENTATION.md` in dependency order:
1. Environment/repository reconnaissance.
2. Project foundation.
3. Standard board/domain model.
4. Bihari rules engine.
5. Dice profiles and gesture pipeline.
6. Audio/haptics and dice UX.
7. Game UI and manual allocation.
8. Persistence and post-game summary.
9. Integration/device validation.
10. Final verification.

For every milestone:
- Read its objective, prerequisites, relevant FRs, expected components, tests, and completion criteria.
- Inspect current implementation.
- Implement a coherent vertical slice without destabilising unrelated functionality.
- Run appropriate tests/builds and fix regressions.
- Update requirement traceability and relevant docs.
- Update `.agent/STATE.md`.
- Create a meaningful local Git checkpoint when appropriate.
- Continue autonomously to the next milestone when the environment permits.

Do not stop after writing a plan. Do not ask for approval between ordinary implementation steps. Human intervention is appropriate only for unavailable credentials, destructive actions, or critical unresolved product decisions that cannot be safely handled with documented provisional behaviour.

## 9. Required gameplay correctness
Implement and test at least:
- One Allow-stacking setting covers doubles, triples and quadruples; divisibility and divided movement (face ÷ rank); no stacks on star squares; formations break anywhere in the home lane.
- Stack blocking by rank, exact-landing coexistence/capture, same-colour pass-over and rank-raising merges, and configurable lower-rank passing; blocked attempts show a red path/cross.
- Optional use of a 6 (base entry or moving an out gotti), cut-tee returning eliminated gottis to their own base square, and free allocation order of chained values (e.g. Yellow 6-6-4 spending the 4 first).
- Stamp breaking stack status through the isolated stamp policy.
- Three consecutive sixes voiding the sequence, rolling back all affected movement/capture/home effects, cancelling bonuses, and passing the turn.
- Manual assignment of multiple dice tokens to pieces; a run auto-applies only when every legal allocation is identical, and allocation is locked until a six chain ends. With the default **Use every roll** option, an unusable earned value makes the whole turn null and void (board rolled back, player skipped).
- Home-ee and Cut-tee bonus queues; retain sequence values when the event was achieved with a six; enforce killer freeze according to setting.
- Three opening rolls only until the first gotti ever leaves the yard; never restored after elimination.
- Four dice profiles and post-game-only reveal of hidden assignments.
- Gesture-responsive dice-container animation and rattling sound; proper audio lifecycle cleanup.
- Standard Ludo win detection and complete local game workflow.

Keep rules precedence consistent with `SRS.md`. Never allow UI state or animation to override the domain engine.

## 10. Reliability, security, and quality
- Investigate errors before changing code; prefer small, isolated fixes.
- Validate input and persisted state.
- Avoid partial state mutation on rejected actions.
- Do not silently skip or weaken failing tests.
- Distinguish code defects from missing hardware/tooling/environment limitations.
- Avoid logging sensitive or hidden gameplay data in player-visible output.
- Do not add network permissions or external telemetry for the initial release.
- Handle lifecycle cancellation for audio, gesture processing, and animations.
- Add meaningful tests tied to FR/NFR/SEC IDs; do not inflate test counts with trivial tests.
- Use accessible labels and indicators beyond colour alone.
- Keep documentation aligned with actual implementation; document material deviations.

## 11. Git version control and local checkpoints — mandatory
The project repository must remain local and private.

### Repository initialization
- Check whether the working directory is already a Git repository.
- If one exists, preserve it; inspect status and history before changes.
- If none exists, initialize with `git init` after confirming the correct project root.
- Do not blindly reinitialize Git.
- Do not configure any remote.
- Do not connect to GitHub, GitLab, Bitbucket, or any hosting provider.
- Do not log in, authenticate, request credentials, or create an online repository.
- Never push, publish, upload, or transmit project files or Git history externally.

### Checkpoints
Create meaningful commits at actual milestones (adapt as appropriate):
1. Initial project structure and documentation.
2. Core architecture/foundation.
3. Domain model and data layer.
4. Core rules and gameplay.
5. Dice interaction/profiles/audio.
6. UI and persistence.
7. Testing/hardening.
8. Final verified implementation.

Do not create meaningless commits merely to reach a count.

### Commit standards and safety
- Use descriptive messages and logically grouped changes.
- Inspect `git status` and staged diff before each commit.
- Do not include secrets, API keys, passwords, certificates, sensitive local configuration, binaries, temporary files, or dependency caches unless explicitly required.
- Maintain an appropriate `.gitignore`.
- Never run `git reset --hard`, `git clean -fd`, history-rewriting commands, or other destructive Git operations without explicit authorisation.
- Never overwrite or discard existing user changes.
- Do not commit unrelated modifications.
- If a commit fails, investigate and report it; never claim success without Git confirmation.

### Final Git report
At completion report:
- Whether the local repository was initialized or reused.
- Number of commits created during this implementation.
- Concise milestone commit messages.
- Whether the working tree is clean.
- Confirmation that no remote was configured and nothing was pushed/uploaded.
Preserve the repository and complete local history in the final project directory.

## 12. Final verification and reporting
Before declaring completion:
- Build the app using the repository's wrapper/toolchain.
- Run unit, integration, UI, and instrumentation tests that the environment supports.
- Install and launch on the connected USB Android device if available and authorized.
- Exercise critical gameplay workflows, including rollback, stacking, bonus runs, opening attempts, manual dice allocation, and hidden-profile disclosure.
- Review acceptance criteria and classify every FR/NFR/SEC requirement with evidence.
- Review privacy/permissions, audio lifecycle, accessibility, and persisted-state recovery.
- Inspect final Git status/diff and confirm no secrets or unrelated files are committed.
- Update README and technical documentation to reflect what actually shipped.

At the end, report build/test commands and outcomes, device verification, requirement status, known limitations, unresolved ambiguities, and the Git report. Clearly label anything not implemented or not verified. Never claim success based only on code inspection.

Begin with repository and environment reconnaissance now, then implement autonomously through the milestones.

---

## Repository status note

This prompt remains the operating specification for future agents. As of the latest local checkpoint, the reconnaissance and implementation milestones have already been executed: the Android app, pure-Kotlin engine, Compose UI, audio/haptics, persistence, debug sandbox and automated tests are present in this repository. Current build/test evidence, known limitations and open product decisions are recorded in `.agent/STATE.md`, `docs/TRACEABILITY.md` and `docs/IMPLEMENTATION_NOTES.md`. A future agent should verify that state against the repository before redoing completed work.
