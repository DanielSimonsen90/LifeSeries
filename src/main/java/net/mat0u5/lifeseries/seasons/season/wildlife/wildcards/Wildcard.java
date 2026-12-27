package net.mat0u5.lifeseries.seasons.season.wildlife.wildcards;

import net.mat0u5.lifeseries.LifeSeries;
import net.mat0u5.lifeseries.seasons.season.wildlife.WildLife;
import net.mat0u5.lifeseries.seasons.season.wildlife.wildcards.wildcard.Callback;
import net.mat0u5.lifeseries.seasons.session.SessionTranscript;
import net.mat0u5.lifeseries.seasons.twist.Twist;
import net.mat0u5.lifeseries.seasons.twist.TwistResourceScope;
import net.mat0u5.lifeseries.utils.other.TaskScheduler;
import net.mat0u5.lifeseries.utils.world.DatapackIntegration;

import static net.mat0u5.lifeseries.LifeSeries.currentSession;
import static net.mat0u5.lifeseries.seasons.season.wildlife.wildcards.WildcardManager.getSeason;

public abstract class Wildcard implements Twist {
    private TwistResourceScope callbacks = new TwistResourceScope();

    public boolean active = false;

    public abstract Wildcards getType();

    @Override
    public final String id() {
        return getType().getStringName();
    }

    protected final void scheduleOwned(int delay, Runnable callback) {
        TaskScheduler.scheduleTask(delay, callbacks.guardTask(callback));
    }

    protected final void renewCallbacks() {
        callbacks.close();
        callbacks = new TwistResourceScope();
    }

    public void activate() {
        if (callbacks.isClosed()) renewCallbacks();
        WildLife season = getSeason();
        if (season == null) return;
        active = true;
        LifeSeries.LOGGER.info("[WildLife] Activated Wildcard: {}", getType());
        SessionTranscript.activateWildcard(getType());
        DatapackIntegration.activateWildcard(getType());
    }

    public void deactivate() {
        callbacks.close();
        WildLife season = getSeason();
        if (season == null) return;
        active = false;
        LifeSeries.LOGGER.info("[WildLife] Dectivated Wildcard: {}", getType());
        SessionTranscript.deactivateWildcard(getType());
        DatapackIntegration.deactivateWildcard(getType());
    }

    public void tickSessionOn() {}
    public void tick() {}
    public void softTick() {}

    public boolean isActive() {
        return active;
    }

    public static boolean isFinale() {
        return currentSession.isFinale() || (WildcardManager.isActiveWildcard(Wildcards.CALLBACK) && Callback.NERFED_WILDCARDS.get());
    }
}
