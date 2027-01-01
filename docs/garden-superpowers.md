# Garden superpowers

Integration branch: `main` (the former `garden-superpowers` branch was merged). Each new power is developed and playtested in a separate PR. No unfinished power is assignable or randomly rolled. Preserve existing enum ordinals. Enable each Garden entry in `isGardenImplemented()` only when its factory is available. Random Garden powers are opt-in; manual `/superpower set` and `/superpower force` remain available for implemented powers. Persistent player presets are deferred until powers exist.

## Sequence

1. Checkpoint — two-stage recall; no inventory/world rollback or resurrection; safe destination.
2. Fallen Angel — random Angel/Demon transformation; finite effects.
3. Bloodlust — kill-fed decaying meter; avoid summon/farm exploits.
4. Spirit Blossom — context-sensitive spirits; Beegs is a normal allied wolf with cherry particles; dragon/fire, cat/fall, phantom/cave, axolotl/water, fox/mobility.
5. Dungeon Master — personally killed mob types unlock summons; exclude bosses by default; one companion, no drops; custom mob behaviours.
6. Egguh — safe temporary egg sanctuary, randomized supply chest; preserve world blocks, handle occupants and crash cleanup.
7. Life Link — one linked player, mutual survival benefits, range and cooldown; multiplayer testing.
8. Wildheart — portable Bond Energy from animal care and exploration; four selectable survival abilities; no summons or animal combat.

## Acceptance for each power

Use existing keybind, commands, config and server-authoritative lifecycle. Keep state per owner, validate targets and cooldowns server-side, test death, disconnect, reassignment, wildcard reset, dimension changes, and Mimicry. Respect version preprocessing and loader compatibility. Build the actual modpack target before playtesting. Keep balance values configurable. No placeholders exposed to players.

## Baseline checks

Original IDs remain unchanged; commands and random pool exclude unfinished entries; original distribution unchanged by default; empty random pool does not crash. Garden random-roll toggle is present in Wild Life settings. No powers implemented in this PR.
