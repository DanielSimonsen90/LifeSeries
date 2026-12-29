# Custom Life runtime verification

Custom Life supports Count-Based Lives or Time-Based Lives and the optional runtime bindings below. The profile validator checks required providers and rotation eligibility before changing the active session.

## Count-Based Lives

Use `setting.count_based_lives.default_lives` for a fixed starting value. To roll from an inclusive range, set both `setting.count_based_lives.random_min_lives` and `setting.count_based_lives.random_max_lives`. A roll occurs when a player needs a starting score. Applying a different range leaves existing scores in place.

## Time-Based Lives

Set `ownership.time_based_lives=PERSISTENT` in place of Count-Based Lives. The starting balance, death penalty and qualifying kill reward are in seconds. Override them with `setting.time_based_lives.time_default`, `setting.time_based_lives.time_death` and `setting.time_based_lives.time_kill`. Time scores are stored separately from count scores. To allow `/givelife`, enable the command and set the recipient cap in seconds. A gift transfers the configured ordinary death deduction. Change the lives system between sessions, and set `setting.time_based_lives.tick_offline_players=true` to charge offline players during active play.

## Objectives

Set `ownership.boogeyman=PERSISTENT` and/or `ownership.secret_society=PERSISTENT` with either lives system. Both use the objective start minutes from the Custom Life season config and advance on active session time.

Time-Based Lives uses the Limited Life color-tier punishment for both objectives. Boogeyman cure kills use `setting.time_based_lives.time_death_boogeyman` and `setting.time_based_lives.time_kill_boogeyman` in seconds, with Limited Life defaults when omitted.

- `setting.boogeyman.activation_mode=combined` schedules every enabled objective.
- `setting.boogeyman.activation_mode=exclusive` schedules one objective. When both are enabled, `setting.boogeyman.choice=boogeyman` or `secret_society` selects which one. Boogeyman is the default in that case.
- `setting.boogeyman.activation_mode=executor_choice` waits for `/custom-life objective boogeyman` or `/custom-life objective secret_society`. This is the default mode. The selection is persisted with the profile.

## Soulmate Bond

Set `ownership.soulmate_bond=PERSISTENT` with either lives system. It randomly pairs online, eligible players after one minute of active session time and pairs additional unpaired players as they become available. Linked players share health, and a normal death propagates without awarding a second credited kill. The default bond also keeps both life balances aligned to the lower balance and permits partner PvP. Override these defaults with `setting.soulmate_bond.assign_seconds`, `setting.soulmate_bond.share_lives` and `setting.soulmate_bond.allow_partner_pvp`. Pairs survive reload and restart.

## Secret Tasks

Set `ownership.secret_tasks=PERSISTENT` with either lives system. It can start while Boogeyman and Secret Society wait for Executor Choice. Set the three Secret Keeper buttons and the reward location using `/task changeLocations` before starting. Task administration uses the existing `/task` commands.

Normal Minecraft healing continues. Task rewards restore current health up to the player's maximum. Each full heart of overflow becomes an item reward from the task loot pool. Task failure reduces current health and can kill a player, applying the session's normal death rules. Custom Life applies assignments and outcomes immediately so a pause, disconnect or restart cannot cancel a queued health or item reward. Secret Life keeps its existing health rules and task presentation.

## Size Shifting

Set `ownership.size_shifting=PERSISTENT` or `ROTATING` on Minecraft 1.21.2 or newer. Holding sneak shrinks the player and holding jump grows them from the ground or in water if there is room. Sizes stay fixed during a pause. The binding uses its own scale modifier and removes it when disabled so other scale modifiers can remain.

## Simple Traders

Set `ownership.simple_traders=PERSISTENT` or `ROTATING`. Custom Life uses the Simple Life spawn cadence and dirt-based offers. During activation it replaces the vanilla wandering trader spawner. The session clock pauses the spawn cadence, and activation ownership follows the traders and their llamas across chunk unloads. Changing from rotating to persistent preserves the active traders and cooldown. Disabling or rotating away releases the vanilla spawner and removes loaded entities owned by the twist on the next server tick. Entities in unloaded chunks are removed when they next tick.

