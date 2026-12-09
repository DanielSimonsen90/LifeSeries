# Spirit Blossom playtest

Assign `/superpower set <player> spirit_blossom`. The power key calls one spirit based on the current situation. No unlocks and no manual reroll. First matching condition wins:

| Priority | Condition | Spirit | Effect |
|---|---|---|---|
| 1 | Burning or in lava | Dragon | Continuous extinguish, Fire Resistance, Speed II |
| 2 | Falling more than two blocks, not riding or in water | Cat | Reset fall distance, Slow Falling |
| 3 | In water | Axolotl | Refill air, Water Breathing, Dolphin's Grace |
| 4 | Received damage within eight seconds | Beegs | Normal tame wolf named Beegs, 2 hearts of healing, Resistance I |
| 5 | No sky visibility and at least eight blocks below local surface | Phantom | Night Vision, up to 6s Invisibility |
| 6 | Otherwise | Fox | Speed II, Jump Boost II |

Default duration 30s, shared cooldown 45s after expiration. Effects and the actionbar timer travel across dimensions; Beegs uses vanilla wolf movement and is dismissed at expiration. Beegs is mortal and uses vanilla wolf behavior (not a shield); cherry blossom particles on owner and wolf. Other spirits use distinct particle motifs rather than actual mobs or custom models. All power effects respect the existing potion blacklist. Damage window, duration, cooldown and Beegs healing are configurable.

## Tests

- Activate on safe surface: Fox. Verify speed/jump, timer, cooldown and no reroll.
- Take nonfatal damage, then activate within 8s: Beegs. Verify real tamed wolf, name, particles, healing and resistance. Verify ordinary wolves are unaffected.
- Activate while burning/in lava: Dragon. Check priority over recent damage. Stay in lava briefly, exit, and verify that fire is repeatedly cleared throughout the 30s duration.
- Activate while falling from height: Cat. Check that landing is safe.
- Activate underwater: Axolotl. Check air refill, breathing and Dolphin's Grace (no regeneration).
- Activate deep under surface: Phantom. Check night vision, brief invisibility; verify ordinary surface structures don't normally trigger it.
- Test death, disconnect, dimension transfer, reset, reassignment, stolen powers and expiry. Check summoned wolf is removed, including after leaving and returning to its chunk.
- Verify Beegs cannot feed Bloodlust and normal pets remain untouched. Existing effects must not be overwritten when initially activating.
- Build the intended Minecraft/loader target. Compilation and runtime testing pending.
