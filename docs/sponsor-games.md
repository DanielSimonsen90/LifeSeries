# Sponsor Games (Wild Life)

Select Sponsor Games in the wildcard picker, or use `/wildcard choose sponsor_games`.
Drops occur during the running session, every 30–60 seconds by default. A living
player is selected uniformly from those not on recipient cooldown. Successful
 deliveries start a per-player cooldown of at least 600 session seconds; death
 and reconnecting do not reset it. If everyone is cooling down, the scheduled
 drop is skipped. Half the time a previously encountered sponsor is
selected, if available. Each (recipient UUID, normalized sponsor name) tracks its
own belief level. Counts survive deaths, sessions and restarts and cap at the last
configured tier; only `/lives reset` clears them. A failed delivery does not advance belief.

## Configuration

Files are copied from the bundled defaults into
`config/lifeseries/wildlife/sponsors/` only when missing. Edit before activation;
deactivate/reactivate to reload. Names derive case-insensitive
Unicode slugs; duplicate slugs and invalid references are skipped with warnings.
Malformed files disable drops rather than overwrite custom configuration.

* sponsors.json: name, personality reference (no explicit sponsor ID), optional
  `builder` flag. Files without the flag use the bundled defaults.
* personalities.json: reusable ID, display name, arbitrary tag-to-weight map.
* rewards.json: registry item ID (including modded items), arbitrary tags, minimum
  tier, optional maximumTier, minimum and optional maximum lives, base quantity range and cap, weight,
  optional enchantment registry IDs. Multiple entries for one item are supported,
  but a single drop cannot select the same item twice. Blacklists are enforced,
  including enchantment bans and clamped levels. Default Wild Life bans end
  crystals, so their configured entries are only available if that ban is lifted.
* belief-tiers.json: ascending numeric tier IDs, name, min/max stack count,
  quantity multiplier, hex color. At least one valid tier is required.

The largest matching tag weight applies. A themed slot is guaranteed when possible.
Premium slots are reserved for the best rewards of the reward tier (or one tier below
once those run out): one up to tier III, two at IV (Favourite) and three at V
(Champion). This applies in every game phase. Quantity scales to the configured cap and
vanilla item stack size. Equipment/enchanted books remain unstackable.

The Sponsor Games config group controls timing, recipient cooldown, loyalty, protection, lifetime,
and the guaranteed themed slot.

## Delivery

A vanilla chest item on an invisible invulnerable armor stand descends under a
particle canopy, with a thunder sound (no lightning entity or flash) and a recipient message. It opens a
shared three-row inventory on interaction after landing. No actual chest block
is placed, preventing hopper access and terrain replacement. Recipient-only
access lasts 30 seconds; public access then lasts 90 seconds by default. Contents
are discarded on expiry, including deposited items. Empty packages disappear.
Packages are transient; restart/deactivation clears them.
A tagged orphan entity is removed when loaded.

## Manual test checklist

- Activate in Wild Life via picker and command; ensure session start gates drops.
- Verify default files generated, custom names/tags honored, duplicate names skipped.
- Use one sponsor and player to check I–V progression, life count filters and caps.
- Check independent relationships across players/sponsors and death.
- Check blacklist and clamped enchantments including end crystals.
- Verify landing and remote client interaction, exclusive/public access, expiry,
  open menu closure and no drops on cleanup. Check underground and near borders.
- Verify deactivation, session end, restart cleanup and callback interaction.

## What sponsors notice

* Food: a recipient with no food in their inventory gets a food stack in their next package.
* Water buckets: only after recent fire or fall damage, without one in the inventory.
* Redstone components (dispenser, dropper, piston, observer, repeater, comparator,
  TNT): only for players who have placed redstone or carry a component. Dust is unrestricted.
* Partners: arrows need a carried bow or crossbow, rails a carried minecart, minecarts
  carried or placed rails, saddles a rideable animal within 16 blocks.
* Needs: low arrows or torches, low health and nearly broken gear raise the odds of the matching reward.
* Wool: white wool becomes the colour the recipient places most. Pink wool is only sent if that is it.
* Builders: sponsors flagged `builder` add up to two stacks from the style the recipient
  places most (see BuildingFamilies), once 32 blocks of that style have been placed.

## Gear progression

Gear is judged from the inventory, equipment, ender chest and earlier gifts. Once a
recipient reaches a material stage, gear below it is excluded in every slot and tool
type (netherite still allows diamond). Within a slot or type, only upgrades are sent,
except that an item below 15% durability may be replaced at the same stage.

## Memory

Belief, gifted gear, placed blocks and redstone use are stored per player in
`<world>/lifeseries/sponsor_memory.json`. Gifted gear counts as progress even if it
was lost or never collected. `/lives reset` clears the memory.

Manual checks: builder palette after placing 32 cobblestone, food with an empty
inventory, no iron after any diamond item, memory after a restart, `/lives reset`.