## Snails and Sponsor Games

Use `ownership.snails` or `ownership.sponsor_games` with `PERSISTENT` or `ROTATING`. Snails use the native pursuit and drowning rules. Custom Life pauses their movement and attacks and restores their saved location when the bound player returns in a loaded chunk. Otherwise the normal near-player spawn is used.

Sponsor Games uses the Wild Life reward pool and settings. It also shares Wild Life's [sponsor memory](sponsor-games.md#memory), so belief and gifted gear survive disabling and re-enabling the twist. Block placements are remembered throughout Custom Life, even while the twist is off, so builder palettes, wool colour and redstone rewards work as they do in Wild Life. Time-Based Lives uses the equivalent life tier for reward eligibility. A pause freezes package descent, access timers and recipient cooldowns. Active and unclaimed packages keep their inventory and timers across restart and resume in loaded chunks. Disabling either twist removes its own entities.

## Earned Abilities

Set `ownership.earned_abilities=PERSISTENT` with either lives system. Abilities can be used while the session is running. A paused or ended session blocks them and keeps every grant, and owned abilities keep their heart change. Ability settings and storage are shared with Final Life.

A grant is **Owned** (permanent) or a **Trial** from Trivia Bot or Secret Tasks. A trial changes no hearts and ends at the player's next trigger of the same source, or when that source is disabled. Granting an owned ability over a trial makes it permanent.

`setting.earned_abilities.equip_cap` limits how many abilities a player has equipped. The default, `0`, is unlimited. A grant at the cap is held unequipped, and lowering the cap leaves equipped abilities as they are. Players swap with `/custom-ability equip <ability>` and `/custom-ability unequip <ability>`. Executors can use `/custom-life ability grant <player> <ability>`, `/custom-life ability trial <player> <source> <ability>` and `/custom-life ability end-trials <player> <source>`.

When several abilities could save a player, they are tried in this order: Ground Pound slam landing, Air Jump landing, Trident spin, Parry, Snail Protect, Second Wind. Only the first one that succeeds spends its cooldown. On 26.4, Second Wind still triggers at low health but cannot stop a lethal hit, in Custom Life or Final Life.

Ability cooldowns and spent charges survive a restart. They are saved when spent, and again at pause, session end and server stop, so after a crash a cooldown starts over in full. The Final Life preset keeps cooldowns in memory only.

