# Custom Life runtime verification

Custom Life can run persistent Count-Based Lives or Time-Based Lives and persistent or rotating Time Dilation. Count profiles can also enable Boogeyman and Secret Society. The executor can save profiles with future bindings while using a legacy preset. Custom Life validates those bindings before starting a session.

## Time-Based Lives

Set `ownership.time_based_lives=PERSISTENT` in place of Count-Based Lives. The starting balance, death penalty and qualifying kill reward are in seconds. Override them with `setting.time_based_lives.time_default`, `setting.time_based_lives.time_death` and `setting.time_based_lives.time_kill`. Time scores are stored separately from count scores. Change the lives system between sessions, and set `setting.time_based_lives.tick_offline_players=true` to charge offline players during active play.

## Objectives

Set `ownership.boogeyman=PERSISTENT` and/or `ownership.secret_society=PERSISTENT` with Count-Based Lives. Both use the objective start minutes from the Custom Life season config and advance on active session time.

- `setting.boogeyman.activation_mode=combined` schedules every enabled objective.
- `setting.boogeyman.activation_mode=exclusive` schedules one objective. When both are enabled, `setting.boogeyman.choice=boogeyman` or `secret_society` selects which one. Boogeyman is the default in that case.
- `setting.boogeyman.activation_mode=executor_choice` waits for `/custom-life objective boogeyman` or `/custom-life objective secret_society`. This is the default mode. The selection is persisted with the profile.

## Open runtime work

| Area | Work to verify |
| --- | --- |
| Lives and progression | Bind randomized count starts and Final Life progression. Compare Custom Life death penalties, kill rewards and gifts against their preset equivalents. |
| Social mechanics | Bind Soulmate Bond, standalone Secret Tasks and Nice/Naughty voting. Verify Boogeyman and Society assignments and consequences with players, including Combined mode and time-score consequences. |
| Wildcards and extras | Bind Size Shifting, Hunger, Snails, Mob Swap, Callback, Sponsor Games and Simple Traders. Verify rotation with multiple eligible entries and resource cleanup when a live profile disables a mechanic. |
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

In a disposable checkout, copy [CustomLifeRuntimeProbe.java](verification/CustomLifeRuntimeProbe.java) into `src/main/java/net/mat0u5/lifeseries/events/`. Call `CustomLifeRuntimeProbe.start(server);` at the end of `Events.onServerStart` after session restoration. Use a fresh loopback Fabric world with `currentSeries=customlife` in the Life Series main config. Run the server twice against the same world. The expected markers are `CUSTOM_LIFE_OBJECTIVES_STARTED`, `CUSTOM_LIFE_TIME_STARTED`, `CUSTOM_LIFE_TIME_RECOVERED` and `CUSTOM_LIFE_LIMITED_LIFE_PRESET_PASS`. The probe verifies Executor Choice, scheduled Society activation, restart and reload, isolation from count scores, offline ticking, and the difference between manual and queued pauses. The Limited Life check covers its existing scoreboard and offline timer cadence. Player assignments and gameplay consequences need a multiplayer check.
