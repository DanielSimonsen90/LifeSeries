package net.mat0u5.lifeseries.seasons.twist;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.function.Consumer;

/**
 * Synchronous, deterministic dispatch. A subscription belongs to a twist activation,
 * not a season. Snapshot iteration permits unsubscribe during callbacks.
 */
public final class TwistEventBus {
    private final Map<String, List<Subscription>> listeners = new LinkedHashMap<>();
    private long generation;

    public TwistEventBus(long generation) {
        if (generation < 0) throw new IllegalArgumentException("Negative generation");
        this.generation = generation;
    }

    public long generation() { return generation; }

    public void nextGeneration() {
        advancePast(generation);
    }

    void advancePast(long previous) {
        generation = Math.addExact(Math.max(generation, previous), 1);
        listeners.clear();
    }

    public AutoCloseable subscribe(String owner, String type, Consumer<TwistEvent> handler) {
        if (owner == null || owner.isBlank()) throw new IllegalArgumentException("Owner is blank");
        if (type == null || type.isBlank()) throw new IllegalArgumentException("Event type is blank");
        Objects.requireNonNull(handler, "handler");
        Subscription subscription = new Subscription(owner, generation, handler);
        listeners.computeIfAbsent(type, ignored -> new ArrayList<>()).add(subscription);
        return () -> unsubscribe(type, subscription);
    }

    public void publish(TwistEvent event) {
        if (event.sessionGeneration() != generation) return;
        RuntimeException failure = null;
        for (Subscription subscription : List.copyOf(listeners.getOrDefault(event.type(), List.of()))) {
            if (subscription.generation() == generation
                    && listeners.getOrDefault(event.type(), List.of()).contains(subscription)) {
                try {
                    subscription.handler().accept(event);
                } catch (RuntimeException exception) {
                    if (failure == null) failure = new IllegalStateException("Twist event handler failed: " + event.type());
                    failure.addSuppressed(exception);
                }
            }
        }
        if (failure != null) throw failure;
    }

    public void unsubscribeOwner(String owner) {
        listeners.values().forEach(list -> list.removeIf(subscription -> subscription.owner().equals(owner)));
        listeners.entrySet().removeIf(entry -> entry.getValue().isEmpty());
    }

    private void unsubscribe(String type, Subscription subscription) {
        List<Subscription> list = listeners.get(type);
        if (list == null) return;
        list.remove(subscription);
        if (list.isEmpty()) listeners.remove(type);
    }

    private record Subscription(String owner, long generation, Consumer<TwistEvent> handler) {}
}
