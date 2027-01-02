# Wildheart playtest

Assign Wildheart to a living player using the existing superpower assignment command and the Garden setting as appropriate. Start a session with the superpowers twist. Use default Wildheart config values unless testing overrides.

## Expected mechanics

- [ ] HUD starts at 40% Bond Energy and shows the selected ability.
- [ ] Right-click a supported animal species: +12%, once per species. Other individuals of that species give no discovery bonus. Dungeon summons give no discovery or care reward.
- [ ] Feed or attempt to tame an animal using appropriate food; successful consumption gives +4%. Invalid food or an already-fed animal that does not consume food gives no care credit. Verify one-item stacks, both hands, breeding food and cats/wolves.
- [ ] Care from the same entity is limited to once every 30 seconds; care and horseback travel together cannot supply more than 20% within any rolling minute. Discovery is not subject to that cap.
- [ ] Ride a horse, donkey or mule for 40 blocks: +3%. Standing still, teleporting and mounting/dismounting should not grant travel credit.
- [ ] Energy caps at 100%, never passively decays, survives ordinary deaths and logout while the assignment is held.
- [ ] Sneak + superpower cycles the four abilities without spending energy or starting cooldown.
- [ ] Mahonia's Freedom: 20%, Speed II and Jump Boost II for 12 seconds.
- [ ] Ninus' Escape: 25%, directional leap from the ground, Slow Falling for 4 seconds. No aerial or mounted reuse.
- [ ] Ruddie & Bailey's Instinct: 30%, Resistance I for 12 seconds and Night Vision for 30 seconds; existing effects are not overwritten. If both effects are already present, no charge.
- [ ] Veterinarian's Touch: 20%, heal every eligible injured animal in a 6-block radius by up to 3 hearts. The holder recovers 25% of the largest actual heal, up to 0.75 hearts once per cast, never scaling with the number healed. A small animal heal produces a proportionally smaller holder heal. No successful animal heal means no holder heal, Bond cost or cooldown, even if the holder is injured. Other players, summons, and animals outside the radius are unaffected.
- [ ] All successful abilities share a 12-second cooldown. Insufficient energy, unavailable effects and invalid casts do not spend energy.
- [ ] Existing potion effects are not overwritten or removed by Wildheart.
- [ ] Pause, eliminate, disconnect, reassign and disable the twist: clear temporary owned effects; no energy accrues while ineligible. Resume without a burst of missed finale or mounted-travel rewards.
- [ ] Activate Garden finale: +2% every 5 seconds even without nearby animals; no finale regeneration outside the finale.
- [ ] In Custom Life, save/restart/resume an active superpower assignment and verify energy, discovered species and selection are restored; verify the same for an earned Wildheart ability across unequip/re-equip, including the repeatable gain cap and per-animal cooldown.
- [ ] Verify delayed guide, manual assignment, Garden random-roll opt-in and Wildcard/Mimicry behavior. Existing superpower and earned ability ordinals must remain unchanged.

## Verification status

This is a first-pass prototype; build and in-game multiplayer verification are pending. Interaction credits are intentionally based on observation of recognized food consumption after the vanilla interaction, rather than cancelling or replacing Minecraft's animal mechanics. Test the interaction hook on the actual modpack target before merging.
