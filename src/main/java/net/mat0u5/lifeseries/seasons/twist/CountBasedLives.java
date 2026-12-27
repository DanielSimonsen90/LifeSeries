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
