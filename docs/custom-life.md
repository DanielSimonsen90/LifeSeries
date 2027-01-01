# Custom Life

Custom Life lets an executor build a game out of the mechanics of the other seasons. Each mechanic is a twist. The executor picks which twists run, saves that as a profile, and can change supported settings while the server is running. Selecting an existing preset keeps its own gameplay, saved worlds, commands and Garden Life behavior.

Select it with `/lifeseries setSeries customlife confirm` and start with `/session start`. The profile validator checks required providers, conflicts and rotation eligibility before changing the active session.

## Profiles

The world stores one profile and its revision in `<world>/lifeseries/custom-life-profile.properties`, separately from the running session's checkpoint. Executors configure it in the [executor GUI](#executor-gui), or with `/custom-life profile list`, `read`, `validate` and `apply <revision>`. The commands read a staged profile from `custom-life-profile.staged.properties` in the same folder. The revision is the current saved revision, or `0` when no profile exists yet. A rejected profile leaves the running setup as it was.

A staged profile lists the twists that are on as `ownership.<twist>`, either `PERSISTENT` or `ROTATING`, and any overrides as `setting.<twist>.<name>`. The file needs a `revision` of 1 or higher, but the revision given to `apply` is the one that is checked.

In the file, a setting value starts with its type: `flag:` for true or false, `whole:`, `decimal:` or `text:`. The settings below are written without it.

```properties
schema=1
revision=1
id=my-game
rotation.enabled=true
rotation.maxConcurrent=1
ownership.count_based_lives=PERSISTENT
ownership.time_dilation=ROTATING
setting.count_based_lives.default_lives=whole:4
```

## Who needs the client mod

A player needs the mod installed client-side while Earned Abilities, Superpowers, Trivia Bot or Snails is enabled, or is in the rotating pool while rotation is on. Applying a profile that adds one of them disconnects players without the mod, also mid-session. The GUI preview does not warn about this.

