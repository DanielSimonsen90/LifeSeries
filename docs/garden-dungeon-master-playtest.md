# Dungeon Master playtest

Assign /superpower set <player> dungeon_master. Personally kill a supported mob in Wild Life while assigned the power to unlock it. Unlocks save per world and player UUID; they survive death, reassignment, and restart. Bosses and Garden summons do not unlock. Open the selection screen with the power key. Locked entries cannot be selected. Summon one companion at a time for 30 seconds; each has a 60-second cooldown after dismissal/expiry. Configurable duration/cooldown; cooldowns are in memory for the current assignment.

The companions are actual vanilla mob entities with vanilla hostile AI disabled and a shared scripted controller. They follow their owner, target supported hostile mobs the owner attacks or is attacked by, and have owner friendly-fire protection. Companion attacks do not target players. No equipment changes. Summon death drops are denied; verify XP separately. No automatic unlocks from companion kills. Companion dies, expires, owner dies/disconnects, changes dimension, loses power, or moves more than 24 blocks away: dismiss. Stale tagged entities discard on load/tick.

| Mob | Ability |
|---|---|
| Blaze | Ranged scripted damage and ignite |
| Creeper | After next attack on owner, 30-tick fuse then hostile mob area damage and explosion particles, no block damage |
| Enderman | Press power again to use the original Teleportation targeting and configured distances, including player swaps |
| Shulker | Ranged levitation attack; press key for 5s Resistance I |
| Skeleton | Ranged scripted damage |
| Slime | Press key to launch upward; one landing protected |
| Spider | Press key nearby to mount/dismount; WASD movement and collision-based wall climbing |
| Vex | Close combat; press key for 8 seconds of temporary flight |
| Witch | Ranged slowness; press key for 2-heart heal |
| Zombie | Melee bodyguard |

Active special abilities have 10s cooldown. Sneak + power key dismisses any companion. Simple attack companions are automatic; pressing the key shows a notice. HUD combines summon duration and ability cooldown. First iteration ranged attacks are simulated damage, not real projectiles; Creeper blast is PvE-only, not a vanilla explosion; Vex flight does not pass through walls. Multiplayer retaliation and native AI/projectiles need design and testing before expanding. 
Test unlock persistence and locked packet rejection, all summons, cooldown independence, friendly fire, no drops/XP, owner damage and attack targeting, expiry, death/disconnect, reset, dimensions, server restart, spider movement, teleport collisions, and ordinary mobs unaffected. Build and runtime verification pending.

## Additional playtest changes
Vex experimental phasing: 8 seconds of flight plus noPhysics, synced client/server without changing gamemode. Tracks collision-free positions and attempts safe exit on expiry; test server movement validation, client collision, expiry inside a wall and dimension/disconnect cleanup. Slime landing cancellation moved to the damage entry point with a one-second grounded grace window. Ground summons now apply gravity during combat and follow, with a jump velocity on obstacle contact. These are not runtime verified.

Vex follow-up: maintain flight on both sides for the entire phasing duration, refresh abilities periodically, and terminate/return to a safe position if the player descends below the world's lower build boundary. All summons now have a glowing outline in their owner's configured Life Series life color using a private scoreboard team; the owner's own team is unchanged. Check red/yellow/green transitions, despawn cleanup, and normal player abilities after phasing.

Enderman now calls the same shared teleport action as Teleportation, including its configured teleport/swap ranges, swap resistance, particles and sounds. No separate destination collision check or fall-distance reset is applied. Dungeon Master keeps its own 10s ability cooldown on success; failed attempts do not consume it. Original Teleportation activation/cooldown and pearl generation remain independent. Test both powers against the same aimed blocks and players; verify failed attempts and original power behaviour.
