# Custom Life release playtest

Hand playtest for Phase 5. Mark each line ✅ or ❌ and add what you saw next to a ❌. Use a disposable world.

## Setup

- ⬛ Server and clients on Fabric 26.4 with the jar from `versions/26.4-fabric/build/libs`.
- ⬛ One executor (op) and two other players. Three players are needed for Summon.
- ⬛ One client without the mod, for the last section.

## Existing presets

For each preset: `/lifeseries setSeries <id> confirm`, `/session start`, kill a player, `/session stop`.

- ⬛ Third Life: starting lives, colors and death penalty as before.
- ⬛ Last Life: random lives, `/givelife`, Boogeyman.
- ⬛ Double Life: pairs are assigned, linked damage, one kill credit.
- ⬛ Limited Life: the clock runs, deaths and kills change time.
- ⬛ Secret Life: tasks assigned, succeed and fail.
- ⬛ Wild Life: a wildcard starts, Sponsor Games delivers a package, `/superpower guide`, Dungeon Master summon suggestions.
- ⬛ Past Life: both objectives, executor choice.
- ⬛ Nice Life: snow, vote, a bot visits at night.
- ⬛ Final Life: death realm, pick an ability, use it, Summon.
- ⬛ Real Life and Simple Life: starts, and Simple Life traders trade dirt.

## Garden Life

Commands are under `/garden-event` (see `docs/garden-event-api.md`).

- ⬛ `session start doublelife` with an even number of players: pairing, Boogeyman, pause and resume, finale border.
- ⬛ `session start lastlife` with an odd number: random lives, Boogeyman, finale border.
- ⬛ `session start wildlife` in a fresh world: wildcard order, configured powers, late joiner, pause, finale Callback, size returns to normal.
- ⬛ `config reload` during a session keeps lives, pairs and powers.

## Custom Life

### Configure

- ⬛ `/lifeseries setSeries customlife confirm`, then `/session start` with no saved profile opens the GUI. The twist list scrolls, and Back and Next move between the three steps.
- ⬛ Turn on Count-Based Lives, Soulmate Bond, Boogeyman, Secret Tasks, Earned Abilities, Trivia Bot, In-Between. Preview, then Apply.
- ⬛ An invalid combination (both lives systems) shows why and changes nothing.
- ⬛ A non-op cannot open the GUI.
- ⬛ Set the Secret Keeper locations with `/task changeLocations`, then `/session start`.

### Play

- ⬛ Lives are assigned, soulmates pair after about a minute.
- ⬛ `/custom-life ability grant <player> <ability>`: the key works.
- ⬛ A Trivia Bot arrives, the question screen works, the reward arrives.
- ⬛ A death sends the pair to the In-Between, both stand in one ring, both exit with the ability.
- ⬛ Summon brings the third player into the bond.
- ⬛ Disconnect and reconnect during a shared visit, then restart the server during one.
- ⬛ Add a rotating twist and Callback mid-session: rotation happens, persistent twists stay.
- ⬛ Change a setting in the GUI mid-session: progress is kept.
- ⬛ Swap to Superpowers: every living player gets one and can use it.
- ⬛ Let the session end with an open visit, finish it, then end the game with one survivor group.
- ⬛ Credits with `setting.in_between.end_credits=true`: note how the first seconds look (no logo, expect about 25 seconds of black).

### Without the mod

- ⬛ With only lives, Boogeyman and Secret Tasks on, the unmodded client joins and can play.
- ⬛ Turn on Earned Abilities and Apply: the unmodded player is disconnected with the install message.
- ⬛ The unmodded client cannot rejoin while abilities, superpowers, Trivia Bot or snails are on.
- ⬛ Only Snails rotating, with rotation on: refused. With rotation off: it joins.
- ⬛ With Hunger on and no client twist, check whether the unmodded player can eat a randomized food.
