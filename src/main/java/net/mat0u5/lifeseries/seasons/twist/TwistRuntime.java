package net.mat0u5.lifeseries.seasons.twist;

import java.util.Objects;

/**
 * Session-owned runtime boundary. Existing preset mechanics remain authoritative
 * until their characterization tests and adapters are in place.
 */
public final class TwistRuntime {
    private final SessionClock clock;
    private final TwistEventBus events;
    private final TwistScheduler scheduler;
    private final TwistManager manager;
    private boolean started;

    public TwistRuntime(TwistRegistry registry) {
        this.clock = new SessionClock(0);
        this.events = new TwistEventBus(0);
        this.scheduler = new TwistScheduler(clock, events);
        this.manager = new TwistManager(Objects.requireNonNull(registry));
    }

    public SessionClock clock() { return clock; }
    public TwistEventBus events() { return events; }
    public TwistScheduler scheduler() { return scheduler; }
    public TwistManager manager() { return manager; }

    /** Called when the actual session starts, not when countdown begins. */
    public void start() {
        if (started) throw new IllegalStateException("Session already running");
        clock.reset();
        events.nextGeneration();
        started = true;
        clock.start();
    }

    public void pause() {
        if (!started) return;
        clock.pause();
        manager.pauseAll();
    }

    public void resume() {
        if (!started) return;
        manager.resumeAll();
        clock.start();
    }

    public void tick() {
        if (!started || !clock.running()) return;
        clock.tick();
        scheduler.dispatchDue();
    }

    public void stop() {
        clock.pause();
        started = false;
        events.nextGeneration();
        scheduler.discardStale();
        manager.deactivateAll();
    }
}
