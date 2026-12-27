# Garden Event API — implementation contract

## Player-facing rule changes (safe for Discord)
These are event-specific changes to normal Life Series rules, irrespective of which opening series is played.

- The opening game is Double Life for an even number of participants, or Last Life for an odd number. Double Life starts with three shared lives; Last Life randomly assigns two to four lives.
- The second game takes place in a fresh Wild Life world, starting with three lives per player.
- Boogeymen can appear in both games. The first selection is scheduled 20 minutes after the session starts (the host may trigger it earlier instead).
- Selection prioritizes eligible players who have had fewer turns as Boogeyman across the event, breaking ties randomly. No performance-based weighting. Double Life uses soulbound Boogeymen, and both partners receive selection credit.
- After 60 minutes in the opening game the finale begins: the existing world border shrinks continuously toward its existing center, reaching 50 blocks wide after 15 minutes. A warning is given five minutes beforehand. Lives are not forcibly reduced.
- During the finale, if no Boogeyman is active and eligible non-red players remain, another selection may occur, with at least five minutes between rolls. Selection stops when all survivors are red or no eligible candidate remains. Manual exclusions are always honored.
- Wild Life has an open-ended session timer and scheduled surprise twists, but the host may initiate the same border-shrink and Boogeyman finale when necessary. The nature, timing, identities and effects of individual twists are intentionally omitted from the player-facing rules.
- The host can pause and resume the session. A pause must also freeze event-controlled progression, including border shrink.

Existing LifeSeries PvP, life color, crafting and item restrictions remain in effect unless explicitly changed; audit actual configuration before publishing those rules to Discord.

## Host-only implementation contract
- Administrative commands: /garden-event session start <series>, stop, status, pause, resume, next, finale; boogeyman activate, deny <player>, allow <player>, list, reset; config reload, validate, info.
- Use existing LifeSeries session, season, wildcard, lives, soulmate and Boogeyman managers. Do not fork gameplay logic unnecessarily.
- Keep event config in the shared instance config directory, not a world directory. Generate a generic empty player registry and empty restrictions/history. Never commit populated local configuration or log personal assignments/restrictions to public chat. No configured initial border size: read existing border.
- Configuration contains players (optional superpower and snailName), denied soulmate pairs, manual Boogeyman blacklist, persistent selection counts, session presets and ordered wildcard phases. No active runtime state persistence.
- Wild Life phases (host only): sponsor games at 0, size shifting and trivia at 30, superpowers at 60, snails at 90. General Trivia question set. Existing guide mechanism handles guide availability. Disable competing native automatic wildcard selection; preserve previously activated phases.
- Force configured powers when assigned, including late arrivals; preserve assignments on reconnect. Resolve skins by username convention, use configured snail name if present. Unknown players receive ordinary randomized/default behavior.
- Manual initial Boogeyman activation consumes the scheduled initial roll only on successful selection. Finale rolls must not overlap an active roll or active Boogeyman. Respect native eligibility and manual exclusions, including both members of soulbound pairs. Persist credit only once per successfully selected player; no consecutive selection when equally prioritized alternatives exist. Reset clears manual exclusions and history. Cross-world priority is based on selection counts, not a permanent history blacklist.
- Reject repeated start during an active session. Validate before mutating world. Use server ticks for scheduling and pause-aware border progression; stop cancels pending actions. Do not restore or reset gameplay progress on config reload.
- Apply safe reload changes to future pending actions, exclusions, unassigned powers and future snail names; do not rewrite existing lives, soulmates, assigned powers or completed phases. Invalid reload retains previous configuration.
- Status and validation feedback must be private to authorized host/admin; no personal config in repository, examples, logs or player announcements.

