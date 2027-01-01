package net.mat0u5.lifeseries.seasons.season.finallife.inbetween.ability;

import net.mat0u5.lifeseries.registries.EffectRegistry;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffectInstance;

import java.util.Set;

final class TemporaryAbilityEffects {
	private TemporaryAbilityEffects() {}

	/** Gives the player one endless marker effect per lent ability, and removes the markers of all others. */
	static void sync(ServerPlayer player, Set<Abilities> lent) {
		EffectRegistry.TEMPORARY_ABILITIES.forEach((ability, effect) -> {
			boolean shown = player.hasEffect(effect);
			if (lent.contains(ability) == shown) return;

			if (shown) player.removeEffect(effect);
			else player.addEffect(new MobEffectInstance(effect, MobEffectInstance.INFINITE_DURATION, 0, false, false, true));
		});
	}
}
