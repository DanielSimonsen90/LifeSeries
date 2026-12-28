package net.mat0u5.lifeseries.seasons.twist;

/** Nice Life's layer cycle, precipitation sampling, and midnight daylight rule. */
public final class SnowfallRules {
    public record Sampling(int attempts, double chancePerAttempt) {}

    private SnowfallRules() {}

    public static int nextLayerLimit(int current) {
        return current >= 8 ? 1 : current + 1;
    }

    public static Sampling sample(double baseChance, boolean redWinter, int layerLimit) {
        double chance = baseChance;
        if (redWinter) chance *= 5;
        if (layerLimit >= 8) chance *= 3;
        int attempts = Math.max(1, (int) Math.ceil(chance));
        return new Sampling(attempts, chance / attempts);
    }

    public static boolean advanceDaylight(boolean midnight, boolean running, boolean onlyDuringSession) {
        return !midnight && (running || !onlyDuringSession);
    }
}
