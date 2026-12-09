# Bloodlust playtest

Assign `/superpower set <player> bloodlust`. Always active while alive and in survival; starts at 50%, decays 2 percentage points/minute, hostile kill +5, other mob +3 (capped at 10 points/minute), justified player/boogey kill +35. Frenzy heals one heart on credited hostile/player kills while already at 80% or above. No active-key cost or sacrifice item; key refreshes HUD. Configurable decay, gains and healing. Passive cap and tiers fixed for first playtest.

Tiers: [0,20) Weakness I, Slowness I, Hunger I; [20,40) Weakness I; [40,60) neutral; [60,80) Strength I, Speed I, Resistance I; [80,100] Strength II, Speed I, Resistance I, kill healing. Meter and effects persist across dimensions; meter retained across death and disconnect while assignment exists, decay paused when ineligible. Reassignment resets meter. No disk persistence. Excludes tamed pets, non-mobs, snails, trivia bots and entities tagged garden_summon (future Garden summons must use this tag).

Ten hostile kills add 50 percentage points before decay. Existing saved configs may still contain the former +15 value; reset hostile gain to 5 and decay to 2 before testing.

## Tests
- Kill hostile/passive mobs with melee and projectiles; inspect meter and decay.
- Wait through all tiers; check potion effects and HUD. Adjust decay in settings to accelerate tests.
- Verify passive cap, no healing from passive mobs, frenzy kill healing.
- Verify no gain for tamed pets or special entities; check existing potion effects on tier transitions.
- Check death, respawn, disconnect, dimension transfer, reset, reassignment, Mimicry and wildcard shutdown.
- Multiplayer later: verify permitted player kills and no reward for unjustified kills.
- Build target Minecraft/loader; runtime and build verification pending.
