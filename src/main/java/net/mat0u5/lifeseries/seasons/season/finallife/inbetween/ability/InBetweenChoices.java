package net.mat0u5.lifeseries.seasons.season.finallife.inbetween.ability;

import net.mat0u5.lifeseries.LifeSeries;
import net.mat0u5.lifeseries.seasons.season.customlife.CustomLife;
import net.mat0u5.lifeseries.seasons.season.finallife.inbetween.ability.Ability.AbilityType;
import net.mat0u5.lifeseries.seasons.season.finallife.inbetween.ability.abilities.SummonAbility;
import net.mat0u5.lifeseries.seasons.twist.AbilityTierPlanner;
import net.mat0u5.lifeseries.seasons.twist.AbilityTierPlanner.Plan;
import net.mat0u5.lifeseries.seasons.twist.AbilityTierPlanner.Progress;
import net.mat0u5.lifeseries.seasons.twist.AbilityTierPlanner.Scaling;
import net.mat0u5.lifeseries.seasons.twist.AbilityTierPlanner.Span;
import net.mat0u5.matlib.utils.other.IntegerRange;
import net.minecraft.server.level.ServerPlayer;

import java.util.*;

public class InBetweenChoices {
	private static final List<Abilities> registered = new ArrayList<>();

	static {
		register(Abilities.AIR_JUMP);
		register(Abilities.BLAST_RESISTANCE);
		register(Abilities.DASH);
		register(Abilities.GRAPPLING_CROSSBOW);
		register(Abilities.GROUND_POUND);
		//? if > 1.20.3 {
		register(Abilities.EXTRA_REACH);
		//?}
		register(Abilities.FEATHER_FALLING);
		register(Abilities.FIRE_RESISTANCE);
		register(Abilities.HASTE);
		register(Abilities.HEALTH_VISION);
		register(Abilities.INVISIBILITY);
		register(Abilities.KNOCKBACK_RESISTANCE);
		register(Abilities.MORE_DROPS);
		register(Abilities.PARRY);
		register(Abilities.PROJECTILE_PROTECTION);
		register(Abilities.RESISTANCE);
		register(Abilities.RIDE_RAVAGER);
		register(Abilities.SATURATION);
		register(Abilities.SECOND_WIND);
		register(Abilities.SHIELD_BASH);
		register(Abilities.SMOKE_SCREEN);
		//? if > 1.20.3 {
		register(Abilities.SMALLER);
		//?}
		register(Abilities.SNAIL_PROTECT);
		register(Abilities.SPEED);
		register(Abilities.SUMMON);
		register(Abilities.SUMMON_VEXES);
		register(Abilities.THROW_SWORDS);
		register(Abilities.THROW_AXES);
		register(Abilities.THROW_END_CRYSTALS);
		register(Abilities.TRIDENT);
		Arrays
				.stream(Abilities.values())
				.filter(ability -> ability.superpower() != null)
				.forEach(InBetweenChoices::register);
	}

	public static void register(Abilities ability) {
		registered.add(ability);
	}

	public static List<InBetweenChoice> getPossibleChoices(ServerPlayer player, int deathNum) {
		Map<AbilityType, List<Abilities>> pools = new EnumMap<>(AbilityType.class);
		for (Abilities ability : registered) {
			if (ability == Abilities.SUMMON && SummonAbility.getFirstWaitingPlayer() == null) continue;
			if (!ability.isEnabled() || !ability.isUsableBy(player) || AbilityManager.hasStoredAbility(player, ability)) continue;
			pools.computeIfAbsent(ability.abilityType(), type -> new ArrayList<>()).add(ability);
		}

		List<InBetweenChoice> choices = new ArrayList<>();
		List<InBetweenChoice> rest = new ArrayList<>();
		for (AbilityType type : getAllowedTypes(player, deathNum, pools)) {
			List<Abilities> pool = new ArrayList<>(pools.get(type));
			Collections.shuffle(pool);
			choices.add(InBetweenChoice.of(pool.get(0)));
			for (int i = 1; i < pool.size(); i++) rest.add(InBetweenChoice.of(pool.get(i)));
		}
		Collections.shuffle(rest);
		choices.addAll(rest);
		return choices;
	}

	private static List<AbilityType> getAllowedTypes(ServerPlayer player, int deathNum, Map<AbilityType, List<Abilities>> pools) {
		Map<AbilityType, Integer> available = new EnumMap<>(AbilityType.class);
		pools.forEach((type, pool) -> available.put(type, pool.size()));

		Map<AbilityType, Span> spans = new EnumMap<>(AbilityType.class);
		Map<AbilityType, Integer> targets = new EnumMap<>(AbilityType.class);
		for (AbilityType type : AbilityType.values()) {
			IntegerRange deaths = type.deathsRange();
			spans.put(type, new Span(deaths.min(), deaths.max()));
			targets.put(type, type.targetCount());
		}
		Plan<AbilityType> finalLifePlan = new Plan<>(spans, targets);
		boolean custom = LifeSeries.currentSeason instanceof CustomLife;

		Map<AbilityType, Integer> held = new EnumMap<>(AbilityType.class);
		for (Ability ability : AbilityManager.getPlayerAbilities(player)) {
			if (custom && !ability.grant().owned()) continue;
			held.merge(ability.ability().abilityType(), 1, Integer::sum);
		}

		if (!(LifeSeries.currentSeason instanceof CustomLife customLife)) {
			return AbilityTierPlanner.allowedTiers(finalLifePlan, new Progress<>(held, available, deathNum), new Random());
		}

		int heldCount = held
				.values()
				.stream()
				.mapToInt(Integer::intValue)
				.sum();
		Progress<AbilityType> progress = new Progress<>(held, available, heldCount + 1);
		Scaling<AbilityType> scaling = new Scaling<>(
				finalLifePlan,
				AbilityType.GREEN,
				AbilityType.DARK_RED,
				heldCount + customLife.abilityPicksLeft(player, heldCount),
				customLife.darkRedRepeatPercent());
		// Seeded per player, so their plan stays the same from one death to the next
		Plan<AbilityType> scaled = AbilityTierPlanner.scale(scaling, progress, new Random(player.getUUID().hashCode()));
		return AbilityTierPlanner.allowedTiers(scaled, progress, new Random());
	}
}
