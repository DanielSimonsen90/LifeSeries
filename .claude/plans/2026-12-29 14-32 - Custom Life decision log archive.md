> Verbatim copy of `docs/CUSTOM_LIFE_REFACTOR.md` from `origin/docs/custom-life-refactor-strategy` (commit db82769b), archived 2026-12-29. History only. Where it differs from the current roadmap, the roadmap wins. Keep until the last phase.

# Custom Life — Modular Twist Refactor Strategy

> **Status:** Phase 1 catalogue/strategy captured; Phase 2 compatibility analysis not started.
> **Repository:** DanielSimonsen90/LifeSeries
> **Target base:** `garden-superpowers`
> **Document purpose:** Durable source of truth for the planned refactor and Custom Life PR. Update decisions and checklists as work progresses. This document records **approved direction**, **proposals**, and **open questions** separately.

## Goal and non-negotiable invariants

Refactor the existing Life Series implementation so a **series is a preset of independently managed gameplay twists**. Introduce a new `custom` series with an executor-only GUI to choose twists and configure them. A twist is a complete, meaningful gameplay mechanic; its intrinsically dependent behaviors are settings, not artificial extra twists.

- A twist **must not need to know which named series is running**. Interact with shared capabilities/events (life progression, damage/death, session scheduling, rewards, abilities, etc.).
- Preserve the **observable gameplay, defaults, config semantics, event order, and lifecycle** of all existing series. The refactor alone must not rebalance or silently change existing presets.
- Preserve Garden Life event behavior, including session start/pause/resume/end, tailored superpowers, Boogeyman, finale and player join/death handling.
- Support **persistent twists independently** of Wild Life's rotating wildcard scheduler (e.g. Final Life with permanent Superpowers).
- A selected series preset composes twists and their defaults; `Custom Life` composes administrator-selected twists.
- No implementation or PR has been made at the time of writing this document. This documentation branch contains planning only.

## Phases and gates

1. **Discovery and definition — documented.** Audit season implementations, identify independently meaningful twists, settings and presets. Catalogue below is a working inventory; audit any unverified details before implementation.
2. **Compatibility and interaction rules — next.** Define mutually exclusive life systems, twist dependencies, overlapping hooks, activation priority, reward sources, lifecycle, conflict handling and UI validation. Record explicit decisions in this file. No code refactor until approved.
3. **Architecture and extraction.** Implement twist contract/registry/manager, capabilities/events, lifecycle, settings and season presets. Extract existing mechanics incrementally, with regression tests.
4. **Custom Life.** Add `custom` series, executor-only GUI with sections for existing series and selectable twists, configuration, persistence, validation and deterministic activation.
5. **Integration and PR.** Test original presets and custom combinations, supported Minecraft versions, pause/resume, join/rejoin, deaths, cleanup, season switching, Garden Life; open PR against `garden-superpowers`.

## Phase 1 approved architecture

- **Twist:** Independent mechanic with configuration, activation, event hooks, pause/resume, deactivation and cleanup.
- **Twist manager/registry:** Central ownership of activation, lifecycle, ticking, dependencies and duplicate prevention.
- **Season preset:** Data describing an existing series' enabled twists and exact existing defaults. Existing series are not bespoke mechanic containers after extraction.
- **Custom Life:** Executor-selected composition of twists; GUI groups choices by originating series but runtime mechanics are series-agnostic.
- **Rotating Wildcards:** A controller selecting temporary mechanics from a configurable eligible pool. The pool must support exclusions (e.g. no Hunger or Size Shifting); permanent and rotating mechanics use the same underlying implementation.
- **Settings versus twists:** Time-based kill rewards/death penalties belong to Time-Based Lives; soulmate sharing options belong to Soulmate Bond. Avoid meaningless standalone dependent toggles.
- **Trivia Bot:** One unified system, with enable toggle and independently configurable Wild Life and Nice Life spawn/behavior strategies, including both simultaneously. Preserve their existing behavioral differences.
- **GUI grouping:** Organize by gameplay function rather than rigid season-based categories. Use sections such as Life Systems, Social/Objectives, Alternate Gameplay, World/Environment, Trivia Bot, Wildcard Rotation and In-Between; individual twists may also be listed under their source season for discovery.

## Working twist inventory (Phase 1)

**Life Systems (Phase 2 correction):** Count-Based Lives (fixed or randomized starting lives, thresholds, gifting, death progression) and Time-Based Lives (Limited Life). Third Life, Last Life and Final Life are **not separate life engines**: their differences belong in preset configuration and composable twists. Life Gifting is provisionally a setting of a compatible life system; balance remains open.

**Social/Objectives:** Soulmate Bond (Double Life: pair assignment and optional shared damage/food/effects/inventory/lives, etc.), Boogeyman (shared twist with per-preset variants), Secret Society, Secret Tasks (Secret Life: assignment, guessing, pass/fail rewards), Nice/Naughty Voting (Nice Life).

