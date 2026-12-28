# Phase 4A implementation notes

See [the Custom Life roadmap](CUSTOM_LIFE_REFACTOR.md#phase-4-build-custom-life) for the approved gameplay rules and phase boundaries.

## Entry points

- Reuse `TwistSelection`, `TwistDefinition`, and `TwistValidator` for ownership and dependency/conflict semantics. Keep the profile schema and validation independent of client UI classes.
- Inspect `SeasonChanger`, `SeasonConfig`, and the session setup before choosing where profile selection is loaded and applied. Existing preset entry points must remain usable with old configuration and worlds.
- Keep persisted configuration and world checkpoints separate. A profile describes desired configuration. The session checkpoint records runtime progress. Reuse the transition coordinator when changing a running setup.
- Expose server operations for listing, reading, validating and applying profiles. Phase 4B wires production twist composition, and Phase 4D adds the executor GUI.

## Verification fixtures

Use one minimal valid profile and a legacy world with no Custom Life profile. Round-trip the valid profile and reject malformed files, unsupported versions, unknown twist IDs, invalid setting values, unsatisfied dependencies, conflicting ownership and stale edits. Retain the last valid profile if parsing, validation, application or persistence fails. Reopen the legacy world and verify that preset selection and existing saved data still load.
