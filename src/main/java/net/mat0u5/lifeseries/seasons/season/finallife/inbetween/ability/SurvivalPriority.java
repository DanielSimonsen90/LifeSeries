package net.mat0u5.lifeseries.seasons.season.finallife.inbetween.ability;

import java.util.Comparator;
import java.util.List;

/** The order in which abilities get to prevent damage: passive effects go before limited emergency saves. */
public class SurvivalPriority {
	private static final List<Abilities> ORDER = List.of(
			Abilities.GROUND_POUND,
			Abilities.AIR_JUMP,
			Abilities.TRIDENT,
			Abilities.PARRY,
			Abilities.SNAIL_PROTECT,
			Abilities.SECOND_WIND
	);

	/** Returns a copy sorted by priority. Abilities that cannot prevent damage go last. */
	public static List<Ability> sort(List<Ability> abilities) {
		return abilities
				.stream()
				.sorted(Comparator.comparingInt(SurvivalPriority::rank))
				.toList();
	}

	private static int rank(Ability ability) {
		int index = ORDER.indexOf(ability.ability());
		return index < 0 ? ORDER.size() : index;
	}
}
