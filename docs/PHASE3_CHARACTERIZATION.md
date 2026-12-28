# Phase 3 — Characterization baseline

This branch is based on `garden-superpowers`. **Before altering gameplay classes**, record and execute these tests against the unmodified baseline, then repeat against the modular implementation. These are test specifications, not passing test results.

## Legacy preset invariants

| Preset | Baseline scenario | Assertions |
|---|---|---|
| Third Life | session start, death, kill, session end | starting lives, life colors, death penalty and kill behavior unchanged |
| Last Life | randomized life assignment, gifting, Boogeyman | same seed/config yields same life range, gift constraints and objective behavior |
| Double Life | soulmate assignment, linked lethal damage, food/effects/inventory toggles | only online/eligible players paired per preset rules; linked death once; config toggles unchanged |
| Limited Life | session clock, offline ticking, death/kill | time changes, display thresholds, offline policy unchanged |
| Secret Life | task assignment, success/failure, player kill | task health and kill rewards once, max-health constraints unchanged |
| Wild Life | wildcard start, rotation, finale Callback, end | identical configured wildcard order/eligibility and legacy finale; no stale callbacks |
| Past Life | both objectives enabled | executor choice and objective resolution unchanged |
| Nice Life | snow progression, Red Winter, voting, nighttime Trivia | snow/world settings, voting, question/reward behavior unchanged |
| Final Life | death realm, Trivia, Summon, abilities | same per-player ability grants, transitions, death counts and Summon links |
| Real Life | default Third Life behavior | inherited mechanics unchanged |
| Simple Life | trader spawn/trades | trader spawn timing and dirt trade outputs unchanged |

## Garden Life regression scenarios

- Start Double Life with an absent player and an odd number of eligible online players; verify no offline assignment steals a partner and no online player is silently stranded by a stale link.
- Start Last Life with configured minimum/maximum lives; verify objective activation and lifecycle.
- Start Wild Life with tailored Superpowers, Snails, Trivia Bot, Sponsor Games and finale Callback; verify the event-specific configuration remains authoritative.
- Pause/resume with active timed powers and wildcard entities; verify expected baseline behavior is captured **before** imposing new Custom Life pause semantics.
- Kill-credit assertions: linked soulmate death must not duplicate player kill reward; one original kill may satisfy distinct eligible objectives once.
- Explicit live disable and ownership migration: check state preservation vs cleanup **only for Custom Life**; legacy preset behavior must remain as originally implemented.

## Characterization harness requirements

1. Capture exact baseline versions, config snapshots and deterministic seeds; don't use wall-clock sleeps as assertions.
2. Run the existing multi-version build/check tasks before adding test dependencies; inspect loader-specific test support first.
3. Prefer pure domain tests for life progression, rotation selection, grant transaction idempotence, encounter consensus and state machines; use integration tests for server player/entity/teleport behavior.
4. Save failing baseline cases separately from behavior-preservation tests: an existing bug must not be silently treated as a required invariant.
5. Every extracted subsystem must have passing parity tests before changing the next one.

## Phase 3 initial work packages

- P3.1 Baseline characterization and test harness (this checklist).
- P3.2 Event identity and session logical clock, without changing preset behavior.
- P3.3 Twist registry, lifecycle ownership, generation guards and validation.
- P3.4 Migrate one low-risk twist behind compatibility adapter, then expand by category.
- P3.5 Custom Life config and executor GUI after regression suite.

**Status:** The repeatable [Fabric 1.21.11 server probe](verification/README.md) and the standalone smoke tests cover the legacy extraction. This baseline specification also records broader parity scenarios for the release gate in [the Phase 3 checklist](PHASE3_COMPLETION_CHECKLIST.md).
