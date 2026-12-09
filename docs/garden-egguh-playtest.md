# Egguh! playtest
Assign with `/superpower set SmolClementine egguh`. Use the superpower key on flat, empty ground; sneak + key dismisses.
- 11-block maximum footprint, nine-block rounded cream/pink egg, south entrance, two lanterns and a mystery chest.
- 30s duration; 120s cooldown after removal. Both configurable.
- All players inside the inner sanctuary receive 1 HP every 2 seconds. Combat involving a player inside is blocked (including outgoing attacks); environmental damage is not blocked.
- Right-click chest from inside: normal vanilla chest menu, filled once at creation. Guests can inspect and take individual stacks. Remaining items drop when the egg disappears. Common 55%, uncommon 30%, rare 13%, very rare 2%.
- Air-only placement; reject uneven terrain, occupied shell, unloaded blocks and other structures. Existing terrain remains the floor.
- Cleanup journal persisted before placement, normal expiry/dismiss/death/dimension/disconnect and restart cleanup when chunks load. Test on a disposable world.
- Block attack event blocks normal mining; explosions, commands, pistons, alternative block destruction and hoppers have not been hardened. No compile/runtime verification performed. Test these before multiplayer use.
- No custom audio or Smokey model yet.

Cooldown sounds: main cooldown completion plays experience orb pickup; secondary abilities play note block pling. Dungeon Master individual summon cooldowns and active special abilities are separate, and Fallen Angel dash has the secondary sound. Mimicry also ticks copied power cooldowns. Test for one sound per transition and no sound on assignment.
