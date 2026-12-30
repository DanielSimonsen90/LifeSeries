# Server probes

The fixtures in this folder run on a real Fabric server, in a disposable copy of the project. See [Custom Life](../custom-life.md) for the behavior they check. Probes that join headless clients record the mod as installed for the players who need it, since a headless client cannot complete the handshake.

## Legacy preset probe

`LegacyPresetProbe.java` is a server-side regression fixture for Fabric 1.21.11 with Carpet. Run it in a disposable checkout and world. It changes the preset, game rules, session state, and player data, then stops the server. No client or GitHub Actions run is required.

1. In a disposable checkout, copy `docs/verification/LegacyPresetProbe.java` into `src/main/java/net/mat0u5/lifeseries/events/`.
2. In `Events.onServerStart`, add `LegacyPresetProbe.start(server);` immediately after `currentSession.restoreTwists(server);`.
3. Configure the local Fabric server run directory, `versions/1.21.11-fabric/run`, with a fresh flat world and the following `server.properties`. Set up the Minecraft server EULA for that run directory before starting.

   ```properties
   server-ip=127.0.0.1
   online-mode=false
   level-type=minecraft:flat
   level-name=legacy-test
   view-distance=3
   simulation-distance=3
   ```

4. Run `GRADLE_ONLY_IMPORTANT_FABRIC=true ./gradlew :1.21.11-fabric:runServer`. The loader's runtime dependencies include Carpet for this target.
5. Check the server output for `LEGACY_PRESET_PROBE_PASS`. The probe also reports the individual scenarios it exercised. `LEGACY_PRESET_PROBE_FAILED` is followed by the first failing assertion and stack trace.

The fixture creates a local Garden trivia pack from the bundled questions. It uses server ticks and advances the session clock for time-based assertions. It exercises gameplay through server-side entry points with two fake players. The Wild Life Sponsor Games scenario covers package delivery, recipient cooldowns, opening a landed package, cleanup, and sponsor memory across a reload and a reset, and reports `LEGACY_SPONSOR_GAMES_TESTED`. Client presentation and full supported-target compilation are separate release checks.

## Custom Life probes

### Earned Abilities probe

Copy [CustomLifeAbilitiesProbe.java](CustomLifeAbilitiesProbe.java) into `src/main/java/net/mat0u5/lifeseries/events/` in a disposable checkout. Call `CustomLifeAbilitiesProbe.start(server);` after `currentSession.restoreTwists(server)`. Run a fresh Fabric 26.4 world twice with `currentSeries=customlife`. The expected markers are `CUSTOM_LIFE_ABILITIES_STARTED` and `CUSTOM_LIFE_ABILITIES_RECOVERED`. The second run checks the restored cooldowns, then switches to Final Life and checks its prevention order and that it saves no cooldowns. The lethal-hit check is compiled only on 26.3 and older, so also run the probe on Fabric 26.3.

### Superpowers probe

Copy [CustomLifeSuperpowersProbe.java](CustomLifeSuperpowersProbe.java) into `src/main/java/net/mat0u5/lifeseries/events/` in a disposable checkout. Call `CustomLifeSuperpowersProbe.start(server);` after `currentSession.restoreTwists(server)`. Run a fresh Fabric 26.4 world twice with `currentSeries=customlife`. The expected markers are `CUSTOM_LIFE_SUPERPOWERS_STARTED` and `CUSTOM_LIFE_SUPERPOWERS_RECOVERED`. The second run checks the restored assignments and cooldowns, then switches to Final Life and Wild Life. It disables the twist rather than rotating it out, and does not cover client screens or sounds.

### Trivia Bot probe

[CustomLifeTriviaProbe.java](CustomLifeTriviaProbe.java) uses server-side player fixtures. Wire its `start(server)` after session restoration in a disposable checkout and run a fresh Fabric 26.4 world twice with `currentSeries=customlife`. The expected markers are `CUSTOM_LIFE_TRIVIA_STARTED` and `CUSTOM_LIFE_TRIVIA_RECOVERED`. It does not cover the client screens.

