package net.mat0u5.lifeseries.seasons.twist;

import java.util.LinkedHashSet;
import java.util.Map;
import java.util.Set;

/** Pure diff: ownership migration does not deactivate a running twist. */
public record TwistTransitionPlan(Set<String> activate, Set<String> deactivate, Set<String> preserve) {
    public TwistTransitionPlan {
        activate = Set.copyOf(activate);
        deactivate = Set.copyOf(deactivate);
        preserve = Set.copyOf(preserve);
    }

    public static TwistTransitionPlan between(Map<String, TwistOwnership> current,
                                               Map<String, TwistOwnership> next) {
        Set<String> activate = new LinkedHashSet<>();
        Set<String> deactivate = new LinkedHashSet<>();
        Set<String> preserve = new LinkedHashSet<>();
        Set<String> ids = new LinkedHashSet<>(current.keySet());
        ids.addAll(next.keySet());
        for (String id : ids) {
            boolean before = current.getOrDefault(id, TwistOwnership.DISABLED) != TwistOwnership.DISABLED;
            boolean after = next.getOrDefault(id, TwistOwnership.DISABLED) != TwistOwnership.DISABLED;
            if (before && after) preserve.add(id);
            else if (before) deactivate.add(id);
            else if (after) activate.add(id);
        }
        return new TwistTransitionPlan(activate, deactivate, preserve);
    }
}
