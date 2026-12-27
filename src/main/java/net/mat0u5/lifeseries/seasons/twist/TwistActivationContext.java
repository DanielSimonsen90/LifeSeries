package net.mat0u5.lifeseries.seasons.twist;

import java.util.Objects;
import java.util.function.Consumer;

/** Scoped services for one twist activation; not tied to Wild Life or a preset. */
public final class TwistActivationContext implements AutoCloseable {
    private final String owner;
    private final long generation;
    private final TwistEventBus events;
    private final SessionClock clock;
    private final TwistTaskScope scope = new TwistTaskScope();

    public TwistActivationContext(String owner, TwistEventBus events, SessionClock clock) {
        if (owner == null || owner.isBlank()) throw new IllegalArgumentException("Owner is blank");
        this.owner = owner;
        this.events = Objects.requireNonNull(events, "events");
        this.clock = Objects.requireNonNull(clock, "clock");
        this.generation = events.generation();
    }

    public String owner() { return owner; }
    public SessionClock clock() { return clock; }
    public long generation() { return generation; }
    public boolean valid() { return !scope.isClosed() && events.generation() == generation; }

    public void subscribe(String type, Consumer<TwistEvent> handler) {
        if (!valid()) throw new IllegalStateException("Twist activation expired: " + owner);
        scope.own(events.subscribe(owner, type, event -> {
            if (valid()) handler.accept(event);
        }));
    }

    public void own(AutoCloseable handle) {
        scope.own(handle);
    }

    @Override
    public void close() {
        scope.close();
    }
}