**Alternate Gameplay:** Superpowers, Earned Abilities, Snails, Hunger, Size Shifting, Mob Swap, Time Dilation, Callback, Sponsor Games, Simple Traders (Simple Life's custom dirt-for-resources wandering traders). These are *not* grouped into separate 'Wild Life abilities' and 'Wild Life wildcards' domains.

**World/Environment:** Winter Progression, Red Winter (Nice Life).

**Trivia Bot:** Unified twist with Wild Life and/or Nice Life spawning strategies, difficulty/questions, loot, possible ability trials. Do not duplicate the Trivia Bot under Winter Trivia.

**Wildcard Rotation:** Independent controller, configurable pool and activation timing; never activate a duplicate instance of an already permanent twist.

**The In-Between:** Final Life death-realm transitions, chat isolation, windows and progression. Relationship to ability acquisition is configurable rather than hardcoded to series name.

**Cross-cutting configuration:** Life Gifting, advanced Boogeyman deaths and task-specific reward behavior are settings until shown to be independently meaningful.

**Known implementation notes:** Third Life and Last Life classes are thin wrappers around shared infrastructure. Past Life has six default lives and a session-start executor choice when Boogeyman and Secret Society are both enabled. Real Life inherits Third Life. Simple Life inherits Third Life and adds custom wandering traders. The Wild Life enum includes SIZE_SHIFTING, HUNGER, SNAILS, TIME_DILATION, TRIVIA, MOB_SWAP, SUPERPOWERS, CALLBACK, EMPTY and SPONSOR_GAMES; `EMPTY` is a no-op slot and `NULL` is a sentinel, not selectable gameplay twists. Verify each system's actual behavior before extraction.

## Abilities: design discussion and unresolved decisions

The user wants players to **try abilities before committing to a permanent choice** in the In-Between. Proposed alternative reward sources: a small configurable chance from Trivia Bot rewards and Secret Task submissions, with temporary access instead of permanent accumulation.

**Proposed model (not yet approved as implementation):**
- **Trial:** Temporary grant, immediately usable; expires and does not imply permanent ownership.
- **Owned:** Permanently unlocked according to the active progression rules.
- **Equipped:** Currently active/usable. Ownership and equipped status are separate dimensions; a trial may be temporarily usable without ownership.
- Consider a configurable equipped ability limit for longer games, ability swapping and whether existing heart costs persist. Do **not** assume an owned/equipped loadout is approved; it was suggested and needs compatibility/UX decisions.
- **Inventory UI feasibility to investigate:** Show ability icon/name/status/trial countdown near Minecraft's inventory potion effects display. Options: actual custom MobEffects (native effect UI but tight coupling) versus a custom client overlay (preferred proposal for control over trials, owned/equipped and tooltips). Check supported Minecraft versions, mod-loader APIs, and current client GUI before choosing.
- Important: The In-Between's existing ability acquisition must remain unchanged in its original Final Life preset unless explicitly approved otherwise.

## Phase 2 decisions and proposed Soulmate + In-Between integration

**Agreed:** Soulmate Bond adapts to the selected Life System. Linked deaths are **one logical death with linked consequences**, avoiding duplicate penalties. The life-system design uses Count-Based and Time-Based progression; Final Life is count-based with additional rules. Ability access has two dimensions: grant = Trial or Owned, and equipment = Equipped or Unequipped; equipment is not a third exclusive grant state.

**Requested integration, detailed behavior proposed for approval:** With Soulmate Bond + In-Between active, both partners enter the same death-realm experience, agree on one ability, and both unlock it; each partner consumes one normal unlock, not two. The Final Life Summon ability is separate: it revives/links a waiting player without granting them the summoner's abilities. Reuse shared player-linking infrastructure, not competing bond systems. Resolve disagreements, disconnections, duplicate ability ownership, costs, and realm transitions before coding. Keep original Final Life and Double Life presets unchanged.

**Code verified:** `FinalLifeLivesManager` extends `LivesManager`, provides additional team colors and special Boogeyman handling. `SummonAbility` synchronizes health/lives/deaths and summons a waiting player, but does not grant their summoner's abilities.


## Phase 2 — Soulmate ability sharing (user-approved classification)

When **Soulmate Bond + In-Between** are enabled, the chosen ability's **sharing mode is configured per ability**, not derived from its tier. These modes describe whether the soulmate pair shares the ability or each partner receives independent use. Specific cooldown/resource synchronization and heart-cost application still require detailed compatibility design. This classification does not change original Final Life presets.

| Tier | Shared between soulmates | Individual |
|---|---|---|
| Green | Blast Resistance, Extra Reach, Feather Falling, Fire Resistance, Haste, Knockback Resistance, More Drops, Projectile Protection, Resistance, Saturation, Smaller, Speed | None |
| Yellow | Second Wind, Shield Bash | Air Jump, Dash, Health Vision |
| Red | Snail Protect | Grappling Crossbow, Summon, Throw Axes, Throw Swords, Trident |
| Dark Red | Ground Pound, Invisibility, Parry, Ride Ravager, Smoke Screen, Summon Vexes, Throw End Crystals | None |

**Green:** All abilities shared; none has an activation cooldown. **Summon:** The user classifies it as individual; its eligibility with an existing Soulmate Bond still needs a specific rule to avoid contradictory links. Do not silently exclude it without agreement.

**Open design details:** For shared active abilities, define whether activation triggers for both players, whether a single cooldown/charge pool applies, and how range/targeting/ownership works. For passive shared abilities, define effect application and duplication prevention. For individual abilities, define how both partners select and whether both unlock independently. Resolve heart-cost semantics and partner disconnect/death cases.

## Phase 2 questions — OPEN, do not implement assumptions

1. Confirm exactly one active progression engine (Count-Based or Time-Based), whether zero is ever permitted, and how life-color thresholds map to presets.
2. Which twist pairs conflict or adapt: soulmate/shared damage, timer, Boogeyman, Secret Society, tasks, winter, size and abilities?
3. Life Gifting: supported systems, restrictions, pricing/balance and whether disabled outside Last Life by default.
4. Unified Trivia Bot: spawn scheduling, coexistence of Wild/Nice strategies, duplication control, reward tables and ability trial odds.
5. Wildcard Rotation: pool restrictions, permanent twist exclusion, overlapping activation, duration, removal/cleanup, pause/resume, persistence and restart.
6. Ability trials: reward eligibility, duration, availability, max simultaneous trials, death/logout/season change behavior, UX and kit/loadout rules.
7. Earned Abilities: In-Between dependency, alternative acquisition, ownership/equipment, respec/replacement, heart costs, long-season power scaling.
8. Existing preset parity: enumerate exact config defaults, event ordering, player states and edge cases for every season; no unintended changes.
9. Client compatibility: custom GUI availability for executor, behavior without client handshake, network protocol and Minecraft version constraints.

## Proposed acceptance criteria (to refine in Phase 2)

- Every existing series runs with its original gameplay and default settings after refactor.
- A series preset is defined by twist composition, not by runtime series-name checks inside twist mechanics.
- Custom Life executor GUI can enable/configure twists, save/reload and validate incompatibilities.
- Wildcard rotation chooses only the configured eligible pool, respects permanent twists and cleans up on expiry.
- Unified Trivia Bot supports Wild, Nice and combined spawn modes without double-awarding or duplicate entities.
- Correct lifecycle on session start/end/pause/resume, player join/death/disconnect, world reload and season switching.
- Garden Life's existing behavior is regression-tested.
- New ability trial/ownership/equipment and inventory display features are implemented **only after explicit Phase 2 approval**.

## PR scope and process

Target `garden-superpowers`. Keep documentation current, commit implementation in reviewable logical stages, test presets after each extraction and avoid unrelated balancing changes. If a desired new Custom Life behavior conflicts with an existing preset, preserve the original preset and make the new behavior opt-in. Track deviations, open questions and decisions here so context survives across conversations.

## Decision log

- **Approved:** Refactor all existing series into presets of independent twists; add executor-only Custom Life composition GUI.
- **Approved:** Twist mechanics are series-agnostic; dependent mechanics are settings.
- **Approved:** Independent permanent wildcards plus configurable rotation pool; avoid duplicate instances.
- **Approved:** Unified Trivia Bot with Wild/Nice/both spawn modes.
- **Approved:** Preserve original series behavior and Garden Life event.
- **Approved direction:** Ability trials from possible Trivia Bot/Secret Task rewards are valuable for evaluating abilities before permanent selection.
- **Proposed, not finalized:** Owned versus equipped loadouts, caps, replacement, trial percentages/durations, custom inventory overlay.
- **Pending:** All Phase 2 compatibility and balancing rules.

## Phase 2 — Objective activation (APPROVED 2026-12-27)

- Custom Life's objective activation policy is **configurable**: Exclusive, Combined, or Executor Choice. The chosen policy controls Boogeyman and Secret Society session objectives.
- **Secret Tasks runs independently** of that policy; enabling it does not require selection and does not exclude other objectives.
- Preserve Past Life's existing executor-choice behavior and other presets' current defaults. Final Life's specialized Boogeyman behavior is a configuration of the single Boogeyman capability, not a second concurrent Boogeyman manager.
- Each player death must be processed as one logical event. Distinct outcomes (e.g. Boogeyman completion and Secret Life health reward) may both apply; duplicate penalties may not.
- **Still open:** exact handling of a Boogeyman and Secret Society target on the same player, target selection precedence, pause/resume and executor disconnect while choosing, and life-linked kill credit.

## Phase 2 — Wildcard rotation compatibility (RESEARCHED; proposals pending approval)

**Verified in `WildcardManager`, `Wildcard`, `WildLife`:** wildcard manager checks `currentSeason instanceof WildLife`; random selection draws from `Wildcards.getWildcards()` minus `EMPTY`; session end deactivates and clears all active wildcards and resets all Superpowers; finale forces `CALLBACK`; delayed activation uses scheduled tasks. `WildLife` dispatches many superpower events directly from season handlers. These are refactor dependencies, not safe to treat as configuration-only changes.

**Proposed three modes for eligible twists:** Disabled, Persistent, Rotating. The rotating pool contains only explicitly configured rotating twists; persistent active twists cannot also be selected. Session end cleans up rotating instances, while persistent twists obey their own lifecycle. Wild Life preset retains legacy behavior (including finale Callback). Delayed callbacks must validate session/activation generation before acting; all event dispatch must be independent of season identity. Distinguish pause from deactivation; avoid reset of permanent player power state when a rotating wildcard ends.

**Open decisions:** Should Custom Life rotate one wildcard per session (legacy), multiple simultaneously, or use a configurable count? Should rotation avoid repeats across consecutive sessions, and what happens when the eligible pool is empty? Should persistent twists continue during session pauses or only remain assigned? Does Callback select from the same eligible pool or require its own blacklist/eligibility logic? These must be settled before implementation.

## Phase 2 — Rotation policy (APPROVED 2026-12-27)

- **Simultaneous rotating twists:** configurable maximum, constrained by eligible pool and compatibility; do not activate the same twist twice concurrently.
- **Consecutive sessions:** repeats are allowed; no forced anti-repeat selection.
- **Empty eligible rotating pool:** block session start with an actionable executor-facing validation error when rotation is enabled. Do not silently skip. If rotation itself is disabled, an empty pool is valid.
- Preserve the original Wild Life preset's existing selection/session behavior; apply the new rules to Custom Life configuration.

## Phase 2 — Trivia Bot compatibility (RESEARCHED; proposals pending approval)

**Verified:** `TriviaWildcard` schedules per-player Wild Life bot spawns and maintains active bot queues/maps; `NiceLifeTriviaManager` runs nighttime/bed-related encounters with its own question/bot state; `InBetweenTriviaManager` manages Final Life's death-realm encounters, including per-player instances and exit blocking. All use the Trivia Bot entity but have distinct lifecycle and reward behavior.

**Proposed:** One Trivia Bot capability with encounter strategies **Scheduled (Wild Life)**, **Nighttime (Nice Life)**, and **In-Between (Final Life)**. Strategies share entity/question infrastructure but preserve distinct spawning, rewards, question packs, effects, and lifecycle. In-Between encounters require the In-Between twist and should not be cancelled by ordinary wildcard rotation. Scheduled and Nighttime may both be enabled if overlapping encounter policies are defined. Preserve each existing preset's current behavior.

**Open:** simultaneous strategy collisions (one bot per player vs multiple); reward stacking/priority; whether a player can be targeted while already in the In-Between; session pause and deactivation cleanup; which strategies can grant temporary ability trials and how those rewards interact with ownership/equipment; behavior when an encounter is mid-answer at session end.

## Phase 2 — Trivia Bot encounter policy (APPROVED 2026-12-27)

- **Collision:** one active Trivia Bot encounter per player; if another encounter strategy targets that player, **queue the second encounter**. Queue entries retain their originating strategy and context.
- **Rewards:** **strategy-specific** rewards, preserving Wild Life, Nice Life, and Final Life differences. No automatic combined reward pool.
- **Session ending mid-question:** allow the active encounter to **finish before cleanup**; do not abruptly cancel an active question. Block new ordinary-session encounters after session end, while draining already-active encounters. Handle death-realm encounters according to their own lifecycle.
- Preserve legacy preset behavior where compatibility demands; implementation details for queued encounter expiration, disconnects, and session boundaries remain open.

## Phase 2 — Environment compatibility (APPROVED 2026-12-27)

- **Winter Progression clock:** session elapsed time. Progression stops when the session is paused or inactive. Preserve Nice Life preset's existing behavior as an explicit legacy configuration/compatibility requirement; do not silently change its current clock behavior.
- **Conflicting world settings:** block incompatible twist combinations during configuration validation and session-start validation, with actionable executor-facing explanations. Do **not** silently resolve conflicting settings by priority/last-writer-wins.
- Nonconflicting environment effects may coexist (e.g. snow progression with a distinct visual effect), but a compatibility matrix must identify world-time, daylight-cycle, weather, dimension, fog/sky/cloud, and sleep-control ownership. Restoring settings on deactivation must not clobber settings still owned by another active twist.
- **Still open:** specific incompatible pairs, dynamic conflict detection when abilities/wildcards activate, and whether mid-session config changes are deferred or rejected.

## Phase 2 — Twist lifecycle (RESEARCHED; proposals pending approval)

**Verified:** `Session` has NOT_STARTED, STARTED, PAUSED and FINISHED; it invokes `currentSeason.tickSessionOn` only when started, but season/twist `tick` and scheduled tasks can still run outside that callback. `Season` handles reload and session lifecycle centrally. This is a risk for mechanics continuing through pauses and callbacks firing after session end.

**Proposed:** separate twist enabled/active state from session running/paused state and per-player persistent assignments. Persistent twists keep assignments across sessions; gameplay effects and cooldown progression should pause with the session unless an explicit mechanic-specific policy says otherwise. Rotating twists are deactivated at session end; pausing never performs cleanup. Delayed actions carry session/activation tokens and validate them before execution. Reload distinguishes safe live configuration changes from changes requiring next-session activation; preserve original preset behavior.

**Open:** whether all gameplay effects (including active summons, damage immunity and temporary buffs) freeze on pause; what persistent powers may do outside sessions; treatment of in-flight Trivia Bot encounters; disconnect and restart persistence; ordering of cleanup when multiple twists own the same resource.

## Phase 2 — Twist lifecycle policy (APPROVED 2026-12-27)

- **Pause:** freeze gameplay timers, cooldowns and active effects, preserving their remaining durations and state for resume. Pause is not deactivation or cleanup. Apply to twist-owned effects without unintentionally stripping unrelated vanilla effects.
- **Persistent powers outside sessions:** assignments remain saved, but abilities cannot be used while the session is not running. Resume re-enables eligible assignments without re-rolling.
- **Mid-session configuration reload:** apply changes classified as safe immediately; defer structural changes until a safe session boundary. Show executor what applied vs what is pending; validate dependencies/conflicts before activation.
- Preserve existing season preset behavior. Explicitly track scheduled tasks and session generation to prevent delayed callbacks after stop/reload. Further implementation details remain open for active entities, player disconnect, server restart and safe-change classification.

## Phase 2 — Player state and persistence (RESEARCHED; proposals pending approval)

**Verified:** Final Life `AbilityManager` saves/loads owned abilities via `AbilityStorage` and handles join/disconnect; Double Life persists soulmate UUID pairings separately and supports substitute players; Wild Life `SuperpowersWildcard` holds active player powers in a static in-memory map and resets them on wildcard deactivation.

**Proposed:** distinguish durable player grants/equipment, soulmate links and persistent superpower assignments from runtime effect/entity state and session-scoped objectives/encounters. Persistent twist assignments must survive disconnect and server restart. Trial grants need an explicit expiry clock consistent with the approved session pause policy. Temporary summoned entities require a safe resume/recreate-or-cleanup policy; avoid blindly serializing entities. Never generate duplicate soulmate links, grant rewards twice, or reroll permanent assignments on reconnect.

**Open decisions:** temporary trial expiry across server downtime; whether active temporary summons resume after restart or clean up; recovery of queued/active Trivia encounters after restart; offline linked-partner death processing and reconnection; safe migration of existing Final Life ability storage and Wild Life preset semantics.

## Phase 2 — Persistence and restart recovery (APPROVED 2026-12-27)

- **Trial expiration:** advance only with active session time. Pauses, inactive sessions, disconnects and server downtime must not consume trial duration. Track remaining session duration durably; do not use wall-clock expiration as the source of truth.
- **Temporary summons after restart:** safely clean up orphaned summons and temporary entities; preserve durable power assignments and remaining cooldowns. Do not silently restore summons. Ensure cleanup does not remove legitimate unrelated entities.
- **Interrupted Trivia Bot encounters after restart:** restore or safely retry unfinished encounters, retaining originating strategy and queue ordering, with idempotent answer/reward processing so rewards cannot be granted twice. Recovery must avoid duplicate bots, duplicate questions with duplicate rewards, and permanent encounter locks.
- Preserve existing preset behavior and migrate legacy storage safely. Specific implementation details of offline soulmate effects and encounter recovery are still open.

## Phase 2 — Death event and kill-credit compatibility (RESEARCHED; proposals pending approval)

**Verified:** Base `Season.onPlayerDeath` determines player kill credit from damage source or `getKillCredit`, explicitly excludes `DoubleLife.SOULMATE_DAMAGE`, invokes `onPlayerKilledByPlayer` or natural death, and applies life changes. `Season.onPlayerKilledByPlayer` can award Boogeyman cure or ordinary kill-life gain. `FinalLife.onPlayerPreDeath` delegates to special Final Life Boogeyman pre-death handling; `FinalLife.onPlayerDeath` processes Summon, Snail Protect, In-Between, base death and final death in a specific order. `SecretLife` awards kill health via both player-kill and claimed-kill hooks. These pathways need event normalization and deduplication before composing twists.

**Proposed:** introduce one canonical death event ID with original victim, attributed killer, cause, linked-death origin, session, and logical outcome. Resolve prevention/guards before committing death; process actual life/time penalty once; apply soulmate linked consequences without creating a second rewardable kill; distribute independently valid objective/ability rewards exactly once per logical event. Keep claimed kills distinct from observed kills but dedupe claims against already rewarded events. Preserve preset-specific pre-death semantics and In-Between transitions. All callbacks should be idempotent and ordered; distinguish attempted lethal damage from a completed death.

**Open:** whether linked soulmate deaths count as one or two task/Boogeyman kill credits; attribution for reflected damage, summons, environment and offline partners; whether one kill may satisfy multiple distinct objectives; priority of Final Life Boogeyman pre-death, Second Wind and Life Link emergency guards; whether prevented deaths trigger any kill rewards.

## Phase 2 — Death event and kill-credit policy (APPROVED 2026-12-27)

- **Linked soulmate deaths:** award **one credited kill** for the original victim; partner death is a linked consequence, not another rewardable kill. Apply shared life/time penalties once per logical death according to the active life system.
- **Multiple objectives:** one legitimate kill may progress **multiple distinct eligible objectives** (e.g. Boogeyman and Secret Tasks). Each objective can process a logical kill only once, and the same reward/penalty cannot be duplicated by parallel callbacks or claim-kill paths.
- Resolve lethal-prevention effects before declaring a death and awarding kill credit; preserve existing preset-specific behavior. Detailed priority among competing guards and attribution for indirect kills remain open.

## Phase 2 — Lethal prevention and guard ordering (RESEARCHED; proposals pending approval)

**Verified:** `SecondWindAbility.preventHealthLoss` intercepts low-health damage and heals on a cooldown; `LifeLink` has `preventFatal` for Last Heart and a separate emergency health redistribution guard; `FinalLifeBoogeymanManager.onPlayerPreDeath` cancels a death and manually applies Boogeyman-specific consequences. The latter is not equivalent to a generic survival ability. Multiple independent handlers may otherwise consume cooldowns or cause duplicate death processing.

**Proposed:** one damage/death resolution transaction with separate categories: (1) pre-damage modifications, (2) survival/guard abilities with deterministic priority, (3) special rule-based death conversions (Final Life Boogeyman), (4) canonical completed death and consequences. Stop at the first successful death-prevention handler; only it consumes resources. No kill credit for a genuinely prevented death; special Boogeyman conversion requires an explicit synthetic outcome type rather than being mistaken for a saved life. Preserve existing presets and individual ability semantics.

**Open:** priority among multiple available survival abilities, whether players can customize it, and how shared soulmate Second Wind interacts with Life Link/Last Heart; specific Final Life Boogeyman conversion and attribution when a guard triggers.

## Phase 2 — Survival ability priority (APPROVED 2026-12-27)

- When multiple survival/death-prevention abilities are eligible, evaluate them in a **fixed mod-defined priority order**; neither player nor executor can reorder it.
- The first successful prevention consumes its own resources/cooldown; other guards remain unspent. Shared soulmate abilities must honor their shared cooldown and avoid double triggering.
- **The exact fixed ordering remains to be determined** after compatibility review. Do not treat the previously proposed pipeline category ordering as an approved exact ability precedence. Preserve existing presets' semantics.

## Phase 2 — Global tick-speed and timing conflicts (RESEARCHED; proposals pending approval)

**Verified:** `WildcardManager.tick` advances wildcard soft ticks and calls `SuperpowersWildcard.onTick` regardless of the `tickSessionOn` path. It also decrements `TimeControl.changedSpeedFor` and resets `TimeDilation` world speed to 20 when the Time Dilation wildcard is inactive and no Time Control override remains. `LifeLink` uses `SuperpowerCooldownService.now()` and deadline-based cooldowns; `SecondWindAbility` decrements integer cooldown ticks. These disparate clocks require coordination to satisfy approved pause and active-session-time rules.

**Proposed:** introduce a session-aware monotonic clock for gameplay durations, plus a dedicated global tick-speed owner. Reject combinations that independently own the same world tick-speed setting, per the approved incompatible-combinations policy. Inactive/paused sessions must not consume power cooldowns or trial durations. Treat the world-speed 20 reset as restoration of an owned override, not unconditional rewriting of external settings. Retain legacy preset semantics unless a change is separately approved.

**Open:** whether Time Dilation and Time Control power may coexist with explicit shared coordination or must be blocked; which clock controls cooldowns under slow/fast tick rates; whether a player can be granted a power whose global effect conflicts with an already-active twist; precedence when a dynamically activated power would violate configuration validation.

## Phase 2 — Tick-speed coordination (APPROVED 2026-12-27)

- **Time Control and Time Dilation may coexist** under an explicit shared tick-speed controller. While Time Control is active, it temporarily overrides Time Dilation; on Time Control expiration/deactivation, restore the current Time Dilation target, not a hardcoded 20 TPS.
- This is an explicitly coordinated exception to the general rule that incompatible world-setting combinations are blocked. No independent last-writer-wins mutation of world tick speed.
- Session pause freezes Time Control duration and other gameplay timers; reactivation/restoration must preserve session-aware remaining time. Cleanup on session end/restart must restore the correct base tick speed and avoid stale overrides. Preserve existing Wild Life behavior.
- Still open: exact behavior when Time Dilation changes while Time Control is active; treatment of multiple Time Control users and conflict arbitration; cooldown clock semantics under variable TPS.

## Phase 2 — Tick-speed implementation details (RESEARCHED; proposals pending approval)

**Verified:** `TimeDilation.tickSessionOn` computes a target tick rate from session progression and writes directly via `setWorldSpeed`. Its activation/deactivation also schedules gradual writes and deactivation resets to 20 TPS. `TimeControl.activate` captures the previous tick speed, increments static `changedSpeedFor`, schedules a ramp to 4 TPS, then schedules a ramp back to the captured speed. These delayed writes can overwrite a newer Time Dilation target or another player's override. `SuperpowerCooldownService` already uses a server-tick logical clock and supports a `frozen` argument, but initializes/reset its tick counter per server; persistent remaining cooldowns require separate storage/reconstruction.

**Proposed:** tick-speed coordinator owns all writes, stores the live Time Dilation baseline and an override lease; on override expiry restore the *latest* baseline, not the captured speed. Every ramp callback checks its activation generation. Session-aware remaining cooldowns are saved as durations and reconstructed after restart. Multiple simultaneous Time Control activations need a deterministic arbitration policy; don't infer one from the prior coexistence approval.

**Open:** multiple Time Control users: refresh/extend one override, queue overrides, or block concurrent activation; how active Time Control override should respond when Time Dilation's baseline changes; whether the shared gameplay clock should represent actual ticks or fixed elapsed session time when TPS varies.

## Phase 2 — Concurrent Time Control activations (APPROVED 2026-12-27)

- When another player activates Time Control during an existing Time Control override, **extend the active override without stacking slowdown**. Both activations are valid and use the same shared tick-speed target; do not start parallel ramps or compound the speed multiplier.
- The shared coordinator maintains a single active override and restores the **latest** Time Dilation baseline when it finally expires. Session pause freezes remaining override time; stale delayed tasks cannot overwrite newer state.
- **Duration extension formula remains open:** additive remaining duration vs. resetting/maximum-of-deadlines; do not assume one without approval. Also open: how concurrent activations consume cooldowns and whether a maximum cumulative duration is needed.

## Phase 2 — Callback and rotation pool compatibility (RESEARCHED; proposals pending approval)

**Verified:** `Callback.getRandomInactiveWildcard` uses global inactive wildcards minus Callback/Empty/blacklist, not the configured Custom Life rotation pool; `activateAllWildcards` similarly activates every global inactive wildcard except Callback/blacklist. `Callback.deactivateAllWildcards` deactivates every active wildcard except itself and clears the entire manager map. `Callback.tick` uses session passed time but is called via wildcard `tick`, including during pauses. Finale's approach phase explicitly deactivates Time Dilation. `WildcardManager.onSessionEnd` deactivates Callback and remaining wildcards and globally resets Superpowers.

**Proposed:** Callback is an orchestrator of eligible *rotating* twists, not a license to activate excluded twists or deactivate independent persistent twists. It must use the configured rotation pool for all random and all-wildcards phases, with unique twist instances, the configured simultaneous maximum, and session-pause-aware scheduling. Wild Life legacy preset retains its existing default pool, blacklist, finale special handling and titles. Cleanup must be scoped to Callback-owned activations; no global clearing of persistent Superpowers.

**Open:** whether Callback's final all-wildcards phase may temporarily exceed the configured simultaneous maximum; whether Callback should be eligible in ordinary rotation or only an explicitly scheduled finale twist; whether its 'all wildcards' phase includes only rotation-eligible twists or also persistent ones (without duplicating/owning them). Proposed default: rotation pool only, persistent twists remain independently active.

## Phase 2 — Callback finale rotation limit (APPROVED 2026-12-27)

- Callback's final all-wildcards phase **must respect the configured maximum simultaneous rotating twists**, even during the finale. Do not temporarily exceed the limit.
- Callback can select/activate only configured eligible rotating twists; excluded twists stay excluded. Persistent twists remain independently active, are not duplicated by Callback and are never deactivated by its cleanup.
- Preserve the existing Wild Life finale through the legacy preset's configured defaults and compatibility behavior. Exact selection/replacement policy when more eligible twists exist than available finale slots remains open.

## Phase 2 — Callback finale slot selection (RESEARCHED; proposals pending approval)

**Verified:** `Callback.activateAllWildcards` currently inserts every inactive global wildcard except Callback/blacklisted entries and schedules activation; `getRandomInactiveWildcard` uses global inactive wildcards, while `getRandomActiveWildcard` excludes the last activated wildcard when alternatives exist. `getTargetActiveWildcardCount` ramps 1 to 4, independent of any Custom Life cap. Existing finale deactivation and titles are scheduled separately.

**Proposed:** enforce the configured maximum as an invariant across regular Callback rotations and finale. At the all-wildcards transition, keep already-active eligible rotating twists in their slots, then randomly fill only free slots from the configured eligible inactive pool. If full, do not replace active twists just to stage the finale; if the pool is smaller than the cap, activate all available and leave unused slots empty. Persistent twists are not counted against the *rotating* cap, and Callback cannot own/deactivate them. Explicit preset configuration must preserve legacy Wild Life finale results where compatible with approved cap semantics.

**Open:** whether finale should keep currently active eligible twists and fill spare slots (recommended), or reroll a fresh set up to the cap; whether Callback should support explicit priority/weights for finale choices. No gameplay code changed.

## Phase 2 — Callback finale slot selection (APPROVED 2026-12-27)

- At the Callback all-wildcards finale transition, **reroll the complete set of rotating twists**, selecting up to the configured maximum simultaneous rotating twists from the explicitly eligible rotation pool. Existing rotating activations are deactivated/replaced as part of this transition; no guaranteed carry-over.
- Excluded twists are never candidates. Persistent twists are not candidates, do not consume rotating slots, and remain untouched by the reroll or subsequent Callback cleanup.
- If fewer eligible distinct rotating twists exist than the maximum, activate only the available distinct twists; never duplicate an active twist. Preserve existing Wild Life preset gameplay via explicit legacy compatibility where necessary.
- Open: whether reroll may immediately reselect a twist that was active just before the transition (not yet specified); whether eligible twist incompatibilities require reroll retries/validation.

## Phase 2 — Callback reroll eligibility and conflicts (RESEARCHED; proposals pending approval)

**Verified:** `Callback.getRandomInactiveWildcard` selects from inactive globally available wildcard types, with no cross-twist conflict filtering; `activateAllWildcards` directly inserts and schedules all inactive eligible entries; `deactivateAllWildcards` clears the global map. No transaction or compatibility validation exists around the selection. A modular finale reroll must not partially deactivate/reassign a set and then fail on an incompatible selection.

**Proposed:** construct and validate a full candidate finale set against persistent twists, other selected rotating twists, active world-setting owners and dependencies *before* committing the transition. On invalid combinations, retry candidates from the configured pool; if no valid set fills the cap, activate the largest valid subset and report the constraint to the executor. The cap is a maximum, not a guarantee of filling every slot. Apply deactivation/activation transactionally with scoped cleanup and generation-checked delayed callbacks.

**Open:** whether finale may reselect twists that were active immediately before reroll (recommended yes, consistent with previously approved no forced anti-repeat across sessions), and whether failure to fill all slots due to conflicts should proceed with a smaller valid set or block finale transition. These are separate from the already-approved session-start validation of an empty eligible pool.

## Phase 2 — Callback reroll repeats and conflict fallback (APPROVED 2026-12-27)

- **Immediate repeats allowed:** a finale reroll may reselect twists that were active immediately before it. Every configured eligible rotating twist remains a candidate; no mandatory anti-repeat bias.
- **Conflict fallback:** validate the entire proposed selection against active persistent twists, other rotating selections, dependencies and world-setting ownership before changing live state. If conflicts prevent filling all finale slots, proceed with the **largest compatible subset** up to the configured cap and report which constraints prevented full selection to the executor.
- Never activate excluded twists or remove persistent twists. No duplicate simultaneous twist instances. The reroll must not leave partially applied state; generation-check delayed callbacks.
- **Open:** deterministic tie-breaking between equally large compatible subsets, handling zero compatible twists, and whether the same compatibility fallback applies to ordinary (non-finale) rotation.

## Phase 2 — Rotation runtime activation and zero-compatible candidates (RESEARCHED; proposals pending approval)

**Verified:** `Wildcard.activate()` and `Wildcard.deactivate()` immediately return unless `WildcardManager.getSeason()` returns a `WildLife` instance. That method returns null whenever `currentSeason` is not `WildLife`. Consequently simply reusing existing wildcard instances in Custom Life would silently fail to set their active state, log activation, or trigger transcript/datapack integration. `Wildcards.getInactiveWildcards()` is a global enum subtraction, not a configured eligible or compatibility-filtered pool; it also includes `EMPTY` and `CALLBACK` unless callers filter them.

**Proposed architecture:** migrate wildcard activation to a season-independent twist lifecycle/capability context; preserve logging, transcript and datapack events without requiring `instanceof WildLife`. Use a validated, configuration-scoped candidate set, explicit ownership (persistent/rotating/Callback), and atomic activation/deactivation. Never silently treat failed activation as active. The legacy Wild Life preset must continue to work identically.

**Open:** for ordinary rotation, should compatibility conflicts skip to a compatible candidate and leave a slot unfilled if none exists (recommended), or block the rotation until executor intervention? If a finale reroll finds zero compatible candidates, should it proceed with zero rotating twists and report it, or stop finale transition? The approved 'largest compatible subset' policy suggests zero may be valid but does not explicitly settle it.

## Phase 2 — No compatible rotation candidates (APPROVED 2026-12-27)

- When the configured eligible rotation pool is nonempty but **no twist can currently activate compatibly**, **block rotation** until the executor resolves the conflict. Do not silently skip, auto-retry at the next rotation opportunity, or activate an incompatible twist.
- Apply this rule to ordinary rotations and finale rerolls that yield zero compatible rotating twists. The finale rotation transition is blocked pending executor intervention; do not partially change the active twist set.
- A finale with a nonzero but smaller-than-cap compatible subset still proceeds under the previously approved largest-compatible-subset policy, reporting unfilled slots and constraints.
- This is distinct from the existing approved rule: an entirely empty configured rotation pool blocks session start. Executor must receive actionable conflict diagnostics and can resolve them via a validated safe reload or other supported configuration action.
- Open: whether blocked rotation pauses only the rotation controller or also pauses the overall gameplay session; behavior of session time and delayed callbacks while blocked.

## Phase 2 — Blocked rotation versus session pause (RESEARCHED; proposals pending approval)

**Verified:** `Session.tick` dispatches `currentSeason.tickSessionOn` only when session status is STARTED; the PAUSED state is a separate lifecycle state. `Callback.tick` currently runs through the wildcard `tick` dispatch rather than the session-only hook, and bases rotation on `currentSession.getPassedTime()`. A rotation-blocked state cannot be represented safely as an ordinary pause without affecting all twists, player cooldowns, trials and session duration.

**Proposed:** introduce a distinct `RotationStatus.BLOCKED_CONFLICT` scoped to the rotation controller. Keep the main session running, preserve the current valid active twist set, freeze the blocked rotation transition and its scheduling deadline, and surface actionable executor diagnostics. When the executor resolves the conflict, validate again and resume the pending rotation without consuming missed rotations or reactivating stale scheduled callbacks. A normal session pause must still freeze everything under the approved lifecycle policy.

**Open:** should blocked rotation pause only rotation (recommended) or pause the whole gameplay session? Should existing active rotating twists continue running while blocked (recommended), or be suspended? Define recovery if executor never resolves the block before session end.

## Phase 2 — Blocked rotation scope (APPROVED 2026-12-27)

- A compatibility conflict that prevents rotation **blocks only the rotation controller**, not the gameplay session. The session remains STARTED and its ordinary clocks, objectives and unrelated twists continue.
- Existing valid active rotating twists remain active while the pending rotation transition waits for executor intervention. Do not clear, deactivate or suspend them just because the next selection is blocked.
- The blocked transition must not repeatedly execute or accumulate missed rotations; it resumes only after an executor resolves the conflict and the new selection passes validation. A normal explicit session pause still freezes all relevant timers under the previously approved lifecycle rules.
- If the session ends while rotation is blocked, discard the pending transition and perform ordinary scoped session cleanup. No stale callback may activate a twist after the session ends.
- Open: whether an executor's safe configuration reload should automatically retry a blocked rotation or require a separate explicit resume command; and how to communicate unresolved conflicts at session end.

## Phase 2 — Executor recovery of blocked rotations (RESEARCHED; proposals pending approval)

**Verified:** `Season.reload()` reloads managers, player state, scoreboard, datapacks and command trees, and invokes `currentSession.checkTickFreeze()`. `Session.changeStatus` broadcasts status changes to season/datapacks and `checkTickFreeze`; `Session.sessionPause` changes the whole session status. Neither mechanism currently models rotation-only blocking or resuming a pending twist transition. A new blocked-rotation state must therefore be owned by the rotation controller rather than mapped onto session PAUSED.

**Proposed:** after an executor performs a safe configuration reload, revalidate the pending rotation against the newly applied effective configuration; if now compatible, automatically resume that *one pending transition* atomically, without restarting the session or catching up missed rotations. If still incompatible, remain blocked and report remaining constraints. Changes deferred until session boundary must not be used to unblock the active rotation. A separate executor retry/resume command could be optional, but should not be required for a successful safe reload.

**Open for approval:** automatic retry after safe reload vs explicit executor resume command; how to handle a reload that removes the currently active rotating twist while a transition is blocked; whether the executor can cancel the pending transition without ending the session.

## Phase 2 — Blocked rotation recovery after safe reload (APPROVED 2026-12-27)

- When the executor performs a **safe configuration reload**, automatically revalidate the **one pending blocked rotation** against the effective, immediately applied configuration. If validation succeeds, atomically resume that pending transition; no separate executor resume command is required.
- If validation still fails, keep rotation blocked and report the remaining actionable constraints. Changes deferred to a future session boundary cannot unblock the current transition.
- Do not restart or pause the gameplay session, replay missed rotations, reset unrelated active twists, or run stale delayed callbacks. Pending transitions must be idempotent and generation-scoped.
- Open: behavior when safe reload removes or changes an already-active rotating twist while a transition is blocked; whether the executor may explicitly cancel a blocked transition.

## Phase 2 — Safe reload while rotation is blocked: active twist ownership (RESEARCHED; proposals pending approval)

**Verified:** current `WildcardManager` uses one global `activeWildcards` map and `onSessionEnd()` deactivates/clears it and calls `SuperpowersWildcard.resetAllSuperpowers()`; `activateWildcards()` schedules delayed activation callbacks. There is no ownership distinction between persistent, rotating, and Callback-managed activations. Current `Season.reload()` reloads shared managers and settings but does not transactionally reconcile twist instances.

**Proposed:** treat changes to the enabled twist set, rotation eligibility, or persistent-vs-rotating ownership as **structural** and defer them until a safe session boundary. During a blocked rotation, safe reload may change compatible nonstructural settings and then automatically retry the pending transition, but must not remove currently active twists or switch their ownership. This prevents a 'safe reload' from invalidating live state while keeping the session running. The executor should see which settings applied and which structural changes are pending.

**Open for approval:** defer all enabled/eligible/ownership changes until session boundary (recommended), or permit validated mid-session structural changes with transactional twist cleanup/migration. Also define whether a blocked rotation can be canceled by the executor without ending the session.

## Phase 2 — Live structural twist reload (APPROVED 2026-12-27)

- Allow **validated mid-session structural twist changes**, including enabling/disabling twists, editing rotation eligibility and switching persistent/rotating ownership. These are not categorically deferred to the next session boundary.
- Apply structural changes **transactionally**: validate dependencies, compatibility, ownership, active entities/effects and current rotation constraints before mutating live state; activate/deactivate or migrate twist ownership with scoped cleanup. Never leave a partially applied configuration on failure. Show executor which changes applied, failed, or remain pending.
- Preserve persistent state/grants, cooldowns and independent twists unless the specific validated change requires alteration. Do not globally clear the active wildcard map or reset all superpowers when changing one twist.
- When rotation is blocked, a successful live structural reload must revalidate and automatically resume the **single pending transition** if compatible, consistent with the previously approved recovery rule; no catch-up of missed rotations.
- **Open:** what happens to active twist effects, temporary entities, queued encounters and pending activations when that twist is disabled or its ownership is migrated; whether effects expire naturally, stop immediately, or require twist-specific policies. Also open: validation failure rollback and cross-twist dependency cascade policy.

## Phase 2 — Live deactivation and ownership migration: runtime effects (RESEARCHED; proposals pending approval)

**Verified:** `TriviaWildcard.deactivate()` resets queues, clears bot maps, kills all bots and trivia snails, resets player state, and clears curse tracking; `SuperpowersWildcard.deactivate()` calls `resetAllSuperpowers()`; `Snails.deactivate()` clears its snail map and kills all snails. Their `activate()` methods respawn/reassign or reset state. Consequently a naïve persistent-to-rotating migration would destroy powers/encounters/entities and reroll state even if the same twist remains enabled. The approved Trivia Bot policy separately requires active questions to finish when an ordinary session ends, which needs scoped encounter lifecycle beyond a simple wildcard deactivation.

**Proposed:** distinguish **ownership-only migration** (twist remains enabled and active; update controller ownership without deactivate/activate or reroll) from **actual twist disable** (stop new activations immediately, cancel twist-owned pending work, clean up its temporary entities/effects, preserve durable grants where applicable). Trivia encounters already in progress should drain to completion under the approved encounter policy, while queued unstarted encounters need a defined cancel/drain policy. All cleanup must be scoped and idempotent.

**Open for approval:** preserve runtime state on ownership-only migration (recommended) vs force deactivation/re-activation; when disabling Trivia Bot mid-question, finish the active question (recommended) vs cancel immediately; fate of queued encounters when the spawning strategy is disabled.

## Phase 2 — Live ownership migration and Trivia Bot disable (APPROVED 2026-12-27)

- **Ownership-only migration:** switching an active twist between Persistent and Rotating while it remains enabled preserves its runtime state, assignments, cooldowns, spawned entities, encounters and active effects. Update the controlling owner atomically without calling deactivate/activate or rerolling. Reconcile future scheduling/rotation ownership without duplicating an instance.
- **Explicit mid-question Trivia Bot disable:** immediately cancel the active question **without awarding a reward**, then clean up its twist-owned encounter state. This is a deliberate exception to the previously approved rule that encounters already active at an ordinary **session end** are allowed to finish; distinguish explicit disabling from natural session ending. Cancellation must be idempotent and suppress late answers/rewards.
- **Open:** queued but not yet started Trivia Bot encounters on explicit disable; what happens when disabling only one encounter strategy while another strategy remains enabled; whether in-between death-realm encounters are isolated from disabling an ordinary-session Trivia Bot strategy.

## Phase 2 — Trivia encounter queue on live disable (RESEARCHED; proposals pending approval)

**Verified:** Wild Life Trivia stores per-player spawn schedules in `playerSpawnQueue`; `TriviaWildcard.deactivate()` calls `resetQueue()`, clears bot maps and kills active bots. Nice Life and In-Between use separate bot lifecycle managers. Unified Trivia's previously approved per-player encounter queue must retain origin strategy/context to avoid disabling one strategy inadvertently canceling encounters from another.

**Proposed:** explicitly disabling the **entire Trivia Bot twist** cancels active encounters without rewards (already approved), discards all unstarted queued encounters and pending spawns, and removes only Trivia-owned entities. Disabling **one spawning strategy** while other strategies remain enabled cancels only active/queued encounters originating from the disabled strategy; preserve other strategies' encounters and their original queue order. In-Between encounters are unaffected when only an ordinary-session strategy is disabled, but are canceled if the unified Trivia Bot twist itself is disabled. Late answers and callbacks are generation-checked and cannot reward canceled encounters.

**Open for approval:** discard unstarted queued encounters on explicit disable (recommended) vs retain until re-enabled; strategy-specific cancellation versus draining; whether an In-Between encounter should be exempt when disabling the whole unified Trivia Bot twist.

## Phase 2 — Trivia Bot queue and strategy-scoped disable (APPROVED 2026-12-27)

- **Explicit full Trivia Bot disable:** immediately cancel active questions without reward (previously approved), discard every unstarted queued encounter and pending spawn, and clean up Trivia-owned entities. Suppress stale callbacks, late answers and duplicate rewards.
- **Disabling one encounter strategy:** cancel only active/queued encounters and pending spawns originating from that strategy; preserve other strategies' active encounters, queue entries, original ordering, and In-Between encounters when their strategy remains enabled.
- Each queued encounter retains an immutable origin strategy and encounter identity; cancellation and cleanup must be scoped, idempotent and generation-checked. A strategy disable must not accidentally clear another strategy's bots or player encounter lock.
- Preserve the separate approved policy for ordinary session end: already-active encounters finish before cleanup unless the executor explicitly disables their strategy/twist.
- Open: whether a canceled encounter that blocks In-Between exit must immediately release the exit gate, and how to handle queued encounter expiry after disconnect or session boundaries.

## Phase 2 — In-Between Trivia cancellation and exit safety (RESEARCHED; proposals pending approval)

**Verified:** `InBetweenTriviaManager.blocksExit(InBetweenInstance)` returns true while its mapped Trivia Bot exists, is alive, and has not submitted an answer. The manager also stores bots and preassigned questions by player UUID and drives a staged spawn sequence through `inBetween.triviaTicks`. Thus explicit disabling/canceling an In-Between encounter must reconcile not only its bot but its exit gate and pending scene/spawn state. `killAllBots` iterates Trivia Bot entities; broad entity removal must be replaced with encounter-owned cleanup to avoid touching other strategies.

**Proposed:** canceling an In-Between encounter (due to disabling its strategy or the full Trivia Bot twist) must immediately release its Trivia-specific exit restriction, despawn only that encounter's bot, invalidate staged spawn callbacks, and clear the associated preassigned question/lock without granting a reward. The In-Between death realm itself remains active and any independent non-Trivia exit prerequisites remain enforced. Strategy-specific disable must not disturb another strategy's encounters or queue.

**Open for approval:** release the Trivia-specific exit gate immediately on cancellation (recommended) vs require a replacement non-Trivia exit condition; whether a canceled scene should skip directly to its post-Trivia progression stage or simply mark Trivia completed without reward.

## Phase 2 — In-Between Trivia cancellation exit gate (APPROVED 2026-12-27)

- When an In-Between Trivia encounter is explicitly canceled by disabling its strategy or the unified Trivia Bot twist, **immediately release the Trivia-specific exit restriction**. Do not grant a reward for the canceled encounter.
- Preserve unrelated In-Between exit requirements and death-realm progression; cancel/despawn only the affected encounter's bot and pending spawn/scene work. Clear its answer lock, suppress late answers/rewards, and ensure the canceled scene cannot reassert the Trivia gate.
- Preserve other active encounter strategies and their queues. This does not change ordinary session-end draining of already-active encounters.
- Open: precise scene progression after cancellation (skip Trivia-specific stages while retaining unrelated scene timing), and how to reconcile linked soulmates sharing an In-Between visit.

## Phase 2 — Shared soulmate In-Between visits and encounter cancellation (RESEARCHED; proposals pending approval)

**Verified:** `InBetweenManager.withSoulmate(player)` currently uses `SummonAbility.getSoulmate`, not a general Double Life soulmate link, and includes the partner only if they are also in the In-Between. `exitSoulmateFromInBetween` likewise consults SummonAbility and may call `exitInBetween` on that player. Trivia scene packets and sounds target `withSoulmate`, but `InBetweenTriviaManager.blocksExit` checks the bot keyed to the individual In-Between instance/player UUID. These mechanisms are not yet sufficient for the previously agreed independent Soulmate Bond + In-Between shared visit and joint power-up choice.

**Proposed:** introduce a canonical linked-visit ID and shared In-Between visit state for partners connected by the independent Soulmate Bond. Share one joint ability/power-up choice and gate commitment until both partners agree, but track each player's personal transition/teleport and unrelated exit prerequisites. An encounter canceled by disabling Trivia must release its Trivia-specific gate for **both** linked visitors if they share that encounter, without forcing them to exit or bypassing other conditions. Final Life Summon preset must retain its existing behavior, using link capability adapters rather than directly coupling Double Life and Final Life classes.

**Open for approval:** should a linked pair have one shared Trivia Bot encounter/question or separate encounters for each player during their shared In-Between visit? How to handle one partner disconnecting during joint choice or encounter, and how to prevent duplicate rewards while allowing both to receive the agreed power-up.

## Phase 2 — Shared soulmate In-Between Trivia (APPROVED 2026-12-27)

- Soulmates participating in the same In-Between visit receive **one shared Trivia Bot encounter and one shared question**, not two independent encounters.
- Model the encounter against a canonical linked-visit/encounter identity so both partners observe the same question and state. Answer and reward processing must be idempotent and must not grant two rewards for a single shared encounter.
- The previously agreed joint power-up selection remains shared and requires both partners' agreement. Canceling the shared Trivia encounter releases its Trivia-specific exit restriction for both partners without bypassing unrelated In-Between requirements or awarding a reward.
- Preserve the existing Final Life Summon preset behavior through a link-capability adapter; do not silently change its encounter mechanics.
- Open: who may submit the shared answer (either partner vs joint confirmation), how one partner's disconnect affects the encounter, and how shared reward attribution works.

## Phase 2 — Shared soulmate Trivia answer arbitration (RESEARCHED; proposals pending approval)

**Verified:** `InBetweenTriviaManager.handleAnswer(ServerPlayer,int)` currently looks up a bot by the submitting player's UUID and directly forwards the answer to `bot.triviaHandler.handleAnswer`. The current manager stores bots keyed by individual UUID and `blocksExit` checks individual bot state. This is incompatible with a shared linked-visit encounter unless answer routing and submission deduplication are changed. `InBetweenManager` also stores individual instances and choices, so a shared encounter needs separate visit-level state rather than treating two individual bots as one.

**Proposed:** both linked partners may see the same question, but the **first valid submitted answer from either partner resolves the shared encounter once**; the other partner's late answer is ignored. Attribute the result/reward to the shared visit and apply any intended shared outcome once, not once per participant. Alternatively require both partners to confirm an answer before resolution, at the cost of possible delays or disconnect deadlocks. Use encounter identity and a committed/resolved state for idempotence; retain existing Final Life Summon preset behavior via compatibility adapter.

**Open for approval:** first valid answer from either partner (recommended) vs both-partner confirmation. Also open: partner disconnect handling and exactly how shared Trivia rewards affect each player vs shared ability choice.

## Phase 2 — Shared soulmate Trivia answer confirmation (APPROVED 2026-12-27)

- A shared In-Between Trivia encounter **resolves only after both linked soulmates confirm an answer**. One partner's submission alone must not resolve the encounter or grant a reward/penalty.
- Store each partner's confirmation against the same canonical linked-visit encounter ID. Prevent duplicate confirmations, duplicate resolution, late-answer processing and duplicate rewards. If the two proposed answers differ, the encounter remains unresolved pending an explicit agreement mechanism (to be designed).
- Preserve the existing Final Life Summon preset behavior unless separately approved. Explicit cancellation still cancels without reward and releases the Trivia-specific exit restriction for both.
- Open: disagreement resolution UX, whether a player can revise a submitted answer, timeout/disconnect recovery, and what happens if a partner never confirms.

## Phase 2 — Shared Trivia disagreement and disconnect handling (RESEARCHED; proposals pending approval)

**Problem:** the approved two-confirmation requirement creates an unresolved state when partners choose different answers, or when one disconnects. The current `InBetweenTriviaManager.handleAnswer` routes directly from individual player UUID to bot handler and has no consensus/revision state; a new visit-scoped answer state machine is required.

**Proposed consensus protocol:** each partner selects a candidate answer; show both selections only after both have submitted to avoid one player silently overwriting the other's choice; if selections agree, require explicit final confirmation from each (or treat matching submissions as confirmations, pending approval). If selections disagree, notify both and allow either to revise and reconfirm until matching. Do not consume an attempt, apply penalty or reward until consensus is committed. A disconnected player retains pending visit state; pause only this encounter's confirmation/answer deadline, not the whole session or In-Between lifecycle. On reconnect restore shared question and confirmation state. Add a safe executor recovery/cancel path to avoid permanent lock; explicit strategy disable still cancels without reward and releases the Trivia gate.

**Open for approval:** disagreement flow (revise until matching vs first joint vote followed by tiebreaker); disconnect policy (wait for reconnection vs allow remaining partner to answer after grace period); whether matching submissions automatically count as both confirmations or need a separate confirmation step.

## Phase 2 — Shared soulmate Trivia consensus (APPROVED 2026-12-27)

- Both linked soulmates independently submit an answer to their one shared In-Between Trivia encounter. If answers differ, **either partner may revise their selection until both match**. No question resolution, reward or penalty occurs while they disagree.
- **Matching submissions constitute both partners' confirmations**: resolve the shared encounter once immediately when the two current selections match; no additional confirmation prompt is required.
- Keep per-partner selections under a single canonical encounter identity; guard against stale revisions, duplicate messages and concurrent resolution so only one committed result is processed. Explicit cancellation still cancels without reward and releases the Trivia-specific exit restriction for both.
- Open: behavior when one soulmate disconnects or never submits; preservation of pending choices across restart; whether a disconnected partner's existing selection remains valid on reconnection.

## Phase 2 — Shared In-Between disconnect recovery (RESEARCHED; proposals pending approval)

**Verified:** `InBetweenManager.onPlayerDisconnect` calls `discardInstance(player)`. `discardInstance(UUID)` destroys the instance, invokes `exitSoulmateFromInBetween` through the Final Life Summon link, and calls `InBetweenTriviaManager.onInstanceDiscarded`. On join, the manager schedules a recreation/exit depending on whether the player is still in the dimension and season/feature eligibility. Thus existing per-player instance cleanup may eject the partner and erase shared encounter state; it cannot be reused unmodified for a Custom Life linked visit. `InBetweenTriviaManager.handleAnswer` is player-keyed, not visit-keyed.

**Proposed:** store a durable shared visit and two answer selections separately from ephemeral player-specific scene instances. If one soulmate disconnects, keep the linked visit and surviving partner in the In-Between, suspend only shared Trivia resolution and joint power-up commitment (not the whole gameplay session); allow revision but not unilateral resolution. On reconnect reconstruct the disconnected player's scene and shared question/selection state without duplicate bot, reward or penalty. An executor may explicitly cancel the shared Trivia encounter without reward, releasing only Trivia exit gates for both, if reconnection does not occur. Preserve Final Life Summon preset's legacy disconnect behavior unless separately approved.

**Open for approval:** wait for disconnected partner to reconnect (with executor cancellation escape hatch) versus automatically cancel the shared Trivia encounter after a configurable timeout. Also decide whether both partners' already-submitted selections remain valid after reconnection.

## Phase 2 — Shared In-Between disconnect recovery (APPROVED 2026-12-27)

- When one soulmate disconnects during a shared In-Between Trivia encounter, **wait for reconnection without an automatic timeout**. Preserve the shared visit and remaining partner's state; suspend only the shared encounter's resolution and joint power-up commitment, not the entire gameplay session.
- Provide an **executor cancellation escape hatch** for a stalled shared Trivia encounter. Cancellation awards no reward and releases the Trivia-specific exit restriction for both without bypassing unrelated In-Between requirements.
- **Preserve both players' submitted answer selections** across disconnect/reconnect, and allow either player to revise them until matching selections resolve the encounter once. Persist visit and answer state separately from transient player scene/bot entities; restore on reconnect without duplicate question, reward, bot or penalty.
- Keep legacy Final Life Summon preset disconnect behavior unless separately approved. Open: executor cancellation permissions/UX, how joint power-up agreement is recovered if partner remains offline, and whether waiting shared encounters survive ordinary session end.

## Phase 2 — Joint soulmate power-up choice during disconnect (RESEARCHED; proposals pending approval)

**Verified:** current `InBetweenManager` keeps `savedChoices` keyed by player UUID and `exitInBetween(player, choice)` directly invokes `AbilityManager.onChosen(player, choice)` when a nonnull choice is supplied. The existing choice pipeline is player-scoped, not an atomic shared decision. Current disconnect logic discards player scene instances. For independent Soulmate Bond + In-Between, the previously approved joint power-up must not be granted from one player's unilateral exit/choice.

**Proposed:** store a canonical visit-level set of offered choices, both partners' current selections, and a single committed choice. Both must choose the same power-up before commit; allow revisions on disagreement. When one disconnects, preserve their selection but prevent commitment until they reconnect and both are present. An executor may cancel a stalled joint-choice stage without granting an ability, releasing the choice-specific gate while preserving unrelated exit requirements; this is separate from the already approved executor cancellation of shared Trivia. Grant the agreed result transactionally to the intended recipients once per visit, accounting for shared-vs-individual ability semantics and avoiding duplicate ownership grants.

**Open for approval:** require both players online to commit (recommended) vs allow an offline player's previously selected matching choice to count; allow executor to cancel a stalled joint power-up choice without reward (recommended) vs require reconnection; whether joint-choice mismatch uses the same revise-until-match UX as shared Trivia.

## Phase 2 — Shared In-Between power-up choice recovery (APPROVED 2026-12-27)

- A joint soulmate In-Between power-up selection may commit **only when both linked partners are online** and have agreed on the same offered choice. An offline partner's stored selection does not authorize commitment. Preserve their pending selection across disconnect and reconnect.
- An executor may **cancel a stalled joint power-up selection without granting any ability/power-up**. Cancellation releases only the choice-specific gate, retains unrelated In-Between exit requirements, and invalidates late choice/commit callbacks. The transaction must not partially grant to one soulmate.
- Maintain a canonical visit-level choice and one idempotent commit, with per-partner selections and shared-vs-individual grant semantics. Existing Final Life Summon preset behavior remains unchanged unless separately approved.
- Open: mismatch resolution UX for power-up choices, what exactly happens to the linked visit after executor cancellation, and whether both partners must exit together once the joint choice is resolved.

## Phase 2 — Shared soulmate choice exit and atomic grants (RESEARCHED; proposals pending approval)

**Verified:** `InBetweenManager.exitInBetween(player, choice)` currently invokes `AbilityManager.onChosen(player, choice)` for that individual player, clears their scene, teleports them, and then calls `exitSoulmateFromInBetween(uuid)`, which exits the linked Summon partner with a null choice. `AbilityManager.onChosen` calls `addAbility`, which changes in-memory ability lists, persists them, adjusts health, triggers `onStart`, and sends updates. Thus using the legacy per-player exit path for a Custom Life shared visit can grant to only one partner, force-exit the other, or produce partial grants if one operation fails.

**Proposed:** represent the shared power-up as one visit-level commit, validate both players online, agreement, eligibility and all grants before mutation; apply idempotent atomic grants according to the agreed ability-sharing rule, then mark the visit committed. Keep each player's transition/teleport separate from grant processing. Once both partners have fulfilled all shared requirements, coordinate exit as one linked-visit transition, but allow independent personal cleanup/recovery so one failed teleport cannot duplicate grants. Explicit executor cancellation skips grants and releases only the choice gate. Preserve Final Life Summon preset's legacy exit path.

**Open for approval:** should linked partners exit together once the shared visit is resolved (recommended), or may each exit independently after the joint choice is committed? On one player's transition failure, retry only their personal exit rather than rerunning grants (recommended).

## Phase 2 — Coordinated soulmate In-Between exit and atomic grants (APPROVED 2026-12-27)

- Once both soulmates complete all shared In-Between requirements, **exit together through one coordinated linked-visit transition**, rather than independently choosing when to leave.
- Validate both players' agreement, online state, ability eligibility and intended grant recipients before committing the power-up. **Grant atomically and idempotently once per linked visit**, respecting shared-versus-individual ability semantics. Never partially grant to one soulmate or award twice after retry/reconnect.
- Treat each player's teleport and client cleanup as a **separately retryable step** of the same coordinated transition. A failed individual teleport must not rerun grants or force an unrelated visit transition. Persist visit commit and per-player exit completion state to support recovery.
- Executor cancellation of a stalled choice skips grants and releases only choice-specific restrictions; unrelated In-Between requirements still apply. Existing Final Life Summon preset behavior remains unchanged unless separately approved.
- Open: precise behavior when one soulmate disconnects or dies during the coordinated exit; handling partial teleport success and rollback versus completion-forward; session-end and server-restart recovery of a partially completed linked exit.

## Phase 2 — Partially completed linked exit recovery (RESEARCHED; proposals pending approval)

**Verified:** the existing `InBetweenManager.onServerStopping()` destroys transient In-Between instances and clears them; `onPlayerJoin` reconstructs or exits a player's scene. `exitInBetween(player,choice)` grants abilities and teleports in the same call, while `AbilityManager` persists abilities separately. The new coordinated linked-visit transition therefore needs durable transaction and per-player exit state independent of scene instances, and must not infer that a power-up was uncommitted simply because a player is still in the death realm.

**Proposed recovery model:** persist a linked-visit record with unique ID, shared answer/choice state, `grantCommitted` or durable per-recipient grant transaction IDs, and per-player exit states (`pending`, `completed`). Once grants are committed, **complete forward** rather than rolling back a successful partner teleport: retry only unfinished personal teleports on reconnect/server restart, leaving the successful partner in the overworld and preventing new visit entry or duplicate grant. The visit remains logically coordinated even if physical teleports complete at different moments due to failure. Cleanup only after both exit states are completed. If the server stops before grant commit, recover pending agreement without granting automatically unless both players are online and eligible.

**Open for approval:** complete forward after partial teleport (recommended) vs rollback the already-exited partner into the In-Between; whether the successful partner may resume ordinary gameplay while waiting for the failed partner (recommended) or should be temporarily frozen until both are out.

## Phase 2 — Consolidated compatibility contract and implementation defaults (2026-12-27)

**Status:** Technical compatibility design consolidated for Phase 3 planning. Earlier chronological RESEARCHED sections are historical proposals; when contradicted, later APPROVED sections and this contract's *technical defaults* take precedence. Technical defaults below are engineering choices, **not additional user-approved gameplay changes**. Do not silently change existing presets. Only the small gameplay-policy review at the end needs explicit approval.

### Cross-cutting runtime architecture

- `TwistRegistry` declares immutable identity, dependencies, conflicts, supported lifecycle, configuration schema, and event subscriptions. `TwistManager` owns exactly one live instance per twist ID, independently of season/preset. `SeasonPreset` supplies legacy-compatible default configurations; Custom Life supplies a validated custom configuration. Wildcard rotation is a scheduling capability, not a second twist instance owner.
- Model a twist's **enablement**, **ownership** (Persistent/Rotating), **activation generation**, and **runtime state** separately. Ownership migration only changes scheduling ownership and never reactivates/reset state. Disable explicitly cancels scoped work and cleans up owned entities/effects; pause freezes remaining logical time without cleanup.
- Every scheduled task, entity, effect, encounter, pending reward and global override has an owning twist/strategy/visit ID plus generation. Check generation and session status before dispatch. Cleanup is idempotent and owner-scoped; no global kill-all or reset-to-20-TPS behavior.
- Validate a complete proposed configuration and compute a transition plan before applying. Check dependency graph, conflict matrix, lifecycle prerequisites, target active states and available rotation candidates. Reject invalid transactions without partial application. On success, atomically switch effective config, migrate ownership without reset, disable removed owners with scoped cleanup, and retry one blocked rotation when appropriate. Keep audit diagnostics for executor.
- Session logical time drives trial expiry, twist cooldowns and progression; session pause freezes all twist-owned timers/effects, while ordinary vanilla state remains unaffected. Time Control extends one active override; Time Dilation supplies a continuously recomputed base target. One coordinator arbitrates tick speed and restores current base target after override ends.
- Single canonical completed-death/kill event carries stable event identity, origin, linked consequence and killer attribution. Guards resolve in a fixed mod-defined order before a completed death; one kill credit for original victim, and each eligible distinct objective is processed once. A linked consequence is never a second kill reward.
- Persist durable grants/equipment, links, logical remaining durations, encounter queues and committed transactions; reconstruct temporary entities or clean orphans safely on restart. Apply versioned schema migrations, including legacy preset data. Separate ephemeral scene entities from durable linked-visit state.

### Trivia Bot, shared In-Between and exit state machine

- Unified encounter coordinator: one active encounter per player, per-strategy queued encounters retain immutable origin, identity and reward policy. A shared soulmate encounter counts as one encounter for **both** participants and locks both against other encounters. Other strategies remain queued, preserving order.
- Explicit full disable cancels all encounters and pending spawns without reward. Strategy disable cancels only its own. Session end lets already-active ordinary encounters finish; no new ordinary encounters start. In-Between strategy cancellation releases only its Trivia exit gate.
- Shared In-Between visit is keyed by a durable visit ID, distinct from each participant's scene. One question and one answer-selection map. Different selections can be revised; matching selections from both online players resolve exactly once. If a partner disconnects, retain selections and suspend resolution until reconnect. Executor may cancel stalled shared Trivia without reward.
- Joint power-up selection requires matching choices and both participants online. Executor may cancel a stalled choice without grant. Validate grant eligibility and recipient set first, then commit a durable idempotency key and ability grants as one logical transaction. On crash/retry, reconcile by per-recipient transaction IDs rather than assuming an in-memory flag means grants were persisted. Legacy Final Life Summon behavior remains behind preset compatibility adapters.
- Once all shared and individual exit requirements are fulfilled, initiate one coordinated exit. **Engineering default:** complete forward after partial teleport; a successful player resumes normal gameplay while the other player's exit is retried independently on reconnect/restart. Never teleport a successful player back, re-grant an ability, or reopen a completed visit. Keep pending personal exits durable and clean visit only when both completed. A disconnect or restart during an uncommitted choice must not auto-grant.
- For shared In-Between scene cancellation, skip canceled Trivia-specific scene stages, clear owned sounds/UI/bot/locks, and preserve unrelated scene/exit requirements. No ghost exit gates or duplicate bots after reload.

### Wildcard rotation and finale

- Persistent twists are excluded from rotation. No duplicate simultaneous twist ID. Eligible pool is explicitly configured, with a configurable concurrent cap. Repeats between rotations and during Callback finale rerolls are allowed.
- Callback finale rerolls **all** rotating slots within cap and chooses the largest compatible subset; when no candidate fits, block only rotation, preserve active twists and continue gameplay. Record actionable executor diagnostics; no missed-rotation backlog. A validated live config change may retry one blocked transition. A zero-sized eligible pool blocks session start only when rotation is enabled.
- **Engineering default:** stable twist-ID ordering resolves ties among equally sized compatible subsets, with seeded randomized selection among valid sets for normal gameplay; persist the selection seed/result for reproducible recovery. The rotation engine cannot directly mutate persistent twist state.

### Environment, objectives, abilities and restart

- Explicit world-setting conflicts fail validation, except Time Control temporarily overriding Time Dilation via shared coordinator. Winter progression follows session clock; legacy Nice Life out-of-session snow setting is an explicit preset compatibility option.
- Boogeyman/Secret Society activation modes: Exclusive, Combined, Executor Choice. Secret Tasks independent. No double credit or penalty for linked deaths or claim/reward callbacks.
- Grants (Trial/Owned) and equipment (Equipped/Unequipped) are independent. Trial time uses active session time; expiry unequips only when no valid Owned grant remains. Shared abilities have one linked cooldown/ownership contract; individual abilities retain independent usage. Preserve existing legacy presets.
- Restart must restore pending shared Trivia answers/queues and linked visit transaction state, never duplicate rewards, and safely clear transient summons/orphan entities. Preserve session status and paused remaining durations.

### Phase 3 implementation order and gates

1. Build characterization tests for all existing presets and Garden Life sessions, recording lifecycle/death/kill/rotation/Trivia/ability/world-state baselines **before** migration.
2. Introduce canonical events, logical clock, owner-scoped task/effect/entity tracking, durable state/transaction journal, and validation; adapt old classes behind compatibility boundaries first.
3. Extract count/time life engines, soulmate link, objectives, ability grants, environment/tick-speed arbitration and unified Trivia; verify each legacy preset unchanged after each extraction.
4. Extract Wild Life wildcard implementations into independent twists and rotate via shared scheduler; preserve existing Wild Life finale and Garden Life behavior.
5. Add Custom Life preset/config/GUI only after the modular core passes characterization tests; test live reload, pause, disconnect, restart, linked visits, partial exit, and blocked rotation.
6. Open implementation PR against `garden-superpowers` only after tests and user review. This documentation branch contains no gameplay code.

### Gameplay-policy decisions to review together (NOT YET APPROVED)

1. **Time Control extension formula:** recommend each activation adds its configured duration to the current override's remaining time, capped by a configurable maximum, without stacking slowdown. Alternate: reset expiry from the newest activation. Confirm whether cooldown is consumed when already active.
2. **Shared soulmate power-up mismatch:** recommend same revise-until-match behavior as shared Trivia, with both online at commitment; no tiebreaker.
3. **Shared Trivia result attribution:** recommend one visit-level result with strategy-specific reward distribution to eligible recipients, never two independent rolls; define whether penalties apply to both partners or to the shared visit only.
4. **Linked In-Between visit when ordinary session ends:** recommend preserving a pending linked visit/encounter for safe completion or executor cancellation, but prevent new ordinary-session Trivia spawns. Define whether a stopped/finished season forcibly exits visitors.
5. **Boogeyman + Secret Society overlap:** recommend allow the same player to hold both objectives in Combined mode, track independently, and resolve a valid kill once per distinct objective; prevent incompatible objective-specific death conversions by priority.

These are the remaining **player-visible policy choices**. All other listed defaults are technical decisions subject to verification against the existing code and legacy behavior; avoid more one-question-at-a-time approvals.
