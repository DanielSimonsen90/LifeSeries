# Life Link first playtest
Assign to a real player with /superpower set mizbattt life_link. Needs at least two real players; fake players excluded.
- Aim at a player within 16 blocks and press power key to form link. Sneak+key while aiming at a different player switches after 30 seconds. No consent prompt in this first version. One link per participant.
- Link remains selected during separation, and is dormant across dimensions/out of 16-block range. Owner death/disconnect/reassignment clears it; partner death/disconnect suspends it until eligible again.
- Both receive 1 HP every 4 seconds and 10% damage reduction when connected. 25% of actual healing is shared, without recursive sharing or passive-heal multiplication. Healing event timing needs validation.
- Power key dashes toward linked player if in line of sight. 15-second primary cooldown, normal completion sound. Collision-aware vanilla movement; no teleport.
- Shared emergency guard: at <=3 hearts, incoming hit >=2 HP after reduction consumes charge, absorbs up to 4 HP of that hit and gives both Absorption I for 5 seconds. Slows hostile/nonplayer attackers for 2 seconds. 60-second cooldown; no guaranteed death prevention.
- Green particle tether and owner actionbar showing partner, distance, dash and guard timers.
- Test range/dimension/disconnect/death, nonstacking, heal recursion, armor/damage interactions, dash collision and fall damage, cooldowns, mimicry and reassignment.
- No compile or runtime verification yet. Guard currently has no separate completion sound; no literal root immobilization, no disk persistence, no partner consent UI.