Without those twists, players without the mod can join and play. They vote with `/vote <player>`, and with [Hunger](#hunger-and-mob-swap) on they miss the client's eating prediction.

## Rotation

A profile can rotate twists, with a limit on how many run at once. Consecutive repeats are allowed, and the same twist cannot be active twice. An empty rotating pool blocks the session start while rotation is enabled. Persistent twists are never rotated.

No rotating twist depends on or conflicts with another. Before one does, blocked-rotation handling has to be added: block only the rotation, keep the session and current twists running, tell the executor why, retry after a safe reload and discard it at session end. Filling the largest compatible subset and reporting unfilled slots are also missing.

## Random events

Set `ownership.random_events=PERSISTENT`. Every few minutes of active session time the game rolls, and a successful roll switches on one wildcard for a while before switching it off again. Events pick only wildcards that are off in the profile, or set to `ROTATING` while rotation is disabled. One event runs at a time, outside the rotation limit, and the next roll comes one interval after it ends.

| Setting | Default | Meaning |
| --- | --- | --- |
| `setting.random_events.chance_percent` | 10 | Chance that a roll starts an event |
| `setting.random_events.interval_minutes` | 5 | Time between rolls |
| `setting.random_events.duration_minutes` | 20 | Length of an event, one Minecraft day |
| `setting.random_events.allow_<wildcard>` | true | Whether events can pick that wildcard |

The wildcards are `hunger`, `size_shifting`, `time_dilation`, `mob_swap`, `snails`, `trivia_bot`, `superpowers` and `sponsor_games`. With `snails`, `trivia_bot` or `superpowers` in the pool, every player needs the mod. The schedule pauses with the session and is kept over a restart.

## Live changes

Enabled state, rotation eligibility and ownership can change mid-session. An invalid change is refused before anything changes, and a failed one leaves the previous setup working. Moving a running twist between persistent and rotating keeps its state, assignments, cooldowns and entities. Disabling a twist cleans up only what it owns.

## Count-Based Lives

Use `setting.count_based_lives.default_lives` for a fixed starting value. To roll from an inclusive range, set both `setting.count_based_lives.random_min_lives` and `setting.count_based_lives.random_max_lives`. A roll occurs when a player needs a starting score. Applying a different range leaves existing scores in place.

## Time-Based Lives

Set `ownership.time_based_lives=PERSISTENT` in place of Count-Based Lives. The starting balance, death penalty and qualifying kill reward are in seconds. Override them with `setting.time_based_lives.time_default`, `setting.time_based_lives.time_death` and `setting.time_based_lives.time_kill`. Time scores are stored separately from count scores. To allow `/givelife`, enable the command and set the recipient cap in seconds. A gift transfers the configured ordinary death deduction. Change the lives system between sessions, and set `setting.time_based_lives.tick_offline_players=true` to charge offline players during active play.

## Objectives

Set `ownership.boogeyman=PERSISTENT` and/or `ownership.secret_society=PERSISTENT` with either lives system. Both use the objective start minutes from the Custom Life season config and advance on active session time.

Time-Based Lives uses the Limited Life color-tier punishment for both objectives. Boogeyman cure kills use `setting.time_based_lives.time_death_boogeyman` and `setting.time_based_lives.time_kill_boogeyman` in seconds, with Limited Life defaults when omitted.

- `setting.boogeyman.activation_mode=combined` schedules every enabled objective. One player can be both Boogeyman and Secret Society, and a kill counts once for each. Which conversion wins when their death rules clash is not verified.
- `setting.boogeyman.activation_mode=exclusive` schedules one objective. When both are enabled, `setting.boogeyman.choice=boogeyman` or `secret_society` selects which one. Boogeyman is the default in that case.
- `setting.boogeyman.activation_mode=executor_choice` waits for `/custom-life objective boogeyman` or `/custom-life objective secret_society`. This is the default mode. The selection is persisted with the profile.

## Soulmate Bond

Set `ownership.soulmate_bond=PERSISTENT` with either lives system. It randomly pairs online, eligible players after one minute of active session time and pairs additional unpaired players as they become available. Linked players share health, and a normal death propagates without awarding a second credited kill. The default bond also keeps both life balances aligned to the lower balance and permits partner PvP. Override these defaults with `setting.soulmate_bond.assign_seconds`, `setting.soulmate_bond.share_lives` and `setting.soulmate_bond.allow_partner_pvp`. Pairs survive reload and restart.

## Secret Tasks

Set `ownership.secret_tasks=PERSISTENT` with either lives system. It can start while Boogeyman and Secret Society wait for Executor Choice. Set the three Secret Keeper buttons and the reward location using `/task changeLocations` before starting. Task administration uses the existing `/task` commands.

Normal Minecraft healing continues. Task rewards restore current health up to the player's maximum. Each full heart of overflow becomes an item reward from the task loot pool. Task failure reduces current health and can kill a player, applying the session's normal death rules. Custom Life applies assignments and outcomes immediately so a pause, disconnect or restart cannot cancel a queued health or item reward. Secret Life keeps its existing health rules and task presentation.

## Size Shifting

Set `ownership.size_shifting=PERSISTENT` or `ROTATING` on Minecraft 1.21.2 or newer. Holding sneak shrinks the player and holding jump grows them from the ground or in water if there is room. Sizes stay fixed during a pause. The binding uses its own scale modifier and removes it when disabled so other scale modifiers can remain.

## Simple Traders

Set `ownership.simple_traders=PERSISTENT` or `ROTATING`. Custom Life uses the Simple Life spawn cadence and dirt-based offers. During activation it replaces the vanilla wandering trader spawner. The session clock pauses the spawn cadence, and activation ownership follows the traders and their llamas across chunk unloads. Changing from rotating to persistent preserves the active traders and cooldown. Disabling or rotating away releases the vanilla spawner and removes loaded entities owned by the twist on the next server tick. Entities in unloaded chunks are removed when they next tick.

## Snails and Sponsor Games

Use `ownership.snails` or `ownership.sponsor_games` with `PERSISTENT` or `ROTATING`. Snails use the native pursuit and drowning rules. Custom Life pauses their movement and attacks and restores their saved location when the bound player returns in a loaded chunk. Otherwise the normal near-player spawn is used.

Sponsor Games uses the Wild Life reward pool and settings. It also shares Wild Life's [sponsor memory](sponsor-games.md#memory), so belief and gifted gear survive disabling and re-enabling the twist. Block placements are remembered throughout Custom Life, even while the twist is off, so builder palettes, wool colour and redstone rewards work as they do in Wild Life. Time-Based Lives uses the equivalent life tier for reward eligibility. A pause freezes package descent, access timers and recipient cooldowns. Active and unclaimed packages keep their inventory and timers across restart and resume in loaded chunks. Disabling either twist removes its own entities.

## Earned Abilities

Set `ownership.earned_abilities=PERSISTENT` with either lives system. Abilities can be used while the session is running. A paused or ended session blocks them and keeps every grant, and owned abilities keep their heart change. Ability settings and storage are shared with Final Life.

A grant is **Owned** (permanent) or a **Trial** from Trivia Bot or Secret Tasks. A trial changes no hearts and ends at the player's next trigger of the same source, or when that source is disabled. Granting an owned ability over a trial makes it permanent.

`setting.earned_abilities.equip_cap` limits how many abilities a player has equipped. The default, `0`, is unlimited. A grant at the cap is held unequipped, and lowering the cap leaves equipped abilities as they are. Players swap with `/ability equip <ability>` and `/ability unequip <ability>`. Executors can use `/ability add <player> <ability>`, `/ability trial <player> <source> <ability>` and `/ability end-trials <player> <source>`, as well as `/ability get`, `remove` and `clear`.

In-Between offers follow Final Life's tiers: two Green, one Yellow, one Red and one Dark Red. The number of picks is the Owned abilities held plus the deaths left that still give a visit, limited by the equip cap. The first pick offers Green, and a Dark Red is held by the last pick. With fewer than five picks, lower tiers are dropped first, and a single pick offers Green or Dark Red. Each pick past five repeats a lower tier, or Dark Red with the chance set by `setting.earned_abilities.dark_red_repeat_percent`, 10 by default.

With time-based lives and Earned Abilities, a death only visits the In-Between once the player has lost enough time for their next pick. A plan is five picks, or the equip cap if lower, spread evenly over `time_default`: five picks on 24 hours unlock one for every 4 hours lost. Other deaths are normal respawns, including at the equip cap, and time gained back delays the next pick. A soulmate pair sharing a visit needs only one of the two to be due.

When several abilities could save a player, they are tried in this order: Ground Pound slam landing, Air Jump landing, Trident spin, Parry, Snail Protect, Second Wind. Only the first one that succeeds spends its cooldown. On 26.4, Second Wind still triggers at low health but cannot stop a lethal hit, in Custom Life or Final Life.

Ability cooldowns and spent charges survive a restart. They are saved when spent, and again at pause, session end and server stop, so after a crash a cooldown starts over in full. The Final Life preset keeps cooldowns in memory only.

[Summon](#summon) needs the In-Between.

## Superpowers

Set `ownership.superpowers=PERSISTENT` or `ROTATING` with either lives system. Every living player, late joiners included, gets a Wild Life superpower through the wildcard's random roll, and uses it with the superpower key. Assignments and cooldowns survive reload and restart. Disabling or rotating out the twist removes the rolled powers and ends a running Time Control, and a later rotation rolls new ones. A session pause switches running powers off and keeps the assignments. The power pool, blacklist, cooldowns and Time Control settings come from the Wild Life config.

While the twist is off, superpowers can be earned like [abilities](#earned-abilities), as `superpower_<name>` entries with Trial and Owned grants. They need Earned Abilities, come from trials, In-Between rings and `/ability` commands, are swapped by players with `/ability equip` and `unequip`, and draw from the same pool as the random roll. `wildcard` is never earnable. One superpower can be equipped at a time, and it counts towards the equip cap. Soulmates share an earned superpower's cooldown. While the twist is on, no superpower can be earned and earned ones are off until it ends or rotates out.

Time Control replaces the Time Dilation rate without stacking, then returns to the current rate. A second use restarts the duration and spends that player's cooldown.

The player commands for superpowers (`/superpower guide`, `reunion` and `lastheart`, `/egguh` and `/dungeon`) work in Custom Life too. The `/superpower` administration commands remain Wild Life only. The client smoothing and sound pitch for tick rate changes are also Wild Life only.

## Trivia Bot

Set `ownership.trivia_bot=PERSISTENT` or `ROTATING` with either lives system. It has three strategies. Scheduled and In-Between visits are on by default, and are turned off with `setting.trivia_bot.scheduled=false` or `setting.trivia_bot.in_between=false`. Nighttime visits are off by default, and are turned on with `setting.trivia_bot.nighttime=true`. The third is described under [In-Between Trivia](#in-between-trivia).

- **Scheduled** visits follow Wild Life: the same questions, rewards, curses and number of bots per player, spread over the session. A player never gets more than the configured number, also when the schedule is replanned because someone joins. None arrive in the last five minutes. Infinite sessions plan a new set of visits every two hours, so the configured number applies to each two-hour window.
- **Nighttime** visits follow Nice Life: a bot comes to each sleeping player once enough players are in bed around midnight, with Nice Life's questions, items and snowmen. While this strategy is enabled and the session is running, the clock stops at midnight until enough players are in bed, and sleeping does not skip the night. The night ends when the visits are over. A visit is dropped if the time is moved past midnight before it happens. Offline and In-Between players are not waited for, and there is no Nice or Naughty vote.

A player has one encounter at a time. A second one waits its turn and keeps its strategy. An offline player's encounter waits for them, and a dead player's is cancelled.

At session end curses and trivia snails are removed. An opened question can still be answered and pays out its reward without any curse, while unopened and queued encounters are dropped. Disabling the twist, or rotating it out, cancels unanswered encounters without a reward, and a cancelled bot gives no curse. Disabling one strategy cancels only its own. After a restart or reload an unfinished encounter returns with a new question and timer, and an answered one is not repeated. A reward still being revealed when the server stops is lost.

### Trials

With [Earned Abilities](#earned-abilities) enabled, a correct Trivia answer and a successful Secret Task each have a 10% chance to give a trial of a random enabled ability the player does not hold. Change the chance with `setting.trivia_bot.trial_percent` and `setting.secret_tasks.trial_percent`, from 0 to 100. Summon is never given. A new Trivia visit ends the previous Trivia trial.

## The In-Between

Set `ownership.in_between=PERSISTENT` together with `ownership.earned_abilities=PERSISTENT`, with either lives system. A player who dies during a session with a life left visits the In-Between, picks a ring and returns with that ability as an Owned grant. A visit stays open past session end until it is finished or canceled. The death numbers, trivia deaths and ability tiers come from the Final Life config.

With [Soulmate Bond](#soulmate-bond) also selected, the pair shares one visit:

- Both have to stand in the same ring, with both online. The ability is granted once to each of them, and each pays its normal heart cost. A ring offering an ability the other soulmate holds is left out.
- The visit waits for a disconnected soulmate and survives a server restart.
- A failed exit teleport is retried without repeating the grant.
- A grant interrupted by a crash or a failed save is finished when the player rejoins.
- A soulmate whose other half is out of lives, online or not, visits alone.
- Second Wind, Shield Bash, Snail Protect, Ground Pound, Invisibility, Parry, Ride Ravager, Smoke Screen, Summon Vexes and Throw End Crystals share one cooldown between the two. Other abilities keep their own.

### Summon

Summon is available while the In-Between is selected. With Soulmate Bond, the pair has one Summon between them and it links at most a third player, who cannot use it. The three share health, visits and deaths. A bonded player cannot be summoned. Summons last until the session ends, and the summoned player then waits again. Executors use `/ability options summon add <player>`, `remove <player>`, `list` and `clear`.

### In-Between Trivia

By default the third death of a player brings a Trivia Bot into the visit, which blocks the exit until the question is answered. A pair gets one question. They can change their answers until both match, and the result resolves once. A shared question has no time limit. Turn the strategy off with `setting.trivia_bot.in_between=false`. It also requires `trivia_bot` to be enabled.

### End credits

`setting.in_between.end_credits=true` shows credits to a player who is eliminated, then returns them to spectating. It is off by default. Custom Life credits have no logo and no Boogeyman section. Soulmates eliminated together each get their own.

### Executor cancel

`/inbetween exit <player>` releases a visit without a reward. `/inbetween cancel-trivia <player>` removes only the Trivia Bot, which opens the exit. Disabling the In-Between releases every visitor and summon without a reward.

## Callback

Callback is the finale for rotating wildcards. It adds no mechanic of its own: it decides how many of your rotating wildcards run, and how often they swap.

1. One rotating wildcard runs at first, and the first swap comes after 5 minutes.
2. As the session goes on, swaps come sooner (down to every 2.5 minutes) and more wildcards run at once, up to the profile's concurrent cap.
3. Shortly before the cutoff it stops swapping, then runs as many as the cap allows for the last 5 minutes.
4. At the cutoff every rotating wildcard ends. Persistent twists keep running.

To use it, set `ownership.callback=PERSISTENT`, enable rotation and set at least one wildcard to `ROTATING`. The cutoff is 75% of the session; change it with `setting.callback.turn_off_percent`. Infinite sessions are timed as two-hour sessions.

## Extended colors

Set `ownership.final_life_progression=PERSISTENT` with Count-Based Lives. Players get Final Life's six name colors, spread over their starting lives: a full set is dark green, the last life is dark red, and the lives between are spaced evenly. With randomized lives, a full set is `random_max_lives`. Starting lives and balances do not change. Turning it off releases the color teams. [Earned abilities](#earned-abilities) and [the In-Between](#the-in-between) are separate twists.

## Nice/Naughty voting

Set `ownership.nice_naughty_voting=PERSISTENT`. Use `/vote start nicelist` or `/vote start naughtylist` to open a ballot while the session is running. Players can use `/vote` for the ballot or `/vote <player>` to submit directly. The ballot uses the Nice Life duration, member limits and red-player eligibility for the Naughty List. Voting follows active session time, and open ballots and membership are saved on reload or restart.

Naughty List members become valid attack targets, periodically glow, and leave the list when they die or a later Naughty vote replaces the list. Nice List members are protected from justified attacks during their reward vote. A majority of eligible Nice List members can award a nonmember one life or, with Time-Based Lives, the existing gift amount. Executors start these votes independently of Trivia.

## Hunger and Mob Swap

Set `ownership.hunger` or `ownership.mob_swap` to `PERSISTENT` or `ROTATING`. Hunger uses Wild Life's food rules and exclusions. Its food results are stable until the configured shuffle interval, and its own hunger status and food overrides end when the twist pauses or deactivates. Effects already received from eating follow normal Minecraft behavior.

Mob Swap uses the Wild Life mob pool, spawn settings and increasing danger. Spawn waves advance during active play, with a temporary creature cap and a faster natural spawn phase before transformation. Named mobs, player fixtures such as snails, and traders and their escorts are excluded from transformation. Custom Life tags the replacement mobs with the owning activation. Ending or disabling the twist clears those replacements when loaded, including entities that return from unloaded chunks. Ownership changes preserve the active wave.

## Winter Progression and Red Winter

Set `ownership.winter_progression=PERSISTENT` to add overworld snow accumulation using Nice Life's layer cadence and placement rules. Set `ownership.red_winter=PERSISTENT` alongside Winter Progression for heavier snowfall and the Red Winter colors when every eligible surviving online player is red. Pausing or ending releases the weather and sky overrides. Snow and ice already placed remain in the world.

## Executor GUI

Executors with the mod installed client-side open it with `/custom-life gui`. `/session start` also opens it, instead of starting, while no profile is saved. It has three steps: twists, grouped into Lives, Wildcards, Bonds and abilities, Roles and tasks and World, each with its ownership and, unless it is off, its settings in one scrolling list; session, with rotation and the choices available right now; and preview and apply. It shows the saved profile, or a starting draft when none is saved, with any warnings above the twists. The preview step lists what a draft would change, or why it cannot be applied, and warns when applying would cancel visits, Trivia encounters or trials. Preview changes nothing. Apply is offered after a valid preview.

Apply uses the same rules as `/custom-life profile apply`: a draft based on an older revision is refused, and so is an invalid one, leaving the running setup as it was. Discard changes drops unsaved edits and reads the saved profile again. While Custom Life is not selected, a preset keeps running untouched and the profile is only saved for later. A profile naming a twist without a Custom Life binding is refused in either case.

The choices are the objective pick under Executor Choice, starting a Nice or Naughty vote, and cancelling an In-Between visit or its Trivia Bot. Ability grants and Summon changes remain commands. Ability, superpower, death number and objective timing settings remain in the config GUI. Its Season Specific Settings list the settings and questions Custom Life takes from the other seasons. They are shared, so changing one there changes it for that season too. The server ignores GUI requests from players who are not executors.
