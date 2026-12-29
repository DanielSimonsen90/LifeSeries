# Custom Life: phased plan

This plan splits the remaining Custom Life work into phases that each run through `/issue`. It is phased, so `/issue review` keeps this file and each phase's state file until Phase 5.

## Where the context lives

| Source | Holds | Status |
| --- | --- | --- |
| `docs/CUSTOM_LIFE_REFACTOR.md` | Approved gameplay rules, phase acceptance | Source of truth for rules |
| `C:/Users/Ejer/.claude/plans/LifeSeries/2026-12-29 14-32 - issue custom-life.md` | All questions and the decisions that answer them | Source of truth for decisions and open questions |
| `2026-12-29 14-32 - Custom Life decision log archive.md` (this folder) | Full history, research notes and technical defaults from the old docs branch | History. The roadmap wins on conflict |
| `docs/CUSTOM_LIFE_PHASE4A.md`, `docs/CUSTOM_LIFE_PHASE4B.md` | Entry points, settings, verification probes, handoffs | Current for merged work |
| `docs/PHASE3_CHARACTERIZATION.md`, `docs/PHASE3_COMPLETION_CHECKLIST.md`, `docs/verification/` | Preset baselines and the server fixtures | Needed for Phase 5 |

Nothing is deleted before Phase 5. Before any planning file is removed there, everything that describes how Custom Life behaves moves into lasting docs.

## Running a phase

1. Branch from the current `feature/custom-life` head, using the branch name in the phase.
2. `/issue solve` with this file open. `solve` reads the phase below, the rules it names and the questions it lists, and copies them into that branch's state file.
3. The listed decisions are answered. A new business question is recorded, not defaulted.
4. `/issue test`, `/issue review`, `/issue pr`. PRs target `feature/custom-life`.

To answer open questions at any time, run `/issue open` on `feature/custom-life` with your answers, for example `/issue open Q1: 20 minutes. Q10: yes`. Answers are recorded as decisions. Code is written only when the owning phase runs.

## Done already

| Phase | Result |
| --- | --- |
| 1. Catalogue | ✅ Accepted |
| 2. Compatibility rules | ✅ Core rules accepted, later answers in the state file |
| 3. Core architecture | ✅ Merged in #29 and #31. Preset parity is checked in Phase 5 |
| 4A. Profiles and validation | ✅ Merged in #32 |
| 4B. Runtime bindings and rotation | ✅ Merged in #33 |

## Phase 0: baseline fixes

Branch `feature/cl-baseline`. No open questions.

- ⬛ Fix the Fabric 1.21 and 1.20 compile errors in the superpower and sponsor reward files.
- ⬛ Decide whether the `online substitute resolves as partner` probe failure is a Double Life bug or an outdated fixture, fix it, and run the rest of the legacy preset probe.
- ⬛ Bring `main`'s Sponsor Games changes into `feature/custom-life` and reconcile `SponsorGames.java`.

Context: "Verification" and "Open items" in `docs/CUSTOM_LIFE_PHASE4B.md`.

## Phase 4C-1: abilities

Branch `feature/cl-4c1`. Decisions: Q1 to Q3, Q6, Q8, Q17.

- ✅ Trial and Owned grants, with Equipped as an independent flag.
- ✅ A trial lasts until the player's next trigger of the same source, or until that source is disabled. It then unequips, unless an Owned grant remains.
- ✅ Equip cap is configurable and off by default. Owned abilities accumulate.
- ✅ Trials cost no hearts.
- ✅ Propose the exact survival priority list (passive effects first) for Daniel's approval.
- ✅ Assignments and cooldowns survive restart.
- ✅ Survival abilities use one fixed priority. Only the first successful one spends its cooldown.

Rules: "Timing, rotation and world settings" and "Trivia, abilities and shared visits" in the roadmap. Reuse: the ability grant ownership extracted in Phase 3 and the current ability managers.

## Phase 4C-2: Trivia Bot

Branch `feature/cl-4c2`. Depends on 4C-1. Decisions: Q1, Q5, Q11, Q15, Q17.

