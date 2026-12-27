package net.mat0u5.lifeseries.seasons.twist;

import java.util.function.Predicate;

/** Limited Life's countdown cadence and mapping from timer scores to life tiers. */
public final class TimeBasedLives extends LivesTwist {
    private static final int TICKS_PER_SECOND = 20;
    private int ticksUntilCharge;
    private boolean paused;

    public TimeBasedLives(Scores scores) {
        super(scores);
    }

    @Override
    public String id() {
        return "time_based_lives";
    }

    @Override
    public void activate() {
        super.activate();
        paused = false;
    }

    @Override
    public void deactivate() {
        paused = true;
    }

    @Override
    public void pause() {
        paused = true;
    }

    @Override
    public void resume() {
        paused = false;
    }

    @Override
    public String saveState() {
        return Integer.toString(ticksUntilCharge);
    }

    @Override
    public void restoreState(String state) {
        int ticks = Integer.parseInt(state);
        if (ticks < 0 || ticks > TICKS_PER_SECOND) throw new IllegalArgumentException("Invalid time-based lives cadence");
        ticksUntilCharge = ticks;
    }

    public void chargeOfflinePlayers(Predicate<String> online) {
        for (Score score : scores.entries()) {
            if (score.value() > 0 && !online.test(score.owner())) {
                scores.set(score.owner(), score.value() - 1);
            }
        }
    }

    /** Only call for active session ticks. The first active tick charges one second. */
    public boolean chargeSecond() {
        if (paused || --ticksUntilCharge > 0) return false;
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
