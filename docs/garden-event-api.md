# Garden Event API — implementation contract

## Player-facing rule changes (safe for Discord)
These are event-specific changes to normal Life Series rules, irrespective of which opening series is played.

- The opening game is Double Life for an even number of participants, or Last Life for an odd number. Double Life starts with three shared lives; Last Life randomly assigns two to four lives.
- The second game takes place in a fresh Wild Life world, starting with three lives per player.
- Boogeymen can appear in both games. The first selection is scheduled 20 minutes after the session starts (the host may trigger it earlier instead).
- Selection prioritizes eligible players who have had fewer turns as Boogeyman across the event, breaking ties randomly. No performance-based weighting. Double Life uses soulbound Boogeymen, and both partners receive selection credit.
- After 60 minutes in the opening game the finale begins: the existing world border shrinks continuously toward its existing center, reaching 50 blocks wide after 15 minutes. A warning is given five minutes beforehand. Lives are not forcibly reduced.
- During the finale, if no Boogeyman is active and eligible non-red players remain, another selection may occur, with at least five minutes between rolls. Selection stops when all survivors are red or no eligible candidate remains. Manual exclusions are always honored.
- Wild Life has an open-ended session timer and scheduled surprise twists. The nature, timing, identities and effects of individual twists are intentionally omitted from the player-facing rules.
- The host can pause and resume the session. A pause must also freeze event-controlled progression, including border shrink.

Existing LifeSeries PvP, life color, crafting and item restrictions remain in effect unless explicitly changed; audit actual configuration before publishing those rules to Discord.

## Host-only implementation contract
- Administrative commands: /garden-event session start <series>, stop, status, pause, resume, next; boogeyman activate, deny <player>, allow <player>, list, reset; config reload, validate, info.
- Use existing LifeSeries session, season, wildcard, lives, soulmate and Boogeyman managers. Do not fork gameplay logic unnecessarily.
- Keep event config in the shared instance config directory, not a world directory. Generate a generic empty player registry and empty restrictions/history. Never commit populated local configuration or log personal assignments/restrictions to public chat. No configured initial border size: read existing border.
- Configuration contains players (optional superpower and snailName), denied soulmate pairs, manual Boogeyman blacklist, persistent selection counts, session presets and ordered wildcard phases. No active runtime state persistence.
- Wild Life phases (host only): sponsor games at 0, size shifting and trivia at 30, superpowers at 60, snails at 90. General Trivia question set. Existing guide mechanism handles guide availability. Disable competing native automatic wildcard selection; preserve previously activated phases.
- Force configured powers when assigned, including late arrivals; preserve assignments on reconnect. Resolve skins by username convention, use configured snail name if present. Unknown players receive ordinary randomized/default behavior.
- Manual initial Boogeyman activation consumes the scheduled initial roll only on successful selection. Finale rolls must not overlap an active roll or active Boogeyman. Respect native eligibility and manual exclusions, including both members of soulbound pairs. Persist credit only once per successfully selected player; no consecutive selection when equally prioritized alternatives exist. Reset clears manual exclusions and history. Cross-world priority is based on selection counts, not a permanent history blacklist.
- Reject repeated start during an active session. Validate before mutating world. Use server ticks for scheduling and pause-aware border progression; stop cancels pending actions. Do not restore or reset gameplay progress on config reload.
- Apply safe reload changes to future pending actions, exclusions, unassigned powers and future snail names; do not rewrite existing lives, soulmates, assigned powers or completed phases. Invalid reload retains previous configuration.
- Status and validation feedback must be private to authorized host/admin; no personal config in repository, examples, logs or player announcements.

## Acceptance checks (not yet verified)
- [ ] Commands registered, permission checked, session lifecycle integrated.
- [ ] Local-only config creation, validation, atomic persistence and safe reload.
- [ ] Fair selection integrated with native selection/cure lifecycle, both soulmate credits, cross-world persistence, no duplicate rolls or blacklist bypass.
- [ ] Border shrink freezes on pause, resumes, stops cleanly; no forced life reduction.
- [ ] Native wildcard auto-selection disabled while orchestration active; ordered phases, next, pause/resume and infinite session.
- [ ] Forced power assignment and reconnect/late join; soulmate deny constraints; snail names and username skins.
- [ ] Build and multiplayer test; Discord-facing rule audit.