### In-Between probe

[CustomLifeInBetweenProbe.java](CustomLifeInBetweenProbe.java) connects headless clients over the network protocol. Wire its `start(server)` after session restoration in a disposable checkout and run a fresh flat Fabric 26.4 world twice with `currentSeries=customlife`, `online-mode=false`, `white-list=false` and `network-compression-threshold=-1`. The expected markers are `CUSTOM_LIFE_IN_BETWEEN_STARTED` and `CUSTOM_LIFE_IN_BETWEEN_RECOVERED`. The second run checks an open shared visit after the restart, then Final Life's Summon pair. It does not cover client screens.

### Mixed profile

Use a disposable world on the current Fabric target. Stage this profile as described in [Profiles](../custom-life.md#profiles).

```properties
schema=1
revision=1
id=runtime-test
rotation.enabled=true
rotation.maxConcurrent=1
ownership.count_based_lives=PERSISTENT
ownership.time_dilation=ROTATING
setting.count_based_lives.default_lives=whole:4
```

1. Apply the profile using the current saved revision, or revision zero for a fresh world. Select it with `/lifeseries setSeries customlife confirm` and run `/session start`. An unassigned player should receive four lives. The world rate should start at 10 and rise toward 30 over five minutes of active session time.
2. Pause and verify the rate returns to its pre-activation value. Resume and verify the curve continues. Repeating the only eligible rotation entry should keep the existing activation.
3. While running, stage `rotation.enabled=false` and change Time Dilation ownership to `PERSISTENT`. Apply against the saved revision. Its curve should continue from the same point. Then disable Time Dilation and verify the prior rate returns.
4. Save and reopen an active world. The session should recover paused with the saved profile and scoreboard. Resume and verify the restored twist selection. End the session and verify cleanup, then switch to an existing preset and verify its ordinary start.

The initial rotation interval uses the existing five-minute Callback default. Custom Life uses the 10–30 tick-rate curve for this binding. Preset Time Dilation still runs its own weather, audiovisual and finale behavior.

### Repeatable server probe

In a disposable checkout, copy [CustomLifeRuntimeProbe.java](CustomLifeRuntimeProbe.java) into `src/main/java/net/mat0u5/lifeseries/events/`. Call `CustomLifeRuntimeProbe.start(server);` at the end of `Events.onServerStart` after session restoration. Use a fresh loopback Fabric world with `currentSeries=customlife` in the Life Series main config. Run the server twice against the same world. The expected markers are `CUSTOM_LIFE_FIRST_START_PASS` and `CUSTOM_LIFE_RESTART_PASS`.

### Objective and time-score probe

Copy [CustomLifeObjectiveTimeProbe.java](CustomLifeObjectiveTimeProbe.java) into the same events directory in a disposable checkout. Call `CustomLifeObjectiveTimeProbe.start(server);` at the end of `Events.onServerStart` after session restoration. Use a fresh loopback Fabric world with `currentSeries=customlife` and run the server three times against that world. The expected markers are `CUSTOM_LIFE_OBJECTIVES_STARTED`, `CUSTOM_LIFE_TIME_STARTED`, `CUSTOM_LIFE_TIME_RECOVERED` and `CUSTOM_LIFE_LIMITED_LIFE_PRESET_PASS`.

The probe checks Executor Choice with Count-Based Lives, Combined with Time-Based Lives, scheduled Society activation, restart and reload, score isolation, offline ticking, and the difference between manual and queued pauses. The final run checks the time-score penalty for an offline Boogeyman and Limited Life's existing scoreboard and offline cadence. The online probe below covers the actual joins, assignments and gameplay consequences.

### Simple Traders probe

Copy [CustomLifeTradersProbe.java](CustomLifeTradersProbe.java) into the same events directory in a disposable checkout. Call `CustomLifeTradersProbe.start(server);` at the end of `Events.onServerStart` after session restoration. Run once in a fresh loopback Fabric world with `currentSeries=customlife`.

The expected marker is `CUSTOM_LIFE_TRADERS_PASS`. The probe starts a rotation containing both Time Dilation and Simple Traders, checks that changing ownership preserves the trader activation and cooldown, and checks cleanup against an entity tagged by the Simple Life preset. It creates its own trader and llama to exercise the cleanup path.

### Secret Tasks and Size Shifting probes

The [Secret Tasks](CustomSecretTasksProbe.java) and [Size Shifting](CustomLifeSizeShiftingProbe.java) fixtures run on fresh Fabric 26.4 worlds. Put each fixture in the Java package it declares and call its `start(server)` after `currentSession.restoreTwists(server)` in a disposable checkout. Run one fixture per world. The expected markers are `CUSTOM_SECRET_TASKS_PASS` and `CUSTOM_LIFE_SIZE_SHIFTING_PASS`.

### Sponsor Games, Snails and Callback probes

[CustomLifeSponsorsProbe.java](CustomLifeSponsorsProbe.java) exercises a combined profile on Fabric 26.4 with a server-side player fixture. Wire it from `Events.onServerStart` after session restoration and start a fresh disposable world twice. The expected markers are `CUSTOM_LIFE_SPONSORS_STARTED` and `CUSTOM_LIFE_SPONSORS_RECOVERED`. It checks that a placed block is remembered, actual package delivery, frozen descent and snail motion on pause, snail identity across reload, and recovery and cleanup of both mechanics.

In a separate fresh world, use [CustomLifeCallbackProbe.java](CustomLifeCallbackProbe.java) in the same hook. The expected marker is `CUSTOM_LIFE_CALLBACK_PASS`. It advances the logical clock to verify rotation ramp-up, the concurrency cap, the cutoff, and retention of the completed state on reload.

### Soulmate Bond probe

[CustomLifeSoulmatesProbe.java](CustomLifeSoulmatesProbe.java) uses three server-side player fixtures in a fresh Fabric 26.4 world. Add its startup hook after session restoration. The expected marker is `CUSTOM_LIFE_SOULMATES_PASS`. It checks pairing, health sharing, the partner PvP rule, reload, and one Boogeyman credit for a kill that causes a linked death.

### Online runtime probe

Copy [CustomLifeOnlineObjectivesProbe.java](CustomLifeOnlineObjectivesProbe.java) into the events package and call its `start(server)` after session restoration. Use a fresh loopback Fabric 26.4 world with `currentSeries=customlife`, `online-mode=false`, `white-list=false` and `network-compression-threshold=-1`. It connects headless clients over the Minecraft network protocol and checks randomized count starts, timed objective assignments and death rewards, Final Life tiers, Winter, voting and wildcard interactions. Look for `CUSTOM_LIFE_ONLINE_OBJECTIVES_PASS` and `CUSTOM_LIFE_RUNTIME_PRESETS_PASS`. The second marker covers the Limited Life gift, Final Life tiers, Nice Life voting and Red Winter, and Wild Life Hunger and Mob Swap adapters. Client rendering is part of playtesting.

### Executor GUI probe

Copy [CustomLifeEditorProbe.java](CustomLifeEditorProbe.java) into the events package and call its `start(server)` after session restoration. Use a fresh loopback Fabric 26.4 world with `currentSeries=customlife`, `online-mode=false`, `white-list=false` and `network-compression-threshold=-1`. Headless clients send the GUI's packets. The expected marker is `CUSTOM_LIFE_EDITOR_PASS`, with a `CUSTOM_LIFE_EDITOR_OK` line per scenario. It checks authorization, stale and invalid drafts, previews and their warnings, the offered ownership values, reopening, the executor choices, encounter cancellation, applying under a preset, and who is disconnected or refused for not having the client mod. Screen rendering is part of playtesting.
