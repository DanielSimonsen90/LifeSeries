package net.mat0u5.lifeseries.seasons.twist;

import java.util.LinkedHashSet;
import java.util.Map;
import java.util.Set;

/** Immutable desired twist ownership, with no overlapping ownership. */
public record TwistSelection(Map<String, TwistOwnership> ownership) {
    public TwistSelection {
        ownership = Map.copyOf(ownership);
    }

    public Set<String> persistent() {
        return select(TwistOwnership.PERSISTENT);
    }

    public Set<String> rotating() {
        return select(TwistOwnership.ROTATING);
    }

    private Set<String> select(TwistOwnership mode) {
        Set<String> result = new LinkedHashSet<>();
        ownership.keySet().stream().sorted().forEach(id -> {
            if (ownership.get(id) == mode) result.add(id);
        });
        return Set.copyOf(result);
    }
}
