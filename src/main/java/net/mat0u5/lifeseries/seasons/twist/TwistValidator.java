package net.mat0u5.lifeseries.seasons.twist;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/** Pure validation before runtime activation; returns actionable errors. */
public final class TwistValidator {
    private TwistValidator() {}

    public static List<String> validate(Set<String> enabled, Map<String, TwistDefinition> definitions) {
        List<String> errors = new ArrayList<>();
        Set<String> reportedConflicts = new HashSet<>();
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
                if (!enabled.contains(conflict)) continue;
                String first = id.compareTo(conflict) < 0 ? id : conflict;
                String second = id.compareTo(conflict) < 0 ? conflict : id;
                if (reportedConflicts.add(first + ":" + second)) {
                    errors.add(first + " conflicts with " + second);
                }
            }
        }
        return List.copyOf(errors);
    }
}