## Finale evacuation and completion
- On finale request, stop new Nether entry, permit return portals, warn occupants to evacuate within ten minutes. If occupants remain, shrink their dimension's border after that grace period. Do not start Overworld shrink until all participants have left other accessible dimensions. Disable entry after evacuation, including reconnect handling. All timers pause with the session.
- Winner detection: one remaining soulmate pair in Double Life or one player in Last Life/Wild Life. End harmful mechanics after winner detection. Preserve existing native winner logic where possible.

## Wild Life finale (implementation spoilers — not for Discord)
- Manual finale command is idempotent and uses the same pause-aware shrink and fair Boogeyman rerolls as the opening session. Disable further player-controlled Size Shifting and prevent pending phases from reactivating it. Announce a gradual 60-second return to normal size, using pause-aware server ticks. Before each growth increment, test the prospective player bounding box for collision; if obstructed, hold the current safe size, warn the player privately to move to a spacious location, and resume when clear. Never force a final growth step into an obstruction. Suppress native immediate size reset while this transition owns restoration; handle reconnects and dimension changes without unsafe growth. Snails and other already-active wildcards remain enabled. Do not silently skip required power unlocks if the host starts a finale early.
- Egguh Sanctuary: offer a personal-only blessing alternative throughout Wild Life, without placing a structure, providing guest buffs or spawning loot. Use the existing owner blessing and shared activation cooldown. Update its normal guide to explain the alternative and its trade-off.
- Life Link: mutual linked-player damage prevention (including attributable projectiles) throughout the session, independent of distance; preserve native PvP restrictions. Automatically clear links to eliminated partners, not merely disconnected players. No benefits while unpartnered before the finale.
- Last Heart: unlock for the session when a linked partner is permanently eliminated, or when the finale is active and the holder is red. Ordinary deaths, voluntary unlinking and disconnects do not unlock it. Once unlocked, the alternative is available while unlinked. Ability key aimed at an eligible player forms a link; without a target activates Last Heart. While linked, ordinary key dashes; sneak + key aimed at another eligible player changes partner; sneak + key without target unlinks during finale. No cooldown resets or overlapping mode benefits. Normal life-color restrictions remain in effect. Proposed initial balance: heal two hearts, Resistance II for ten seconds, or prevent otherwise fatal damage once per shared 90-second cooldown (leave one heart); damage prevention consumes the same cooldown. Verify with actual damage pipeline, including lethal hits and mode switching.
- Keep Last Heart out of the original Life Link guide. On first unlock privately notify the holder, with a highlighted opening warning: "SECRET — Read discreetly". Tell them to quietly claim their alternate guide when their partner is not watching. Provide a clickable private claim action, with server-side holder/finale validation and duplicate prevention; no public announcement, sound or particles. Handle full inventory without dropping the book publicly. The separate guide explains controls and mechanics and ends its final page with the bold sentence: "When your name is red, the choice to betray your partner is yours." Do not inform the partner about the alternate ability; ordinary unlink notifications remain.
- Checkpoint recalls and Dungeon Master teleports must not bypass the shrinking border.

## Acceptance checks (not yet verified)
- [ ] Commands registered, permission checked, session lifecycle integrated.
- [ ] Local-only config creation, validation, atomic persistence and safe reload.
- [ ] Fair selection integrated with native selection/cure lifecycle, both soulmate credits, cross-world persistence, no duplicate rolls or blacklist bypass.
- [ ] Border shrink freezes on pause, resumes, stops cleanly; no forced life reduction.
- [ ] Native wildcard auto-selection disabled while orchestration active; ordered phases, next, pause/resume and infinite session.
- [ ] Forced power assignment and reconnect/late join; soulmate deny constraints; snail names and username skins.
- [ ] Manual Wild Life finale, gradual collision-safe normal size restoration (including one-block caves, pause and reconnect), retained snails, no phase reactivation.
- [ ] Portable blessing and shared cooldown; updated guide.
- [ ] Linked damage protection, eliminated-partner cleanup, Last Heart controls and cooldown, private one-time guide claim and bold final page.
- [ ] Build and multiplayer test; Discord-facing rule audit.
