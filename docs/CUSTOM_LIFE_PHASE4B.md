# Custom Life runtime verification

Custom Life supports Count-Based Lives or Time-Based Lives. Time Dilation, Size Shifting and Simple Traders can run as persistent or rotating twists. Either lives system can enable Boogeyman and Secret Society. The executor can save profiles with future bindings while using a legacy preset. Custom Life validates those bindings before starting a session.

## Count-Based Lives

Use `setting.count_based_lives.default_lives` for a fixed starting value. To roll from an inclusive range, set both `setting.count_based_lives.random_min_lives` and `setting.count_based_lives.random_max_lives`. A roll occurs when a player needs a starting score. Applying a different range leaves existing scores in place.

## Time-Based Lives

Set `ownership.time_based_lives=PERSISTENT` in place of Count-Based Lives. The starting balance, death penalty and qualifying kill reward are in seconds. Override them with `setting.time_based_lives.time_default`, `setting.time_based_lives.time_death` and `setting.time_based_lives.time_kill`. Time scores are stored separately from count scores. Change the lives system between sessions, and set `setting.time_based_lives.tick_offline_players=true` to charge offline players during active play.

## Objectives

Set `ownership.boogeyman=PERSISTENT` and/or `ownership.secret_society=PERSISTENT` with either lives system. Both use the objective start minutes from the Custom Life season config and advance on active session time.

Time-Based Lives uses the Limited Life color-tier punishment for both objectives. Boogeyman cure kills use `setting.time_based_lives.time_death_boogeyman` and `setting.time_based_lives.time_kill_boogeyman` in seconds, with Limited Life defaults when omitted.

- `setting.boogeyman.activation_mode=combined` schedules every enabled objective.
- `setting.boogeyman.activation_mode=exclusive` schedules one objective. When both are enabled, `setting.boogeyman.choice=boogeyman` or `secret_society` selects which one. Boogeyman is the default in that case.
- `setting.boogeyman.activation_mode=executor_choice` waits for `/custom-life objective boogeyman` or `/custom-life objective secret_society`. This is the default mode. The selection is persisted with the profile.

## Secret Tasks

Set `ownership.secret_tasks=PERSISTENT` with either lives system. It can start while Boogeyman and Secret Society wait for Executor Choice. Set the three Secret Keeper buttons and the reward location using `/task changeLocations` before starting. Task administration uses the existing `/task` commands.

Normal Minecraft healing continues. Task rewards restore current health up to the player's maximum. Each full heart of overflow becomes an item reward from the task loot pool. Task failure reduces current health and can kill a player, applying the session's normal death rules. Custom Life applies assignments and outcomes immediately so a pause, disconnect or restart cannot cancel a queued health or item reward. Secret Life keeps its existing health rules and task presentation.

## Size Shifting

Set `ownership.size_shifting=PERSISTENT` or `ROTATING` on Minecraft 1.21.2 or newer. Holding sneak shrinks the player and holding jump grows them from the ground or in water if there is room. Sizes stay fixed during a pause. The binding uses its own scale modifier and removes it when disabled so other scale modifiers can remain.

## Simple Traders

Set `ownership.simple_traders=PERSISTENT` or `ROTATING`. Custom Life uses the Simple Life spawn cadence and dirt-based offers. During activation it replaces the vanilla wandering trader spawner. The session clock pauses the spawn cadence, and activation ownership follows the traders and their llamas across chunk unloads. Changing from rotating to persistent preserves the active traders and cooldown. Disabling or rotating away releases the vanilla spawner and removes loaded entities owned by the twist on the next server tick. Entities in unloaded chunks are removed when they next tick.

## Open runtime work

| Area | Work to verify |
| --- | --- |
| Lives and progression | Bind Final Life progression. Compare Custom Life death penalties, kill rewards and gifts against their preset equivalents. |
| Social mechanics | Bind Soulmate Bond and Nice/Naughty voting. Verify Boogeyman and Society assignments and consequences with players, including reward and penalty application for online players. |
| Wildcards and extras | Bind Hunger, Snails, Mob Swap, Callback and Sponsor Games. Verify their resource cleanup and preset behavior. |
| World progression | Bind Winter Progression and Red Winter. Check pause, reload and preset behavior. |

The abilities and Trivia work belongs to [Phase 4C](CUSTOM_LIFE_REFACTOR.md#phase-4-build-custom-life).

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

The probe checks Executor Choice with Count-Based Lives, Combined with Time-Based Lives, scheduled Society activation, restart and reload, score isolation, offline ticking, and the difference between manual and queued pauses. The final run checks the time-score penalty for an offline Boogeyman and Limited Life's existing scoreboard and offline cadence. Player assignments and gameplay consequences need a multiplayer check.


## Simple Traders probe

Copy [CustomLifeTradersProbe.java](verification/CustomLifeTradersProbe.java) into the same events directory in a disposable checkout. Call `CustomLifeTradersProbe.start(server);` at the end of `Events.onServerStart` after session restoration. Run once in a fresh loopback Fabric world with `currentSeries=customlife`.

The expected marker is `CUSTOM_LIFE_TRADERS_PASS`. The probe starts a rotation containing both Time Dilation and Simple Traders, checks that changing ownership preserves the trader activation and cooldown, and checks cleanup against an entity tagged by the Simple Life preset. It creates its own trader and llama to exercise the cleanup path.


## Secret Tasks and Size Shifting probes

The [Secret Tasks](verification/CustomSecretTasksProbe.java) and [Size Shifting](verification/CustomLifeSizeShiftingProbe.java) fixtures run on fresh Fabric 26.4 worlds. Put each fixture in the Java package it declares and call its `start(server)` after `currentSession.restoreTwists(server)` in a disposable checkout. Run one fixture per world. The expected markers are `CUSTOM_SECRET_TASKS_PASS` and `CUSTOM_LIFE_SIZE_SHIFTING_PASS`.