- ⚠️ One Trivia Bot with scheduled, nighttime and In-Between strategies, each with its own rewards. Remaining: the In-Between strategy (4C-3).
- ✅ One active encounter per player. Collisions queue and keep their origin.
- ✅ Session end lets an active question finish and drops queued ones. Live disable cancels without reward.
- ✅ Trivia rewards and Secret Task submissions each give a trial at a configurable 10% chance.
- ⚠️ Full disable clears all queued encounters and pending spawns. Disabling one strategy clears only its own. Canceling an In-Between encounter releases its exit gate. Remaining: the exit gate (4C-3).
- ✅ Unfinished encounters recover after restart without duplicate bots or rewards.
- ⬛ If any rotating binding gains a dependency or conflict, first add blocked-rotation handling: block only rotation, keep the session and current twists running, report why, retry after a safe reload, discard at session end. Report unfilled slots and pick the largest compatible subset. Not needed so far: `trivia_bot` adds no dependency or conflict.

Rules: "Trivia, abilities and shared visits" and "Timing, rotation and world settings". Reuse: the strategy selector from Phase 3.

## Phase 4C-3: shared In-Between visits

Branch `feature/cl-4c3`. Depends on 4C-1 and 4C-2. Decisions: Q6, Q7, Q9 to Q12, Q16.

- ⬛ With Soulmate Bond and the In-Between selected, Summon is shared by the soulmate pair and links at most a third player, who cannot use it. A shared activation affects only the activator, with a shared cooldown.
- ⬛ Temporary summons are cleaned up.
- ⬛ One shared question per linked visit. Unmatched answers are revisable and matching answers resolve once.
- ⬛ Answers survive disconnect. The visit waits for reconnection. An executor can cancel without reward.
- ⬛ A shared power-up commits only with both players online and agreed, atomically and once. An executor can cancel without a grant.
- ⬛ A shared answer rolls once and applies to both. A shared power-up costs each soulmate the normal amount.
- ⬛ A visit stays open past session end and season finale until completed or canceled.
- ⬛ Exit is coordinated. A failed teleport is retried without repeating the grant, and the player who got out keeps playing.
- ⬛ The Final Life Summon preset keeps its current behavior.

Rules: "Trivia, abilities and shared visits". Technical defaults: "Trivia Bot, shared In-Between and exit state machine" in the archive.

## Phase 4C-4: superpowers

Branch `feature/cl-4c4`. Depends on 4C-1. Decisions: Q4, Q18.

- ⬛ Wild Life Superpowers are a selectable Custom Life twist. While it is active, players gain superpowers through its existing grant path.
- ⬛ While it is not active, superpowers can be earned the same way as abilities, as Trial and Owned grants.
- ⬛ Time Control temporarily overrides Time Dilation without stacking, then restores the current baseline. A second use restarts the duration and spends the cooldown.

Rules: "Timing, rotation and world settings" in the roadmap. Reuse: the Wild Life superpower managers and the tick-rate arbiter.

## Phase 4D: executor GUI

Branch `feature/cl-4d`. Depends on 4C.

- ⬛ Show the profile, enabled twists, settings, rotation eligibility, warnings and valid executor choices.
- ⬛ Preview a live change and its validation result before applying it.
- ⬛ Authorized encounter cancellation.
- ⬛ Server-side validation stays authoritative. Ordinary players cannot change settings.
- ⬛ Every twist the GUI offers has a verified runtime binding. Deferred ones are recorded.

Rules: "Live changes and recovery" and the 4D row in the roadmap.

## Phase 5: integration and release

Branch `feature/cl-release`. Decisions: Q14 (release into `main`).

- ⬛ Every check in "Phase 5" of the roadmap: preset parity, Garden Double, Last and Wild, a multiplayer Custom Life run, full builds, umbrella PR #27.
- ⬛ The unchecked release gate in `docs/PHASE3_COMPLETION_CHECKLIST.md`.
- ⬛ Move behavior documentation into lasting docs, fix the reference to the old docs branch in `docs/CUSTOM_LIFE_IMPLEMENTATION.md`, then remove the planning files.
