package net.mat0u5.lifeseries.seasons.season.customlife;

import net.mat0u5.lifeseries.seasons.twist.SessionClock;
import net.mat0u5.lifeseries.seasons.twist.Twist;
import net.mat0u5.lifeseries.seasons.twist.TwistActivationContext;
import net.mat0u5.lifeseries.seasons.twist.WorldSpeedCurve;
import net.mat0u5.lifeseries.utils.other.OtherUtils;
import net.mat0u5.lifeseries.utils.world.WorldTickRate;

/** Owns the base world rate for this activation and advances on active session ticks. */
final class CustomLifeTimeDilation implements Twist {
    private static final int CURVE_TICKS = 5 * 60 * 20;
    private SessionClock clock;
    private long startedAt = -1;
    private float previousRate;
    private long nextUpdate;

    @Override public String id() { return CustomLife.TIME_DILATION; }

    @Override
    public void activate(TwistActivationContext context) {
        clock = context.clock();
        if (startedAt < 0) startedAt = clock.elapsedTicks();
        previousRate = WorldTickRate.baseline();
        context.own(() -> WorldTickRate.set(previousRate));
        updateRate();
    }

    @Override public void pause() { WorldTickRate.set(previousRate); }

    @Override public void resume() { updateRate(); }

    @Override
    public void onSessionTick() {
        if (clock.elapsedTicks() >= nextUpdate) updateRate();
    }

    private void updateRate() {
        nextUpdate = clock.elapsedTicks() + 20;
        float progress = OtherUtils.clamp((float) (clock.elapsedTicks() - startedAt) / CURVE_TICKS, 0, 1);
        WorldTickRate.set(WorldSpeedCurve.rateAt(progress, 10, 20, 30));
    }

    @Override public String saveState() { return Long.toString(startedAt); }

    @Override public void restoreState(String state) { startedAt = Long.parseLong(state); }
}
