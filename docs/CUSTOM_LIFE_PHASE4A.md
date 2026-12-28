# Phase 4A implementation notes

See [the Custom Life roadmap](CUSTOM_LIFE_REFACTOR.md#phase-4-build-custom-life) for the approved gameplay rules and phase boundaries.

## Entry points

- Reuse `TwistSelection`, `TwistDefinition`, and `TwistValidator` for ownership and dependency/conflict semantics. Keep the profile schema and validation independent of client UI classes.
- Inspect `SeasonChanger`, `SeasonConfig`, and the session setup before choosing where profile selection is loaded and applied. Existing preset entry points must remain usable with old configuration and worlds.
- Keep persisted configuration and world checkpoints separate. A profile describes desired configuration. The session checkpoint records runtime progress. Reuse the transition coordinator when changing a running setup.
- Expose server operations for listing, reading, validating and applying profiles. Phase 4B wires production twist composition, and Phase 4D adds the executor GUI.

## Verification fixtures

Use one minimal valid profile and a legacy world with no Custom Life profile. Round-trip the valid profile and reject malformed files, unsupported versions, unknown twist IDs, invalid setting values, unsatisfied dependencies, conflicting ownership and stale edits. Retain the last valid profile if parsing, validation, application or persistence fails. Reopen the legacy world and verify that preset selection and existing saved data still load.

## Phase 4B handoff

The server world owns the profile repository through `CustomLifeProfileConfig.profiles(server)`. It stores one desired profile and its revision at `<world>/lifeseries/custom-life-profile.properties`, separately from the active session checkpoint. A missing file leaves the preset path intact. The executor command reads a staged profile from `custom-life-profile.staged.properties` beside it. The saved revision is the compare-and-set token. Use zero only to create the first profile.

`CustomLifeProfiles` exposes list, read, validate, and apply. The executor command uses `saveDesired` for configuration while native preset gameplay remains in charge. For a live Custom Life session, wire `apply` to an adapter that applies typed settings and resolves the actual runtime selection, including rotation. `TwistRuntime.applyReversible` gives the adapter a rollback for activation ownership and logical state until the profile file publishes. Settings or other resources changed by the adapter need their own rollback. All runtime work belongs on the server thread.

Count and time lives are the initial profile catalogue. Add ownership, dependencies, conflicts and typed setting rules alongside each runtime binding. Keep session start and active rotation selection in Phase 4B. Continue using the separate world checkpoint for running state.

The 26.4 command tree requires serializable arguments, suggestions and permission predicates. Context-dependent Dungeon Master, Egguh and player-only superpower checks therefore run at execution, while the serializable season and administrator checks stay on the command tree. Some contextual commands can appear in suggestions before an executor or player qualifies to run them.
