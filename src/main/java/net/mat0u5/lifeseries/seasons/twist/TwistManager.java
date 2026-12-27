package net.mat0u5.lifeseries.seasons.twist;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

/**
 * Independent lifecycle coordinator. No legacy season is routed through this
 * until its adapter has parity tests.
 */
public final class TwistManager {
    public enum State { ACTIVE, PAUSED }

    private final TwistRegistry registry;
    private final Map<String, Entry> active = new LinkedHashMap<>();

    private record Entry(Twist twist, State state) {}

    public TwistManager(TwistRegistry registry) {
        this.registry = Objects.requireNonNull(registry);
    }

    public void activate(String id) {
        if (active.containsKey(id)) throw new IllegalStateException("Twist already active: " + id);
        Twist twist = registry.create(id);
        try {
            twist.activate();
        } catch (RuntimeException failure) {
            try { twist.deactivate(); }
            catch (RuntimeException cleanup) { failure.addSuppressed(cleanup); }
            throw failure;
        }
        active.put(id, new Entry(twist, State.ACTIVE));
    }

    public void pause(String id) {
        Entry entry = require(id);
        if (entry.state() == State.PAUSED) return;
        entry.twist().pause();
        active.put(id, new Entry(entry.twist(), State.PAUSED));
    }

    public void resume(String id) {
        Entry entry = require(id);
        if (entry.state() == State.ACTIVE) return;
        entry.twist().resume();
        active.put(id, new Entry(entry.twist(), State.ACTIVE));
    }

    public void pauseAll() {
        for (String id : java.util.List.copyOf(active.keySet())) pause(id);
    }

    public void resumeAll() {
        for (String id : java.util.List.copyOf(active.keySet())) resume(id);
    }

    public void deactivate(String id) {
        Entry entry = require(id);
        entry.twist().deactivate(); // Retain state for retry if cleanup fails.
        active.remove(id);
    }

    public void deactivateAll() {
        RuntimeException failure = null;
        for (String id : java.util.List.copyOf(active.keySet())) {
            try { deactivate(id); }
            catch (RuntimeException exception) {
                if (failure == null) failure = new IllegalStateException("Twist cleanup failed");
                failure.addSuppressed(exception);
            }
        }
        if (failure != null) throw failure;
    }

    public boolean isActive(String id) {
        return active.containsKey(id);
    }

    public State state(String id) {
        return require(id).state();
    }

    public Set<String> activeIds() {
        return Set.copyOf(active.keySet());
    }

    private Entry require(String id) {
        Entry entry = active.get(id);
        if (entry == null) throw new IllegalStateException("Twist not active: " + id);
        return entry;
    }
}
