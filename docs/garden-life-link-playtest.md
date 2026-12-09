# Life Link playtest
Assign with /superpower set mizbattt life_link; needs two real players.
- Aim at a player within 16 blocks and press power key to form a link. Sneak+key changes partner after 300 seconds (5 minutes). One link per participant. No consent prompt.
- Dormant beyond configured range or in another dimension. Owner death/disconnect/reassignment clears selection; partner death/disconnect suspends it.
- Healing hug: both crouch and touch (0.12-block horizontal collision tolerance); after one second and every second thereafter both heal 1 HP and heart particles appear. No passive or mirrored healing.
- Watchful protection: owner must aim directly at partner's hitbox within link range with unobstructed block line of sight. Partner alone receives vanilla Resistance I, refreshed for 15 ticks; expires within 0.75 seconds of looking away. No unconditional damage reduction.
- Dash toward partner with power key, LOS required, 15-second primary cooldown.
- Emergency guard: while connected, if either alive player has <=3 hearts, pool and redistribute their current health equally, bounded by each maximum. No health creation, absorption, or attacker slow. Does not trigger if equal or no useful redistribution. 60-second shared cooldown; cannot rescue a player killed outright. Guard and partner change cooldowns use secondary sound.
- Green tether and owner actionbar: distance / Healing hug / Protecting / Dormant, dash and guard timers.
- Test health conservation, unequal max health, cooldown, lethal hits, direct aim and obstacles, hug interruption, dash and bond lifecycle. No compile/runtime verification yet.

- Bedtime: while either bonded player is sleeping, the other stands on either half of their bed and repeatedly crouches. Each accepted press advances daylight by 200 ticks, capped at 4 presses per second. Uses vanilla time command (world-wide daylight); does not increase server tick rate. If either player is injured, repeated presses heal both at the normal hug rate with heart particles; sleeping player need not crouch. Test bed halves, wake-up, stopping spam, and daylight behavior with sleep settings.
