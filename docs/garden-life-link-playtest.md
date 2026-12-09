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

- Bedtime: either sleeping player can be supported by the other crouch-spamming on their bed. Each crouch refreshes a 1.25-second acceleration window; the direct overworld clock advances by up to 39 extra ticks per server tick (40x at 20 TPS, approximately 15 seconds per full night). Stops at dawn; no server tick-rate changes. Both heal 1 HP per second if either is injured. Bed contact uses actual feet height and horizontal overlap. Test both directions, HUD status, sunrise and cessation after stopping.
