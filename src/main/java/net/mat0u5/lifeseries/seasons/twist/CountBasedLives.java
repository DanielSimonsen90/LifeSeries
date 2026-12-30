package net.mat0u5.lifeseries.seasons.twist;

import java.util.Objects;

/** Score arithmetic and life team selection shared by the count-based presets. */
public final class CountBasedLives extends LivesTwist {
    private static final String TEAM_PREFIX = "lives_";
    private static final String UNASSIGNED_TEAM = TEAM_PREFIX + "null";

    public CountBasedLives(Scores scores) {
        super(scores);
    }

    @Override
    public String id() {
        return "count_based_lives";
    }

    public static int applyDelta(Integer current, int delta, boolean allowNegative) {
        int updated = Objects.requireNonNullElse(current, 0) + delta;
        return allowNegative ? updated : Math.max(0, updated);
    }

    /**
     * Spreads color tiers 1 to {@code tiers} over the lives from the last one to a full set of {@code maxLives}.
     * Tier 1 is the last life and tier {@code tiers} is a full set or more. No lives left is tier 0.
     */
    public static int tierForShare(int lives, int maxLives, int tiers) {
        if (lives <= 0) return 0;
        else if (lives >= maxLives) return tiers;
        else if (lives == 1) return 1;
        int span = maxLives - 1;
        return 1 + (2 * (lives - 1) * (tiers - 1) + span) / (2 * span);
    }

    public static String teamForLives(Integer lives, Iterable<String> teamNames) {
        if (lives == null) return UNASSIGNED_TEAM;

        Integer lowest = null;
        Integer bestThreshold = null;
        for (String name : teamNames) {
            if (!name.startsWith(TEAM_PREFIX)) continue;
            int threshold;
            try {
                threshold = Integer.parseInt(name.replace(TEAM_PREFIX, ""));
            } catch (NumberFormatException ignored) {
                continue;
            }
            if (threshold == lives) return name;
            if (lowest == null || threshold < lowest) lowest = threshold;
            if (threshold < lives && (bestThreshold == null || threshold > bestThreshold)) {
                bestThreshold = threshold;
            }
        }
        if (bestThreshold != null) return TEAM_PREFIX + bestThreshold;
        return lowest == null ? UNASSIGNED_TEAM : TEAM_PREFIX + lowest;
    }
}
