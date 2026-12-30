# Command guards by twist

A series is a preset of twists. Commands ask whether a twist is enabled, never which series is selected.

## Steps

1. `seasons/twist/TwistIds.java`: one place for twist ids.
2. `Season.hasTwist(id)`: each preset declares `twists()`. Custom Life answers from its profile.
3. Command classes: guard with `hasTwist`, with a banned text naming the twist.
4. Route commands that call a legacy object to the Custom Life twist:
   - `/soulmate` → `CustomLifeSoulmates`
   - `/nicelist`, `/naughtylist`, `/vote` → `CustomLifeVoting`
   - `/snail control` → `CustomLifeSnails`
   - `/hunger`, `/mobswap` → `CustomLifeHunger`, `CustomLifeMobSwap`
   - `/trivia bot spawn` → `CustomLifeTriviaBots`
   - `/nicelife` → night controls that also work without the Nice Life season object
5. Resend command trees after a profile is applied.
6. Compile.

## Left alone

- Gameplay and client `isSeason` checks outside commands.
- `/boogeyman finalLife`: only the Final Life manager implements it.
- "No season selected" guards.
