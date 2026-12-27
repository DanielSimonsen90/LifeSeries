package net.mat0u5.lifeseries.seasons.twist;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

/**
 * Applies validated structural changes to active twists. Ownership-only changes
 * keep the existing twist instance and its cooldowns/state.
 *
 * The activation phase happens before deactivation, so failed activation can be
 * rolled back without touching the old selection. A deactivation failure is
 * surfaced explicitly: arbitrary gameplay side effects cannot be rolled back.
 */
public final class TwistTransitionCoordinator {
    private final TwistManager manager;
    private final Map<String, TwistDefinition> definitions;
    private Map<String, TwistOwnership> current = Map.of();

    public TwistTransitionCoordinator(TwistManager manager, Map<String, TwistDefinition> definitions) {
        this.manager = Objects.requireNonNull(manager);
        this.definitions = Map.copyOf(definitions);
    }

    public Map<String, TwistOwnership> current() {
        return current;
    }

    public void apply(TwistSelection requested) {
        Objects.requireNonNull(requested);
        Map<String, TwistOwnership> desired = requested.ownership();
        Set<String> enabled = desired.entrySet().stream()
                .filter(entry -> entry.getValue() != TwistOwnership.DISABLED)
                .map(Map.Entry::getKey).collect(java.util.stream.Collectors.toSet());
        List<String> errors = TwistValidator.validate(enabled, definitions);
        if (!errors.isEmpty()) throw new IllegalArgumentException(String.join("; ", errors));

        TwistTransitionPlan plan = TwistTransitionPlan.between(current, desired);
        List<String> newlyActivated = new ArrayList<>();
        try {
            for (String id : plan.activate().stream().sorted().toList()) {
                manager.activate(id);
                newlyActivated.add(id);
            }
        } catch (RuntimeException failure) {
            for (int i = newlyActivated.size() - 1; i >= 0; i--) {
                try { manager.deactivate(newlyActivated.get(i)); }
                catch (RuntimeException cleanup) { failure.addSuppressed(cleanup); }
            }
            throw failure;
        }

        // All activations succeeded. Old instances are released only now.
        for (String id : plan.deactivate().stream().sorted().toList()) manager.deactivate(id);
        current = Map.copyOf(new LinkedHashMap<>(desired));
    }
}
