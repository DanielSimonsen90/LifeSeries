# Phase 3 completion checklist

This is the merge gate for Phase 3. A checked box means implemented **and verified**, not merely scaffolded. Do not mark the PR complete until all boxes are checked.

## Core architecture
- [x] Twist registry, definitions, manager and lifecycle scaffolding, with smoke tests.
- [x] Logical session clock, event bus, scoped subscriptions and scheduler, with smoke tests.
- [x] Session lifecycle hook integration (dormant until migration), with smoke tests.
- [x] Transactional live changes, including deactivation failure recovery and preservation of running state.
- [x] Durable session/twist state and safe restart recovery.
  - [x] Atomic world checkpoint round trip, including separate session and twist clocks, paused recovery, world isolation, and deletion after an explicit end.
  - [x] Reopened a Fabric 1.21.11 world with a registered test twist. Verified paused recovery across server ticks and checkpoint removal after an explicit session end.
- [x] Owner-scoped effects, entities and scheduled task cleanup; no stale callbacks after stop/reload.
  - [x] Scoped lifecycle, player disconnect, reload that rebuilds scopes, and queued task cancellation verified in standalone tests.
  - [x] Verified Dungeon Master summon and effect cleanup on reload, the Wild Life disconnect hook, and session end on Fabric 1.21.11. Verified preservation of a pre-existing effect and cancellation of a stopped countdown.

## Legacy gameplay extraction
- [ ] Executable characterization/regression tests for all existing presets and Garden Life sessions.
  - [x] Local Fabric 1.21.11 probes exercised scoreboard reads, writes, resets and Trivia Bot strategy selection across all eleven presets, plus Garden Life start and stop in Double, Last and Wild Life.
  - [ ] Add repeatable gameplay coverage for each preset’s distinct mechanics and for Garden Life play through the finale.
- [ ] Extract Count-Based Lives and Time-Based Lives as independent twists; preserve preset behavior.
  - [x] Characterize and extract shared score arithmetic, configured life teams, and Limited Life timer thresholds and charge cadence. Legacy managers call the extracted rules.
  - [x] Count- and time-based twists own their score operations through the existing world scoreboard. Verified saved countdown phase, pause, offline charging, and score retention after deactivation.
  - [ ] Verify preset-specific death, kill and gifting behavior in Minecraft.
- [ ] Extract Soulmate Bond, linked deaths and canonical kill-credit handling.
  - [x] Extract linked damage and shared direct/recent kill credit. Verified that linked damage skips player kill credit in Double Life.
  - [ ] Extract pair state, pairing and substitution rules.
- [ ] Extract Boogeyman, Secret Society and Secret Tasks; preserve objective interactions.
- [ ] Extract abilities, grants and In-Between transitions without changing Final Life behavior.
- [ ] Unify Trivia Bot with distinct scheduled, nighttime and In-Between strategies.
  - [x] Use one strategy selector for bot handlers and presentation. Verified all three choices on Fabric 1.21.11.
  - [ ] Verify scheduling, voting, rewards and In-Between encounters.
- [ ] Extract Wild Life wildcard implementations and rotation/finale handling.
- [ ] Extract world/environment modifiers and shared tick-speed arbitration.

## Verification and release gate
- [ ] Confirm every existing preset still behaves as before.
- [ ] Confirm Garden Life Double/Last/Wild sessions, superpowers, finale and pause/reload behavior.
- [ ] Pass targeted smoke/regression tests and integration tests.
- [ ] Pass full supported Minecraft target compilation on feature/custom-life before umbrella merge.
- [ ] Review and resolve any remaining Phase 3 defects; then merge PR #31 into feature/custom-life.

Notes:
- The standalone smoke suite currently passes, but does not prove Minecraft gameplay parity.
- The local Fabric 1.21.11 core architecture probes passed. Full supported-target compilation remains a release gate on `feature/custom-life`.
- Pending gameplay policy decisions must not be silently treated as approved.
