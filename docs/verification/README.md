# Phase 3 legacy gameplay probe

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
