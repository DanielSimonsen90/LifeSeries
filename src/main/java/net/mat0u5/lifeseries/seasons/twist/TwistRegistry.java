package net.mat0u5.lifeseries.seasons.twist;

import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;
import java.util.function.Supplier;

/** A registry of factories, never shared mutable twist instances. */
public final class TwistRegistry {
    private final Map<String, Supplier<? extends Twist>> factories = new LinkedHashMap<>();

    public void register(String id, Supplier<? extends Twist> factory) {
        if (id == null || id.isBlank()) throw new IllegalArgumentException("Twist ID must not be blank");
        Objects.requireNonNull(factory, "factory");
        if (factories.putIfAbsent(id, factory) != null) {
            throw new IllegalArgumentException("Duplicate twist ID: " + id);
        }
    }

    public Twist create(String id) {
        Supplier<? extends Twist> factory = factories.get(id);
        if (factory == null) throw new IllegalArgumentException("Unknown twist: " + id);
        Twist twist = Objects.requireNonNull(factory.get(), "Twist factory returned null: " + id);
        if (!id.equals(twist.id())) throw new IllegalStateException("Twist ID mismatch: " + id);
        return twist;
    }

    public boolean contains(String id) {
        return factories.containsKey(id);
    }

    public Collection<String> ids() {
        return java.util.List.copyOf(factories.keySet());
    }
}
