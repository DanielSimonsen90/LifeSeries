# Checkpoint playtest

Assign with `/superpower set <player> checkpoint`. Press the power key on solid safe ground to save; press again within 30 seconds and 128 blocks to recall. Default cooldown is 60 seconds after recall or invalidation. Settings are under Wild Life > Superpowers > Checkpoint.

- Save, move, lose health/hunger, recall: position, rotation, health, food and saturation match saved values; velocity/fall distance reset.
- Verify inventory, blocks, XP, potion effects and lives do not roll back.
- Test expiry and cooldown; failed out-of-range or blocked recall keeps the snapshot until expiration.
- Test obstruction, fluid, fire, missing floor, unloaded chunk, world border and riding; unsafe destinations rejected.
- Die, disconnect, switch dimensions, reset/reassign power or end wildcard while armed; cannot recall stale checkpoint.
- Test copying with Mimicry and compare original owner's independent snapshot.
- Verify original random pool remains unchanged by default and opt-in includes Checkpoint only.
- Build target Minecraft/loader before playtesting; no build or runtime validation has been performed yet.
