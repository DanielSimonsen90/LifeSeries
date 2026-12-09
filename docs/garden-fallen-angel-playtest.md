# Fallen Angel playtest

Assign `/superpower set <player> fallen_angel`. Each activation independently rolls Angel or Demon with equal probability. Default duration 15s, cooldown 60s after ending. Balance settings are in Wild Life > Superpowers > Fallen Angel.

Angel: Jump Boost II, Slow Falling, immediate self and nearby eligible player healing (6 HP, radius 6). Demon: temporary creative-style flight permission in survival, Night Vision, directional dash using the same key (4s cooldown, strength 1.8); 3s slow-falling grace on natural expiration while airborne. Neither form can reroll while active. Active form and time remaining appear in action bar; Demon also displays dash readiness. White/green or smoke/flame particles distinguish forms. Custom wing/eye models not included.

## Singleplayer checks
- Roll repeatedly and verify both outcomes, including consecutive identical forms.
- Angel: test jump, slow falling, self healing, duration and cooldown.
- Demon: double-tap jump to fly; press power key to dash in look direction; verify cooldown, flight removal, landing grace and no ability to reroll.
- Check feedback and particles; verify existing unrelated potion effects and creative flight survive cleanup.
- Test expiry, death, disconnect, reassignment, wildcard reset, and Mimicry. Verify flight permission is not retained on reconnect.
- Cross a Nether or End portal in both forms: preserve form, remaining duration and dash cooldown; particles follow the player, flight remains available, and Angel healing does not repeat.
- Test dash against walls and server-client movement synchronization.
- Multiplayer later: verify nearby-player healing and interaction with Life Series rules.
- Build actual target Minecraft/loader; this implementation is not compiled or runtime-tested yet.
