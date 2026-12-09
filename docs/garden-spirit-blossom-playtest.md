# Spirit Blossom playtest

Assign `/superpower set <player> spirit_blossom`. The power key calls one spirit based on the current situation. No unlocks and no manual reroll. First matching condition wins:

| Priority | Condition | Spirit | Effect |
|---|---|---|---|
| 1 | Burning or in lava | Dragon | Continuous extinguish, Fire Resistance, Speed II |
| 2 | Falling more than two blocks, not riding or in water | Cat | Night Vision, Speed I, adaptive Feather Falling I–IV |
| 3 | In water | Axolotl | Refill air, Water Breathing, Dolphin's Grace |
| 4 | Received damage within eight seconds | Beegs | Normal tame wolf named Beegs, 2 hearts of healing, Resistance I |
| 5 | No sky visibility and at least eight blocks below local surface | Phantom | Night Vision, up to 6s Invisibility |
| 6 | Otherwise | Fox | Speed II, Jump Boost II |

Default duration 30s, shared cooldown 45s after expiration. Effects and the actionbar timer travel across dimensions; Beegs uses vanilla wolf movement and is dismissed at expiration. Beegs is mortal and uses vanilla wolf behavior (not a shield); damage directly attributed to his summoner (including arrows) is blocked, but other players, mobs and environmental damage remain dangerous; cherry blossom particles on owner and wolf. Other spirits use distinct particle motifs rather than actual mobs or custom models. All power effects respect the existing potion blacklist. Damage window, duration, cooldown and Beegs healing are configurable.

The dedicated lower-right HUD shows a pixel-art spirit icon, name and Ready / Active / Cooldown status. The server sends state changes immediately on tick and a one-second heartbeat; the client hides stale data after three seconds. During cooldown the icon previews the next contextual spirit. During activation it stays on the summoned spirit. The existing active actionbar remains unchanged.

Cat keeps normal falling speed and does not change equipment. A downward collision ray measures the remaining drop; the accumulated fall distance plus the remaining drop determines the virtual Feather Falling level (I up to 8 blocks, II up to 16, III up to 24, IV above 24). The highest level during a descent is retained until landing. Ordinary fall damage is reduced by 12% per level before vanilla armor/enchantments; this stacks with existing gear and is not guaranteed immunity. The active actionbar displays the current level. Night Vision and Speed I last 30s.

## Tests

- Before activating, enter each context and verify the icon/name matches the spirit actually summoned. Test priority overlaps, recent damage expiry, cooldown countdown, and active icon staying fixed.
- Verify HUD clears on power removal, disconnect, season change and stolen power; verify it returns correctly on reassignment.

- Activate on safe surface: Fox. Verify speed/jump, timer, cooldown and no reroll.
- Take nonfatal damage, then activate within 8s: Beegs. Verify real tamed wolf, name, particles, healing and resistance. Verify the summoner's melee and projectile attacks cannot hurt Beegs; other damage still can. Verify ordinary wolves are unaffected.
- Activate while burning/in lava: Dragon. Check priority over recent damage. Stay in lava briefly, exit, and verify that fire is repeatedly cleared throughout the 30s duration.
- Activate while falling from height: Cat. Check Night Vision and Speed I, ordinary falling speed, adaptive protection at different heights, no changes to boots, and no fall protection after expiry. Large falls can still be lethal.
- Activate underwater: Axolotl. Check air refill, breathing and Dolphin's Grace (no regeneration).
- Activate deep under surface: Phantom. Check night vision, brief invisibility; verify ordinary surface structures don't normally trigger it.
- Test death, disconnect, dimension transfer, reset, reassignment, stolen powers and expiry. Check summoned wolf is removed, including after leaving and returning to its chunk.
- Verify Beegs cannot feed Bloodlust and normal pets remain untouched. Existing effects must not be overwritten when initially activating.
- Build the intended Minecraft/loader target. Compilation and runtime testing pending.
