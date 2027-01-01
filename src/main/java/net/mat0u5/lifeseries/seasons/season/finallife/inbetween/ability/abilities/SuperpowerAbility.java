package net.mat0u5.lifeseries.seasons.season.finallife.inbetween.ability.abilities;

import com.google.gson.Gson;
import com.google.gson.JsonObject;
import net.mat0u5.lifeseries.seasons.season.wildlife.wildcards.wildcard.superpowers.superpower.Wildheart;
import net.mat0u5.lifeseries.seasons.season.finallife.inbetween.ability.Abilities;
import net.mat0u5.lifeseries.seasons.season.finallife.inbetween.ability.Ability;
import net.mat0u5.lifeseries.seasons.season.wildlife.wildcards.wildcard.superpowers.Superpower;
import net.mat0u5.lifeseries.seasons.season.wildlife.wildcards.wildcard.superpowers.SuperpowerCooldownService;
import net.mat0u5.lifeseries.seasons.season.wildlife.wildcards.wildcard.superpowers.SuperpowersWildcard;
import net.minecraft.server.level.ServerPlayer;

/** An earned superpower. It holds the player's superpower assignment for as long as it is equipped. */
public class SuperpowerAbility extends Ability {
	private static final String COOLDOWN_KEY = "superpower_cooldown";
	private static final String WILDHEART_KEY = "wildheart_bond";
	private static final Gson GSON = new Gson();
	private Wildheart.Snapshot wildheartState;
	private Superpower instance;
	private long remainingCooldown;

	public SuperpowerAbility(Abilities ability) {
		super(ability);
	}

	@Override
	public void onStart() {
		ServerPlayer player = getPlayer();
		if (player == null || isAssigned(player)) return;

		instance = SuperpowersWildcard.assignSuperpower(player, ability().superpower());
		if (instance instanceof Wildheart wildheart) wildheart.restore(wildheartState);
		applyCooldown();
	}

	@Override
	public void onEnd() {
		ServerPlayer player = getPlayer();
		if (player == null || !isAssigned(player)) return;

		if (instance instanceof Wildheart wildheart) wildheartState = wildheart.snapshot();
		SuperpowersWildcard.resetSuperpower(player);
		// Read afterwards, since switching a toggled power off can start its cooldown
		remainingCooldown = SuperpowerCooldownService.remaining(instance.cooldown);
		instance = null;
	}

	@Override
	public void saveCooldown(JsonObject json) {
		long remaining = instance == null ? remainingCooldown : SuperpowerCooldownService.remaining(instance.cooldown);
		if (remaining > 0) json.addProperty(COOLDOWN_KEY, remaining);
		Wildheart.Snapshot saved = instance instanceof Wildheart wildheart ? wildheart.snapshot() : wildheartState;
		if (saved != null) json.add(WILDHEART_KEY, GSON.toJsonTree(saved));
	}

	@Override
	public void loadCooldown(JsonObject json) {
		remainingCooldown = json.has(COOLDOWN_KEY) ? json.get(COOLDOWN_KEY).getAsLong() : 0;
		wildheartState = json.has(WILDHEART_KEY) ? GSON.fromJson(json.get(WILDHEART_KEY), Wildheart.Snapshot.class) : null;
		if (instance instanceof Wildheart wildheart) wildheart.restore(wildheartState);
		applyCooldown();
	}

	private void applyCooldown() {
		if (instance == null || remainingCooldown <= 0) return;
		instance.cooldown = SuperpowerCooldownService.deadline(remainingCooldown);
		instance.sendCooldownPacket();
	}

	private boolean isAssigned(ServerPlayer player) {
		return instance != null && SuperpowersWildcard.getAssignment(player) == instance;
	}
}
