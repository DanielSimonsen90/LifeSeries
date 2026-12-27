package net.mat0u5.lifeseries.seasons.twist;

/** Limited Life's countdown cadence and mapping from timer scores to life tiers. */
public final class TimeBasedLives {
    private static final int TICKS_PER_SECOND = 20;
    private int ticksUntilCharge;

    /** Only call for active session ticks. The first active tick charges one second. */
    public boolean chargeSecond() {
        if (--ticksUntilCharge > 0) return false;
        ticksUntilCharge = TICKS_PER_SECOND;
        return true;
    }

    public static Integer equivalentLives(Integer remaining, int red, int yellow, int startingTime) {
        if (remaining == null) return null;
        if (remaining <= 0) return 0;
        if (remaining <= red) return 1;
        if (remaining <= yellow) return 2;
        if (remaining <= startingTime) return 3;
        return remaining;
    }
}
