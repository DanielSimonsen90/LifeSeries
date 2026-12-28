# Custom Life runtime verification

The current production bindings are persistent Count-Based Lives and persistent or rotating Time Dilation. Time-Based Lives and the objective scheduler still require production bindings. The executor can save profiles with future bindings while using a legacy preset. Custom Life validates those bindings before starting a session.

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

In a disposable checkout, copy [CustomLifeRuntimeProbe.java](verification/CustomLifeRuntimeProbe.java) into `src/main/java/net/mat0u5/lifeseries/events/`. Call `CustomLifeRuntimeProbe.start(server);` at the end of `Events.onServerStart` after session restoration. Use a fresh loopback Fabric world with `currentSeries=customlife` in the Life Series main config. Run the server twice against the same world. The expected markers are `CUSTOM_LIFE_FIRST_START_PASS` and `CUSTOM_LIFE_RESTART_PASS`. The probe writes and applies test profiles, changes a test player's scoreboard entry, and stops the server on each run.

The probe checks profile application, a mixed session, a pause and resume, an ownership migration without resetting activation state, checkpoint and score recovery, and rate restoration on stop. Run the preset comparison and objective tests separately as their bindings land.
