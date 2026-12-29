package net.mat0u5.lifeseries.seasons.season.wildlife.wildcards.wildcard.sponsors;

import java.util.List;
import java.util.Set;

/** Decides whether a reward makes sense for the recipient, and how badly they need it. */
final class RewardRules {
    private static final Set<String> REDSTONE_COMPONENTS = Set.of(
            "minecraft:dispenser",
            "minecraft:dropper",
            "minecraft:piston",
            "minecraft:sticky_piston",
            "minecraft:observer",
            "minecraft:repeater",
            "minecraft:comparator",
            "minecraft:tnt"
    );
    private static final double URGENT = 3;
    private static final int LOW_SUPPLY = 8;

    static boolean isRedstoneComponent(String item) { return REDSTONE_COMPONENTS.contains(item); }

    static boolean allows(String item, PlayerState state) {
        if (isRedstoneComponent(item)) {
            return state.memory().usesRedstone || REDSTONE_COMPONENTS.stream().anyMatch(state::carries);
        }

        switch (item) {
            case "minecraft:water_bucket": return state.needsWater();
            case "minecraft:arrow": return hasLauncher(state);
            case "minecraft:rail": return state.carries("minecraft:minecart");
            case "minecraft:minecart": return state.carries("minecraft:rail") || state.memory().placedBlocks.containsKey("minecraft:rail");
            case "minecraft:saddle": return state.nearRideable();
            default: return true;
        }
    }

    static double urgency(String item, List<String> tags, PlayerState state) {
        if (tags.contains("recovery") && state.healthRatio() <= 0.5) return URGENT;

        switch (item) {
            case "minecraft:arrow": return state.count(item) < LOW_SUPPLY ? URGENT : 1;
            case "minecraft:torch": return state.count(item) < LOW_SUPPLY ? URGENT : 1;
            default: return 1;
        }
    }

    private static boolean hasLauncher(PlayerState state) {
        return state.carries("minecraft:bow") || state.carries("minecraft:crossbow");
    }
}
