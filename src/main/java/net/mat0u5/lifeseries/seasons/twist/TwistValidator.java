package net.mat0u5.lifeseries.seasons.twist;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;

/** Pure validation before runtime activation; returns all actionable errors. */
public final class TwistValidator {
    private TwistValidator() {}

    public static List<String> validate(Set<String> enabled, Map<String, TwistDefinition> definitions) {
        List<String> errors = new ArrayList<>();
        for (String id : enabled.stream().sorted().toList()) {
            TwistDefinition definition = definitions.get(id);
            if (definition == null) {
                errors.add("Unknown twist: " + id);
                continue;
            }
            for (String dependency : definition.dependencies().stream().sorted().toList()) {
                if (!enabled.contains(dependency)) errors.add(id + " requires " + dependency);
            }
            for (String conflict : definition.conflicts().stream().sorted().toList()) {
                if (enabled.contains(conflict) && id.compareTo(conflict) < 0) {
                    errors.add(id + " conflicts with " + conflict);
                } else if (enabled.contains(conflict) && !definitions.containsKey(conflict)) {
                    errors.add(id + " conflicts with " + conflict);
                }
            }
        }
        return List.copyOf(errors);
    }
}
