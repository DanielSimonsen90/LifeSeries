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
 * On failure, restores removed activations from their logical snapshots.
 * Lifecycle hooks must confine reversible gameplay changes to their scopes.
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

    void reconcileActive() {
        Map<String, TwistOwnership> recovered = new LinkedHashMap<>(current);
        recovered.entrySet().removeIf(entry -> entry.getValue() != TwistOwnership.DISABLED
                && !manager.isActive(entry.getKey()));
        current = Map.copyOf(recovered);
    }

    public void apply(TwistSelection requested) {
        apply(requested, TwistManager.State.ACTIVE, Map.of());
    }

    void apply(TwistSelection requested, TwistManager.State state, Map<String, String> restored) {
        Objects.requireNonNull(requested);
        Map<String, TwistOwnership> desired = requested.ownership();
        Set<String> enabled = desired.entrySet().stream()
                .filter(entry -> entry.getValue() != TwistOwnership.DISABLED)
                .map(Map.Entry::getKey).collect(java.util.stream.Collectors.toSet());
        List<String> errors = TwistValidator.validate(enabled, definitions);
        if (!errors.isEmpty()) throw new IllegalArgumentException(String.join("; ", errors));

        TwistTransitionPlan plan = TwistTransitionPlan.between(current, desired);
        List<TwistManager.Snapshot> removals = plan.deactivate().stream().sorted()
                .map(manager::snapshot).toList();
        List<TwistManager.Snapshot> attemptedRemovals = new ArrayList<>();
        List<String> newlyActivated = new ArrayList<>();
        try {
            for (String id : plan.activate().stream().sorted().toList()) {
                manager.activate(id, state, restored.get(id));
                newlyActivated.add(id);
            }
            for (TwistManager.Snapshot removal : removals) {
                attemptedRemovals.add(removal);
                manager.deactivate(removal.id());
            }
        } catch (RuntimeException failure) {
            for (int i = newlyActivated.size() - 1; i >= 0; i--) {
                try { manager.deactivate(newlyActivated.get(i)); }
                catch (RuntimeException cleanup) { failure.addSuppressed(cleanup); }
            }
            Map<String, TwistOwnership> recovered = new LinkedHashMap<>(current);
            for (TwistManager.Snapshot removal : attemptedRemovals) {
                try { manager.restore(removal); }
                catch (RuntimeException recovery) {
                    recovered.remove(removal.id());
                    failure.addSuppressed(recovery);
                }
            }
            current = Map.copyOf(recovered);
            throw failure;
        }

        current = Map.copyOf(new LinkedHashMap<>(desired));
    }
}
