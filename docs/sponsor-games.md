# Sponsor Games (Wild Life)

Select Sponsor Games in the wildcard picker, or use `/wildcard choose sponsor_games`.
Drops occur during the running session, every 30–60 seconds by default. A living
player is selected uniformly from those not on recipient cooldown. Successful
 deliveries start a per-player cooldown of at least 600 session seconds; death
 and reconnecting do not reset it. If everyone is cooling down, the scheduled
 drop is skipped. Half the time a previously encountered sponsor is
selected, if available. Each (recipient UUID, normalized sponsor name) tracks its
own belief level. Counts survive deaths and cap at the last configured tier; they
reset when the wildcard is deactivated. A failed delivery does not advance belief.

## Configuration

Files are copied from the bundled defaults into
`config/lifeseries/wildlife/sponsors/` only when missing. Edit before activation;
deactivate/reactivate to reload (resets history). Names derive case-insensitive
Unicode slugs; duplicate slugs and invalid references are skipped with warnings.
Malformed files disable drops rather than overwrite custom configuration.

* sponsors.json: name, personality reference (no explicit sponsor ID).
* personalities.json: reusable ID, display name, arbitrary tag-to-weight map.
* rewards.json: registry item ID (including modded items), arbitrary tags, minimum
  tier, optional maximumTier, minimum and optional maximum lives, base quantity range and cap, weight,
  optional enchantment registry IDs. Multiple entries for one item are supported,
  but a single drop cannot select the same item twice. Blacklists are enforced,
  including enchantment bans and clamped levels. Default Wild Life bans end
  crystals, so their configured entries are only available if that ban is lifted.
* belief-tiers.json: ascending numeric tier IDs, name, min/max stack count,
  quantity multiplier, hex color. At least one valid tier is required.

The largest matching tag weight applies. A themed slot is guaranteed when possible;
another slot favors the current tier. Quantity scales to the configured cap and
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
Packages and session history are transient; restart/deactivation clears them.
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

## Armour progression

Each sponsor remembers the best armour delivered to each recipient in each of the
four equipment slots. Identical and inferior armour are excluded, and a package
contains at most one piece for each slot. History updates on successful delivery,
not on opening, and survives deaths and reconnects within the active wildcard.
Material rank takes precedence for vanilla armour; defense, toughness and actual
permitted enchantment level totals break ties. Modded armour uses defense and
toughness. Equal-level alternate enchantments are not upgrades. Non-armour
wearables are excluded from this tracking. Other items may repeat across drops.

Legacy reward files without maximumTier are not overwritten: known vanilla leather
and stone equipment defaults to tier I only, plain iron to tiers II–III and
 enchanted iron through IV (unless a custom minimum exceeds the ceiling).
Explicit maximumTier overrides these defaults. A current-tier reward is prioritized
before the themed slot; both are selected when available and compatible.

Manual checks: repeated sponsor chestplate rolls, material and enchant upgrades,
separate slots/sponsors, death/rejoin, old custom reward files, no armour downgrade.
