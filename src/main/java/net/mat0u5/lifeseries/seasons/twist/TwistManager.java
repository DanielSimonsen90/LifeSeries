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

    private final TwistEventBus events;
    private final SessionClock clock;

    private record Entry(Twist twist, State state, TwistActivationContext context) {}
    record Snapshot(String id, Twist twist, State state, String data) {}

    public TwistManager(TwistRegistry registry) {
        this(registry, new TwistEventBus(0), new SessionClock(0));
    }

    TwistManager(TwistRegistry registry, TwistEventBus events, SessionClock clock) {
        this.registry = Objects.requireNonNull(registry);
        this.events = events;
        this.clock = clock;
    }

    public void activate(String id) {
        if (active.containsKey(id)) throw new IllegalStateException("Twist already active: " + id);
        activate(id, registry.create(id), State.ACTIVE, null);
    }

    void activate(String id, State state, String data) {
        if (active.containsKey(id)) throw new IllegalStateException("Twist already active: " + id);
        activate(id, registry.create(id), state, data);
    }

    private void activate(String id, Twist twist, State state, String data) {
        TwistActivationContext context = new TwistActivationContext(id, events, clock);
        try {
            if (data != null) twist.restoreState(data);
            twist.activate(context);
            if (state == State.PAUSED) twist.pause();
            active.put(id, new Entry(twist, state, context));
        } catch (RuntimeException failure) {
            try { twist.deactivate(); }
            catch (RuntimeException cleanup) { failure.addSuppressed(cleanup); }
            try { context.close(); }
            catch (RuntimeException cleanup) { failure.addSuppressed(cleanup); }
            throw failure;
        }
    }

    Snapshot snapshot(String id) {
        Entry entry = require(id);
        return new Snapshot(id, entry.twist(), entry.state(), entry.twist().saveState());
    }

    void restore(Snapshot snapshot) {
        activate(snapshot.id(), snapshot.twist(), snapshot.state(), snapshot.data());
    }

    public void disconnect(java.util.UUID player) {
        try (TwistResourceScope cleanup = new TwistResourceScope()) {
            active.values().forEach(entry -> cleanup.own(() -> entry.context().disconnect(player)));
        }
    }

    public void pause(String id) {
        Entry entry = require(id);
        if (entry.state() == State.PAUSED) return;
        entry.twist().pause();
        active.put(id, new Entry(entry.twist(), State.PAUSED, entry.context()));
    }

    public void resume(String id) {
        Entry entry = require(id);
        if (entry.state() == State.ACTIVE) return;
        entry.twist().resume();
        active.put(id, new Entry(entry.twist(), State.ACTIVE, entry.context()));
    }

    void tickActive() {
        if (active.isEmpty()) return;
        for (String id : activeIds().stream().sorted().toList()) {
            Entry entry = active.get(id);
            if (entry != null && entry.state() == State.ACTIVE) entry.twist().onSessionTick();
        }
    }

    public void pauseAll() {
        for (String id : java.util.List.copyOf(active.keySet())) pause(id);
    }

    public void resumeAll() {
        for (String id : java.util.List.copyOf(active.keySet())) resume(id);
    }

    public void deactivate(String id) {
        Entry entry = require(id);
        active.remove(id);
        try (TwistActivationContext context = entry.context()) {
            entry.twist().deactivate();
        }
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
