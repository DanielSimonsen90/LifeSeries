# Custom Life implementation plan

Custom Life lets a session executor build a Life Series game from reusable mechanics. An executor can choose a preset or configure a composition, see why combinations are invalid, and safely change supported settings while the server is running. Players keep the rules and progression of the game they actually joined. Selecting an existing preset must preserve its gameplay, saved worlds, commands, and Garden Life behavior.

The umbrella is [PR #27](https://github.com/DanielSimonsen90/LifeSeries/pull/27). Its head is `feature/custom-life` and its current GitHub base is `main`. Garden Superpowers is the historical compatibility baseline. Earlier planning named `garden-superpowers` as a target, so confirm the intended release destination before the umbrella merge if the base differs from the agreed release route. Phase PRs target `feature/custom-life`. The implementing assistant self-reviews and maintains the checklist. Daniel makes gameplay decisions and joins when human playtesting is needed.

## Phase map

| Phase | Status | Outcome |
| --- | --- | --- |
| 1. Discovery and catalogue | Decisions accepted | Identify complete mechanics and the presets that compose them. The catalogue below records the baseline. |
| 2. Compatibility and interactions | Core decisions accepted | Specify dependencies, conflicts, ownership, scheduling, abilities and shared encounters. Open product choices are called out below. |
| 3. Core architecture and legacy extraction | Merged | Session runtime, validation, lifecycle, persistence and legacy rules landed through [#29](https://github.com/DanielSimonsen90/LifeSeries/pull/29) and [#31](https://github.com/DanielSimonsen90/LifeSeries/pull/31). Broader gameplay parity remains a Phase 5 gate. |
| 4. Custom Life configuration and gameplay | In progress. 4A merged in [#32](https://github.com/DanielSimonsen90/LifeSeries/pull/32), 4B merged in [#33](https://github.com/DanielSimonsen90/LifeSeries/pull/33), 4C in progress. See the [4B handoff](CUSTOM_LIFE_PHASE4B.md#phase-4b-handoff). | Deliver the configurable session end to end, including runtime bindings, rotation, abilities and encounters, and the executor GUI. |
| 5. Integration and release | Pending | Verify existing presets, Garden Life and Custom Life, run the umbrella build, playtest, and prepare the umbrella PR for merge. |

## Phase 1. Catalogue and boundaries

A twist is a complete gameplay mechanic. Dependent mechanics belong to its settings. Time-Based Lives includes its clock, kill rewards and death penalties. Randomized starting lives are a Count-Based Lives setting. Presets select twists and settings together. Preserve exceptional preset behavior through compatibility adapters where necessary.

| Area | Catalogue |
| --- | --- |
| Life and progression | Count-Based Lives with fixed or randomized starts, Time-Based Lives, Final Life progression |
| Social and objectives | Soulmate Bond, Boogeyman, Secret Society, Secret Tasks, Nice/Naughty voting |
| Abilities and realms | Wild Life Superpowers, Earned Abilities, The In-Between, Summon as an earned ability |
| Encounters | One Trivia Bot feature with scheduled Wild Life, nighttime Nice Life, and In-Between strategies |
| Wildcards and extras | Size Shifting, Hunger, Snails, Time Dilation, Mob Swap, Callback, Sponsor Games, Simple Traders |
| World and orchestration | Winter Progression, Red Winter, Wildcard Rotation |

Existing preset names and the characterization matrix are in [Phase 3 characterization](PHASE3_CHARACTERIZATION.md). Garden-specific defaults, event sequencing and operator rules are in [Garden Event API](garden-event-api.md) and [Garden superpowers](garden-superpowers.md). The catalogue is a product inventory. Phase 4 must verify which entries have a production Custom Life runtime binding before exposing them as available.

## Phase 2. Approved gameplay rules

Apply these to Custom Life. Legacy presets keep their existing behavior unless a separate compatibility change is approved.

### Lives, bonds and objectives

- Final Life progression uses Count-Based Lives. Give one provider authority over a player's life score. Validate conflicting ownership and keep native preset scoring intact.
- A linked soulmate death counts as one canonical credited kill with linked consequences. One legitimate kill can progress multiple distinct eligible objectives once each.
- Boogeyman and Secret Society have configurable **Exclusive**, **Combined**, and **Executor Choice** activation. Secret Tasks runs independently.
- Soulmate Bond with Final Life uses a shared In-Between visit and one agreed power-up. A summoned partner shares hearts and progression. Individual ability ownership remains with the owning player.
- The accepted ability sharing matrix is Green, all shared with no cooldown. Yellow, Air Jump, Dash and Health Vision individual, Second Wind and Shield Bash shared. Red, Snail Protect shared and the other abilities individual. Dark Red, all shared. With Soulmate Bond (paired from the beginning) and the In-Between both selected, Summon is shared by the soulmate pair. It brings a third player into the soulbond group, three at most, and that player cannot use Summon. Summon cannot target a player with another soulmate. A shared activation affects only the activator, and both share the cooldown. Explicitly test Summon and shared cooldown behavior.

### Timing, rotation and world settings

- Rotation has a configurable maximum number of concurrent twists. Consecutive repeats are allowed. The same twist cannot be active twice. An empty eligible pool blocks a session start when rotation is enabled.
- Callback's finale rerolls every rotating slot within the concurrent cap and may reselect the twists that were just active. Persistent twists stay untouched. If conflicts prevent filling the cap, activate the largest compatible subset and tell the executor which constraints left slots empty.
- If no eligible twist can activate compatibly, block only the rotation. The session and the current rotating twists keep running. Tell the executor why. A safe reload retries the one pending rotation, without replaying missed ones. Session end discards it.
  - **Not implemented.** The rotation controller throws in this case and nothing in the tick path catches it. No rotating binding declares a dependency or conflict yet, so it cannot currently happen. Implement this before adding one. Reporting unfilled slots is also missing, and the greedy selection does not guarantee the largest subset once constraints exist.
- Pausing freezes session-driven timers and effects, Trials persist through a pause. Owned powers are unusable outside active sessions. Winter progression follows session time.
- Conflicting world settings block a session start. In Custom Life, Time Control temporarily overrides Time Dilation. A second Time Control activation restarts the shared override's duration from the newest use and spends the cooldown, without adding durations or stacking slowdown. Restore the current Time Dilation baseline on expiry. Phase 3's legacy tick-rate arbiter selects the newest active override, so verify the Custom Life policy explicitly when wiring it.
- Use fixed, mod-defined prevention priority when multiple survival abilities could save a player. Passive effects go before limited emergency saves. The approved order is Ground Pound slam landing, Air Jump landing, Trident spin, Parry, Snail Protect, Second Wind. Only the first successful prevention consumes its cooldown. Final Life keeps its grant order.

### Trivia, abilities and shared visits

- Trivia Bot remains one feature with distinct trigger and reward strategies. If encounters collide, queue the second. At normal session end, let an already active question finish before cleanup and drop queued encounters. An answer given after the session has ended earns its reward but no curse, and existing curses are removed at session end. Explicit live disable cancels immediately without a reward.
- Disabling the whole Trivia Bot discards all queued encounters and pending spawns. Disabling one strategy cancels only that strategy's active and queued encounters, and the others keep their order. Canceling an In-Between encounter releases its Trivia exit gate immediately.
- **Trial** and **Owned** are grant types. **Equipped** is an independent usability flag. A trial can come from Trivia Bot or Secret Tasks, lasts until the same player's next trigger of that source (Trivia Bot spawn or Secret Task), and then unequips. Disabling the source removes its trials. Each source gives a trial with a configurable 10% chance, and trials cost no hearts. An owned ability is permanent, accumulates without limit and can be earned via In-Between selection. An equip cap is configurable and off by default. Preserve assignments and cooldowns across restarts. Clean up temporary summons. While the Wild Life Superpowers wildcard is active, players gain superpowers through its existing grant path. Otherwise superpowers can be earned the same way as abilities.
- Summon-linked partners receive one shared In-Between question. Both confirm an answer. Unmatched answers can be revised until both match, and the result resolves once. Preserve selections across disconnect and wait for reconnection. An executor can cancel a stalled encounter. Cancellation removes only the Trivia gate and grants no reward. Other visit requirements still apply. A shared answer rolls once, and the normal reward or penalty applies to both. The visit stays open past session end and season finale until completed or canceled, with no new ordinary Trivia spawns.
- Both players must be online before committing a shared power-up. Mismatched picks are revised until they match, and each soulmate pays the normal heart cost. An executor may cancel a stalled choice without granting it. Commit the grant atomically and idempotently and initiate both exits. If one teleport fails, retry that exit without repeating the grant. The player who exited successfully can continue playing.

### Live changes and recovery

- Enabled state, rotation eligibility, and controller ownership can change mid-session after validation. Reject invalid candidates before mutation. Failed application must leave the previous working setup intact.
- Moving an active twist between owners preserves runtime state, assignments, cooldowns and entities. Disabling a twist runs owner-scoped cleanup. Track temporary resources separately from durable progression.
- Record any mechanic-specific disable/re-enable behavior that cannot be derived from these rules. An open policy question must not turn into a silent gameplay default.

## Phase 3. What is available to reuse

Start with `seasons/twist` in the Java source tree. It contains `TwistRegistry`, `TwistValidator`, `TwistManager`, `TwistRuntime`, `TwistTransitionCoordinator`, `SessionClock`, and the scoped scheduler, event bus and checkpoint store. The session owns the runtime. Reuse Count/Time life rules, soulmate pair handling, kill credit, objectives, ability grants and visits, Trivia strategy routing, wildcard rotation rules, and tick-rate arbitration where they fit. Some legacy classes call extracted rules directly. Check whether each mechanic has an actual selectable runtime binding before implementing its UI.

Nine standalone smoke tests and targeted Fabric 1.21.11 probes passed during Phase 3. The server probe exercises all eleven presets and the Garden Double/Last/Wild finales. It uses representative server-side scenarios. The [Phase 3 checklist](PHASE3_COMPLETION_CHECKLIST.md), [merged PR](https://github.com/DanielSimonsen90/LifeSeries/pull/31), and [repeatable server fixture](verification/README.md) record the coverage and remaining release checks.

## Phase 4. Build Custom Life

Use the following implementation slices in dependency order. Each slice can have its own PR to the umbrella branch.

| Slice | Work | Acceptance |
| --- | --- | --- |
| **4A. Profiles and validation** | Define the server-owned, versioned profile with stable twist IDs, enabled selections, typed settings, ownership and rotation eligibility. Map presets to their existing behavior. Connect profile loading and saving to the established config workflow and runtime checkpoint boundary. Provide server operations for listing, reading, validating and applying profiles that the UI can call. | A saved profile round-trips and reloads. An invalid, stale or unknown configuration gives actionable errors and leaves the active profile and world state working. A legacy saved world continues to load. |
| **4B. Runtime bindings and rotation** | Register real factories and metadata for selectable twists. Wire activation and events at normal session entry points. Implement configurable rotation, objective activation modes and live ownership migration using the transition coordinator. Compare each binding with its preset adapter. | A mixed Custom Life profile starts, progresses, pauses, resumes, reloads and ends. Invalid combinations and empty enabled rotation are rejected. Live migration preserves state and entities. Disable or stop cleans up only resources owned by the affected twist. A representative composition survives a restart. |
| **4C. Earned abilities, Trivia and the In-Between** | Connect trial, owned and equipped state to gameplay and rewards. Wire the three Trivia triggers through a shared encounter queue with strategy-specific rewards. Implement shared question consensus, shared choice transaction and recoverable exits. Reuse current ability managers, visit APIs and packets where possible. | Verify trial removal on the next trigger and on source disable, preservation across restart, survival priority, exactly-once grants, duplicate or concurrent requests, disconnect/reconnect, cancellation, and partial teleport failure. Verify the different normal-end and live-disable Trivia outcomes and legacy Final Life behavior. |
| **4C superpowers** | Wire Wild Life Superpowers as a selectable twist on their existing grant path. Without it, make superpowers earnable like abilities. | A selected twist grants superpowers in Custom Life, and without it they can be earned as Trial and Owned grants. Time Control overrides Time Dilation without stacking and restores the current baseline. |
| **4D. Executor GUI** | Use the existing config and network conventions. Show the current preset or Custom Life profile, enabled twists, settings, rotation eligibility, warnings, and valid executor choices. Show a proposed live change and its validation outcome before applying it. Expose authorized encounter cancellation where applicable. | An executor can configure, save, reopen and apply a profile end to end. Server-side validation remains authoritative for all packets. Ordinary players cannot change settings. Invalid or stale edits leave the running configuration working and explain what can be fixed. |

**Product decisions.** The gameplay questions for abilities, Trivia and shared visits are answered in the rules above. In Combined mode one player can be both Boogeyman and Secret Society, and a kill counts once for each. Conversion priority where their death rules clash is not verified. Custom Life is released into `main`. Treat profile format, API naming and UI layout as implementation choices unless they alter gameplay. Record new decisions here as they are made.

**Phase 4 exit.** The server can run a meaningful Custom Life composition from persisted configuration through every session transition. The executor can configure and operate it through the GUI. Every catalogue entry offered by the GUI has a verified runtime binding. Record any deferred entry explicitly before calling the phase complete.

## Phase 5. Integration, playtest and release

- Compare representative gameplay against the Phase 3 characterization matrix, with special attention to saved state, kill/gift rules, ownership, commands and old presets. Use the existing server fixture and record any additional scenarios and results.
- Play through Garden Double, Last and Wild beyond the server probe. Check online pairing and substitutions, configured starts, Boogeyman, tailored powers and wildcard order, pause/resume, safe reload, finale border and size behavior, and cleanup. Use the Garden-specific docs for the exact scenarios.
- Run a multiplayer Custom Life session from configuration to finale. Include executor vs ordinary-player permissions, rotations, objectives, reward grants, shared visits, disconnect/reconnect, reload, restart, and stale client edits. Daniel handles gameplay judgment during playtesting. The assistant triages and fixes implementation issues.
- Run targeted checks during phase work. Batch source changes before pushing. Run the full Minecraft build on `feature/custom-life` at integration points and verify the supported targets intended for release. [Phase 3 integration build](https://github.com/DanielSimonsen90/LifeSeries/actions/runs/52223219876) is historical evidence for its commit only.
- Update the umbrella PR with scope, phase checklists, tested commit, test evidence, known limitations, and playtest results. Confirm the release base and finish the umbrella PR after its gates pass.

## Handoff for the next assistant

Branch from the current `feature/custom-life` head. Start at the first open slice and read the approved rules and acceptance checks above. Inspect the current code, open phase PRs, and latest relevant CI results before writing changes. Use this file and the linked repository artifacts as the handoff so earlier chat is optional.

For each phase PR, record the starting commit, scope, changed gameplay rules if any, verification results with commit or run links, open decisions, and the next slice. Update this document when the plan or business decisions change. Leave unverified acceptance items open.