[Summon](#summon) needs the In-Between.

## Superpowers

Set `ownership.superpowers=PERSISTENT` or `ROTATING` with either lives system. Every living player, late joiners included, gets a Wild Life superpower through the wildcard's random roll, and uses it with the superpower key. Assignments and cooldowns survive reload and restart. Disabling or rotating out the twist removes the rolled powers and ends a running Time Control, and a later rotation rolls new ones. A session pause switches running powers off and keeps the assignments. The power pool, blacklist, cooldowns and Time Control settings come from the Wild Life config.

While the twist is off, superpowers can be earned like [abilities](#earned-abilities), as `superpower_<name>` entries with Trial and Owned grants. They need Earned Abilities, come from trials, In-Between rings and `/custom-life ability` commands, are swapped by players with `/custom-ability equip` and `unequip`, and draw from the same pool as the random roll. `wildcard` is never earnable. One superpower can be equipped at a time, and it counts towards the equip cap. Soulmates share an earned superpower's cooldown. While the twist is on, no superpower can be earned and earned ones are off until it ends or rotates out.

Time Control replaces the Time Dilation rate without stacking, then returns to the current rate. A second use restarts the duration and spends that player's cooldown.

The `/superpower` commands (guide, Dungeon Master, Egguh, Life Link) remain Wild Life only, so powers that need them are limited in Custom Life. The client smoothing and sound pitch for tick rate changes are also Wild Life only.

### Earned Abilities probe

Copy [CustomLifeAbilitiesProbe.java](verification/CustomLifeAbilitiesProbe.java) into `src/main/java/net/mat0u5/lifeseries/events/` in a disposable checkout. Call `CustomLifeAbilitiesProbe.start(server);` after `currentSession.restoreTwists(server)`. Run a fresh Fabric 26.4 world twice with `currentSeries=customlife`. The expected markers are `CUSTOM_LIFE_ABILITIES_STARTED` and `CUSTOM_LIFE_ABILITIES_RECOVERED`. The second run checks the restored cooldowns, then switches to Final Life and checks its prevention order and that it saves no cooldowns. The lethal-hit check is compiled only on 26.3 and older, so also run the probe on Fabric 26.3.

### Superpowers probe

Copy [CustomLifeSuperpowersProbe.java](verification/CustomLifeSuperpowersProbe.java) into `src/main/java/net/mat0u5/lifeseries/events/` in a disposable checkout. Call `CustomLifeSuperpowersProbe.start(server);` after `currentSession.restoreTwists(server)`. Run a fresh Fabric 26.4 world twice with `currentSeries=customlife`. The expected markers are `CUSTOM_LIFE_SUPERPOWERS_STARTED` and `CUSTOM_LIFE_SUPERPOWERS_RECOVERED`. The second run checks the restored assignments and cooldowns, then switches to Final Life and Wild Life. It disables the twist rather than rotating it out, and does not cover client screens or sounds.

## Trivia Bot

Set `ownership.trivia_bot=PERSISTENT` or `ROTATING` with either lives system. It has three strategies, all on by default. Turn one off with `setting.trivia_bot.scheduled=false`, `setting.trivia_bot.nighttime=false` or `setting.trivia_bot.in_between=false`. The third is described under [In-Between Trivia](#in-between-trivia).

- **Scheduled** visits follow Wild Life: the same questions, rewards, curses and number of bots per player, spread over the session. A player never gets more than the configured number, also when the schedule is replanned because someone joins. None arrive in the last five minutes, and infinite sessions use a two-hour window.
- **Nighttime** visits follow Nice Life: a bot comes to each sleeping player once enough players are in bed around midnight, with Nice Life's questions, items and snowmen. While this strategy is enabled and the session is running, sleeping does not skip the night. The night ends when the visits are over. A visit that has not happened by morning is dropped. Offline players are not waited for, and there is no Nice or Naughty vote.

A player has one encounter at a time. A second one waits its turn and keeps its strategy. An offline player's encounter waits for them, and a dead player's is cancelled.

At session end curses and trivia snails are removed. An opened question can still be answered and pays out its reward without any curse, while unopened and queued encounters are dropped. Disabling the twist, or rotating it out, cancels unanswered encounters without a reward, and a cancelled bot gives no curse. Disabling one strategy cancels only its own. After a restart or reload an unfinished encounter returns with a new question and timer, and an answered one is not repeated. A reward still being revealed when the server stops is lost.

### Trials

With [Earned Abilities](#earned-abilities) enabled, a correct Trivia answer and a successful Secret Task each have a 10% chance to give a trial of a random enabled ability the player does not hold. Change the chance with `setting.trivia_bot.trial_percent` and `setting.secret_tasks.trial_percent`, from 0 to 100. Summon is never given. A new Trivia visit ends the previous Trivia trial.

### Trivia Bot probe

[CustomLifeTriviaProbe.java](verification/CustomLifeTriviaProbe.java) uses server-side player fixtures. Wire its `start(server)` after session restoration in a disposable checkout and run a fresh Fabric 26.4 world twice with `currentSeries=customlife`. The expected markers are `CUSTOM_LIFE_TRIVIA_STARTED` and `CUSTOM_LIFE_TRIVIA_RECOVERED`. It does not cover the client screens.

## The In-Between

Set `ownership.in_between=PERSISTENT` together with `ownership.earned_abilities=PERSISTENT`, with either lives system. A player who dies during a session with a life left visits the In-Between, picks a ring and returns with that ability as an Owned grant. A visit stays open past session end until it is finished or canceled. The death numbers, trivia deaths and ability tiers come from the Final Life config.

With [Soulmate Bond](#soulmate-bond) also selected, the pair shares one visit:

- Both have to stand in the same ring, with both online. The ability is granted once to each of them, and each pays its normal heart cost. A ring offering an ability the other soulmate holds is left out.
- The visit waits for a disconnected soulmate and survives a server restart.
- A failed exit teleport is retried without repeating the grant.
- A soulmate whose other half is out of lives, online or not, visits alone.
- Second Wind, Shield Bash, Snail Protect, Ground Pound, Invisibility, Parry, Ride Ravager, Smoke Screen, Summon Vexes and Throw End Crystals share one cooldown between the two. Other abilities keep their own.

### Summon

Summon is available while the In-Between is selected. With Soulmate Bond, the pair has one Summon between them and it links at most a third player, who cannot use it. The three share health, visits and deaths. A bonded player cannot be summoned. Summons last until the session ends, and the summoned player then waits again. Executors use `/custom-life summon add <player>` and `/custom-life summon remove <player>`.

### In-Between Trivia

By default the third death of a player brings a Trivia Bot into the visit, which blocks the exit until the question is answered. A pair gets one question. They can change their answers until both match, and the result resolves once. A shared question has no time limit. Turn the strategy off with `setting.trivia_bot.in_between=false`. It also requires `trivia_bot` to be enabled.

### End credits

`setting.in_between.end_credits=true` shows credits to a player who is eliminated, then returns them to spectating. It is off by default. Custom Life credits have no logo and no Boogeyman section. Soulmates eliminated together each get their own.

### Executor cancel

`/custom-life visit cancel <player>` releases a visit without a reward. `/custom-life visit cancel-trivia <player>` removes only the Trivia Bot, which opens the exit. Disabling the In-Between releases every visitor and summon without a reward.

### In-Between probe

[CustomLifeInBetweenProbe.java](verification/CustomLifeInBetweenProbe.java) connects headless clients over the network protocol. Wire its `start(server)` after session restoration in a disposable checkout and run a fresh flat Fabric 26.4 world twice with `currentSeries=customlife`, `online-mode=false`, `white-list=false` and `network-compression-threshold=-1`. The expected markers are `CUSTOM_LIFE_IN_BETWEEN_STARTED` and `CUSTOM_LIFE_IN_BETWEEN_RECOVERED`. The second run checks an open shared visit after the restart, then Final Life's Summon pair. It does not cover client screens.

## Callback

Set `ownership.callback=PERSISTENT` in a profile with rotation enabled and at least one rotating twist. Callback starts with one rotating mechanic, shortens the interval as the session progresses, and expands the finale up to the profile's concurrent cap. It holds the current selection in the brief lead-in to the finale and releases rotating mechanics at the cutoff. Persistent mechanics stay active. The default cutoff is 75% of the session. Set `setting.callback.turn_off_percent` to change it. Infinite sessions use the legacy two-hour reference duration.

## Final Life progression

Set `ownership.final_life_progression=PERSISTENT` with Count-Based Lives. Unassigned players start with six lives unless the profile supplies another fixed value or a randomized range. The progression binding uses Final Life's color tiers and the existing Count-Based Lives balance. Turning it off releases the progression teams while players keep their balances. [Earned abilities](#earned-abilities) and [the In-Between](#the-in-between) are separate twists.

## Nice/Naughty voting

Set `ownership.nice_naughty_voting=PERSISTENT`. Use `/custom-life vote nice` or `/custom-life vote naughty` to open a ballot while the session is running. Players can use `/custom-vote` for the ballot or `/custom-vote <player>` to submit directly. The ballot uses the Nice Life duration, member limits and red-player eligibility for the Naughty List. Voting follows active session time, and open ballots and membership are saved on reload or restart.

Naughty List members become valid attack targets, periodically glow, and leave the list when they die or a later Naughty vote replaces the list. Nice List members are protected from justified attacks during their reward vote. A majority of eligible Nice List members can award a nonmember one life or, with Time-Based Lives, the existing gift amount. Executors start these votes independently of Trivia.

## Hunger and Mob Swap

Set `ownership.hunger` or `ownership.mob_swap` to `PERSISTENT` or `ROTATING`. Hunger uses Wild Life's food rules and exclusions. Its food results are stable until the configured shuffle interval, and its own hunger status and food overrides end when the twist pauses or deactivates. Effects already received from eating follow normal Minecraft behavior.

Mob Swap uses the Wild Life mob pool, spawn settings and increasing danger. Spawn waves advance during active play, with a temporary creature cap and a faster natural spawn phase before transformation. Named mobs, player fixtures such as snails, and traders and their escorts are excluded from transformation. Custom Life tags the replacement mobs with the owning activation. Ending or disabling the twist clears those replacements when loaded, including entities that return from unloaded chunks. Ownership changes preserve the active wave.

## Winter Progression and Red Winter

Set `ownership.winter_progression=PERSISTENT` to add overworld snow accumulation using Nice Life's layer cadence and placement rules. Set `ownership.red_winter=PERSISTENT` alongside Winter Progression for heavier snowfall and the Red Winter colors when every eligible surviving online player is red. Pausing or ending releases the weather and sky overrides. Snow and ice already placed remain in the world.

## Executor GUI

Executors with the mod installed client-side open it with `/custom-life gui`. It shows the saved profile, or a starting draft when none is saved, along with each twist's ownership, settings and rotation eligibility, the warnings, and the choices available right now. Preview lists what a draft would change, or why it cannot be applied, and warns when applying would cancel visits, Trivia encounters or trials. Preview changes nothing. Apply is offered after a valid preview.

Apply uses the same rules as `/custom-life profile apply`: a draft based on an older revision is refused, and so is an invalid one, leaving the running setup as it was. Reload discards unsaved edits and reads the saved profile again. While Custom Life is not selected, a preset keeps running untouched and the profile is only saved for later. A profile naming a twist without a Custom Life binding is refused in either case.

The choices are the objective pick under Executor Choice, starting a Nice or Naughty vote, and cancelling an In-Between visit or its Trivia Bot. Ability grants and Summon changes remain commands. Ability, superpower, death number and objective timing settings remain in the config GUI. The server ignores GUI requests from players who are not executors.

## Mixed profile

Use a disposable world on the current Fabric target. Stage this profile as described in [Phase 4A](CUSTOM_LIFE_PHASE4A.md).

```properties
schema=1
revision=1
id=runtime-test
rotation.enabled=true
rotation.maxConcurrent=1
ownership.count_based_lives=PERSISTENT
ownership.time_dilation=ROTATING
setting.count_based_lives.default_lives=4
```

1. Apply the profile using the current saved revision, or revision zero for a fresh world. Select it with `/lifeseries setSeries customlife confirm` and run `/session start`. An unassigned player should receive four lives. The world rate should start at 10 and rise toward 30 over five minutes of active session time.
2. Pause and verify the rate returns to its pre-activation value. Resume and verify the curve continues. Repeating the only eligible rotation entry should keep the existing activation.
3. While running, stage `rotation.enabled=false` and change Time Dilation ownership to `PERSISTENT`. Apply against the saved revision. Its curve should continue from the same point. Then disable Time Dilation and verify the prior rate returns.
4. Save and reopen an active world. The session should recover paused with the saved profile and scoreboard. Resume and verify the restored twist selection. End the session and verify cleanup, then switch to an existing preset and verify its ordinary start.

The initial rotation interval uses the existing five-minute Callback default. Custom Life uses the 10–30 tick-rate curve for this binding. Preset Time Dilation still runs its own weather, audiovisual and finale behavior.

## Repeatable server probe

In a disposable checkout, copy [CustomLifeRuntimeProbe.java](verification/CustomLifeRuntimeProbe.java) into `src/main/java/net/mat0u5/lifeseries/events/`. Call `CustomLifeRuntimeProbe.start(server);` at the end of `Events.onServerStart` after session restoration. Use a fresh loopback Fabric world with `currentSeries=customlife` in the Life Series main config. Run the server twice against the same world. The expected markers are `CUSTOM_LIFE_FIRST_START_PASS` and `CUSTOM_LIFE_RESTART_PASS`.

## Objective and time-score probe

Copy [CustomLifeObjectiveTimeProbe.java](verification/CustomLifeObjectiveTimeProbe.java) into the same events directory in a disposable checkout. Call `CustomLifeObjectiveTimeProbe.start(server);` at the end of `Events.onServerStart` after session restoration. Use a fresh loopback Fabric world with `currentSeries=customlife` and run the server three times against that world. The expected markers are `CUSTOM_LIFE_OBJECTIVES_STARTED`, `CUSTOM_LIFE_TIME_STARTED`, `CUSTOM_LIFE_TIME_RECOVERED` and `CUSTOM_LIFE_LIMITED_LIFE_PRESET_PASS`.

The probe checks Executor Choice with Count-Based Lives, Combined with Time-Based Lives, scheduled Society activation, restart and reload, score isolation, offline ticking, and the difference between manual and queued pauses. The final run checks the time-score penalty for an offline Boogeyman and Limited Life's existing scoreboard and offline cadence. The online probe below covers the actual joins, assignments and gameplay consequences.


## Simple Traders probe

Copy [CustomLifeTradersProbe.java](verification/CustomLifeTradersProbe.java) into the same events directory in a disposable checkout. Call `CustomLifeTradersProbe.start(server);` at the end of `Events.onServerStart` after session restoration. Run once in a fresh loopback Fabric world with `currentSeries=customlife`.

The expected marker is `CUSTOM_LIFE_TRADERS_PASS`. The probe starts a rotation containing both Time Dilation and Simple Traders, checks that changing ownership preserves the trader activation and cooldown, and checks cleanup against an entity tagged by the Simple Life preset. It creates its own trader and llama to exercise the cleanup path.


## Secret Tasks and Size Shifting probes

The [Secret Tasks](verification/CustomSecretTasksProbe.java) and [Size Shifting](verification/CustomLifeSizeShiftingProbe.java) fixtures run on fresh Fabric 26.4 worlds. Put each fixture in the Java package it declares and call its `start(server)` after `currentSession.restoreTwists(server)` in a disposable checkout. Run one fixture per world. The expected markers are `CUSTOM_SECRET_TASKS_PASS` and `CUSTOM_LIFE_SIZE_SHIFTING_PASS`.


## Sponsor Games, Snails and Callback probes

[CustomLifeSponsorsProbe.java](verification/CustomLifeSponsorsProbe.java) exercises a combined profile on Fabric 26.4 with a server-side player fixture. Wire it from `Events.onServerStart` after session restoration and start a fresh disposable world twice. The expected markers are `CUSTOM_LIFE_SPONSORS_STARTED` and `CUSTOM_LIFE_SPONSORS_RECOVERED`. It checks that a placed block is remembered, actual package delivery, frozen descent and snail motion on pause, snail identity across reload, and recovery and cleanup of both mechanics.

In a separate fresh world, use [CustomLifeCallbackProbe.java](verification/CustomLifeCallbackProbe.java) in the same hook. The expected marker is `CUSTOM_LIFE_CALLBACK_PASS`. It advances the logical clock to verify rotation ramp-up, the concurrency cap, the cutoff, and retention of the completed state on reload.


## Soulmate Bond probe

[CustomLifeSoulmatesProbe.java](verification/CustomLifeSoulmatesProbe.java) uses three server-side player fixtures in a fresh Fabric 26.4 world. Add its startup hook after session restoration. The expected marker is `CUSTOM_LIFE_SOULMATES_PASS`. It checks pairing, health sharing, the partner PvP rule, reload, and one Boogeyman credit for a kill that causes a linked death.

## Online runtime probe

Copy [CustomLifeOnlineObjectivesProbe.java](verification/CustomLifeOnlineObjectivesProbe.java) into the events package and call its `start(server)` after session restoration. Use a fresh loopback Fabric 26.4 world with `currentSeries=customlife`, `online-mode=false`, `white-list=false` and `network-compression-threshold=-1`. It connects headless clients over the Minecraft network protocol and checks randomized count starts, timed objective assignments and death rewards, Final Life tiers, Winter, voting and wildcard interactions. Look for `CUSTOM_LIFE_ONLINE_OBJECTIVES_PASS` and `CUSTOM_LIFE_RUNTIME_PRESETS_PASS`. The second marker covers the Limited Life gift, Final Life tiers, Nice Life voting and Red Winter, and Wild Life Hunger and Mob Swap adapters. Client rendering is part of playtesting.

## Executor GUI probe

Copy [CustomLifeEditorProbe.java](verification/CustomLifeEditorProbe.java) into the events package and call its `start(server)` after session restoration. Use a fresh loopback Fabric 26.4 world with `currentSeries=customlife`, `online-mode=false`, `white-list=false` and `network-compression-threshold=-1`. Headless clients send the GUI's packets. The expected marker is `CUSTOM_LIFE_EDITOR_PASS`, with a `CUSTOM_LIFE_EDITOR_OK` line per scenario. It checks authorization, stale and invalid drafts, previews and their warnings, the offered ownership values, reopening, the executor choices, encounter cancellation and applying under a preset. Screen rendering is part of playtesting.

## Phase 4B handoff

Phase 4B is [PR #33](https://github.com/DanielSimonsen90/LifeSeries/pull/33), starting from `feature/custom-life` at `f2c7a1c1` (the Phase 4A merge).

**Scope.** The runtime bindings above, capped rotation, objective activation modes, live ownership migration, and session start, pause, restart and end. The bindings follow the gameplay rules in the [roadmap](CUSTOM_LIFE_REFACTOR.md#phase-2-approved-gameplay-rules). Settings and defaults introduced here are described in the sections above.

### Verification

Commit `9a6a8a2b` left truncated tool output in `ModifiableText.java`, so no commit from it through `2075681f` compiles. The server probe results reported in PR #33 cannot be reproduced from those commits. The file is restored, and the following was run on the restored source:

- All nine standalone smoke tests passed on JDK 25. The CI smoke workflow runs eight of them and omits `TwistPersistenceSmokeTest`.
- `compileJava` passed for Fabric 26.4, 26.3, 26.1 and 1.21.11.
- `compileJava` failed for Fabric 1.21 and 1.20 in superpower and sponsor reward files that this phase does not change. The [Phase 4A integration build](https://github.com/DanielSimonsen90/LifeSeries/actions/runs/52350497620) failed on the same targets.
- All nine Custom Life server probes passed on a local Fabric 26.4 server, with every expected marker.
- The Phase 3 [legacy preset probe](verification/README.md) on Fabric 1.21.11 passed the scoreboard checks for all eleven presets and the linked death check, then failed at `online substitute resolves as partner`. It fails the same way on `feature/custom-life`. The scenarios after that check did not run.

The local compile and server runs skipped `kspKotlin`, which fails on the development machine before any Java is compiled. Server runs used an empty directory in place of its output.

### Follow-up

The open items from this run were closed in Phase 0:

- The substitute partner failure was an outdated fixture: the linked death respawns the second player as a new object. Double Life was not at fault.
- `main`'s Sponsor Games changes are merged, and Fabric 26.4, 26.3, 26.1, 1.21.11, 1.21 and 1.20 compile.
- The legacy preset probe passes to the end on Fabric 1.21.11, and every Custom Life server probe passes on Fabric 26.4.

### Next slice

Phase 4C: earned abilities, Trivia and the In-Between.
