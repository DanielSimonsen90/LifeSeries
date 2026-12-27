package net.mat0u5.lifeseries.seasons.twist;

import java.util.Set;

/** Immutable twist metadata, independent of any particular season. */
public record TwistDefinition(String id, Set<String> dependencies, Set<String> conflicts) {
    public TwistDefinition {
        if (id == null || id.isBlank()) throw new IllegalArgumentException("Blank twist ID");
        dependencies = Set.copyOf(dependencies);
        conflicts = Set.copyOf(conflicts);
        if (dependencies.contains(id) || conflicts.contains(id)) {
            throw new IllegalArgumentException("Twist cannot depend on or conflict with itself: " + id);
        }
    }
}
