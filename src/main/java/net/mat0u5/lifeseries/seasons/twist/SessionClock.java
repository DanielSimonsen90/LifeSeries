package net.mat0u5.lifeseries.seasons.twist;

/**
 * Monotonic logical session clock measured in server ticks.
 * Only explicit running ticks advance time; pause and server downtime do not.
 */
public final class SessionClock {
    private long elapsedTicks;
    private boolean running;

    public SessionClock(long restoredTicks) {
        if (restoredTicks < 0) throw new IllegalArgumentException("Negative elapsed ticks");
        this.elapsedTicks = restoredTicks;
    }

    public void reset() {
        if (running) throw new IllegalStateException("Cannot reset a running session clock");
        restore(0);
    }

    void restore(long ticks) {
        if (running || ticks < 0) throw new IllegalStateException("Invalid clock restore");
        elapsedTicks = ticks;
    }

    public void start() { running = true; }
    public void pause() { running = false; }
    public boolean running() { return running; }
    public long elapsedTicks() { return elapsedTicks; }

    public void tick() {
        if (running) elapsedTicks = Math.addExact(elapsedTicks, 1);
    }

    public long deadlineAfter(long durationTicks) {
        if (durationTicks < 0) throw new IllegalArgumentException("Negative duration");
        return Math.addExact(elapsedTicks, durationTicks);
    }

    public long remaining(long deadline) {
        return Math.max(0, deadline - elapsedTicks);
    }
}
