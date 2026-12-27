# Phase 3 completion checklist

This is the merge gate for Phase 3. A checked box means implemented **and verified**, not merely scaffolded. Do not mark the PR complete until all boxes are checked.

## Core architecture
- [x] Twist registry, definitions, manager and lifecycle scaffolding, with smoke tests.
- [x] Logical session clock, event bus, scoped subscriptions and scheduler, with smoke tests.
- [x] Session lifecycle hook integration (dormant until migration), with smoke tests.
- [x] Transactional live changes, including deactivation failure recovery and preservation of running state.
- [ ] Durable session/twist state and safe restart recovery.
  - [x] Versioned checkpoint model, atomic disk serialization, and paused recovery in the standalone runtime.
  - [ ] Verify checkpoint recovery against a real Minecraft world with a registered gameplay adapter.
- [ ] Owner-scoped effects, entities and scheduled task cleanup; no stale callbacks after stop/reload.
  - [x] Scoped lifecycle, player disconnect, and queued task cancellation verified in standalone tests.
  - [ ] Verify Dungeon Master summon cleanup and countdown cancellation in Minecraft.

## Legacy gameplay extraction
- [ ] Executable characterization/regression tests for all existing presets and Garden Life sessions.
- [ ] Extract Count-Based Lives and Time-Based Lives as independent twists; preserve preset behavior.
- [ ] Extract Soulmate Bond, linked deaths and canonical kill-credit handling.
- [ ] Extract Boogeyman, Secret Society and Secret Tasks; preserve objective interactions.
- [ ] Extract abilities, grants and In-Between transitions without changing Final Life behavior.
- [ ] Unify Trivia Bot with distinct scheduled, nighttime and In-Between strategies.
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
- The previous full Minecraft build failed on compatibility imports; fixes are committed but require a new full-build verification.
- Pending gameplay policy decisions must not be silently treated as approved.
