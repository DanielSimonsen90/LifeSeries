package net.mat0u5.lifeseries.seasons.twist;

import java.io.IOException;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.function.BooleanSupplier;

/** Server-side profile operations. A caller supplies the authorized executor and live session adapter. */
public final class CustomLifeProfiles {
    private final CustomLifeProfileStore store;
    private final Map<String, TwistDefinition> definitions;
    private final Map<String, Map<String, CustomLifeProfile.SettingRule>> settingRules;
    private CustomLifeProfileStore.SavedProfile current;

    /**
     * Apply the candidate transactionally and return how to restore the previous runtime if publishing
     * the staged file fails. A failed apply must roll back its own partial changes before throwing.
     */
    @FunctionalInterface
    public interface LiveApply {
        Transition apply(Optional<CustomLifeProfile> previous, CustomLifeProfile candidate);
    }

    /** A live change that can still be undone until its profile is saved. */
    @FunctionalInterface
    public interface Transition {
        void rollback();

        /** Runs once the profile is saved, for whatever cannot be undone. */
        default void commit() {}
    }

    public CustomLifeProfiles(CustomLifeProfileStore store,
                              Map<String, TwistDefinition> definitions,
                              Map<String, Map<String, CustomLifeProfile.SettingRule>> settingRules) throws IOException {
        this.store = Objects.requireNonNull(store, "store");
        this.definitions = Map.copyOf(definitions);
        var rules = new LinkedHashMap<String, Map<String, CustomLifeProfile.SettingRule>>();
        settingRules.forEach((id, values) -> rules.put(id, Map.copyOf(values)));
        this.settingRules = Map.copyOf(rules);
        current = store.load().orElse(null);
        if (current != null) {
            var errors = validate(current.profile());
            if (!errors.isEmpty()) throw new IOException("Invalid saved Custom Life profile: " + String.join("; ", errors));
        }
    }

    public synchronized List<String> list() {
        return current == null ? List.of() : List.of(current.profile().id());
    }

    public synchronized Optional<CustomLifeProfileStore.SavedProfile> read() {
        return Optional.ofNullable(current);
    }

    public List<String> validate(CustomLifeProfile profile) {
        return profile.validate(definitions, settingRules);
    }

    /** Save desired settings without changing the preset or its running session. */
    public CustomLifeProfileStore.SavedProfile saveDesired(
            BooleanSupplier canApply, long expectedRevision, CustomLifeProfile candidate) throws IOException {
        return apply(canApply, expectedRevision, candidate, (previous, next) -> () -> {});
    }

    /** A revision of zero is expected when creating the first saved profile. */
    public synchronized CustomLifeProfileStore.SavedProfile apply(
            BooleanSupplier canApply, long expectedRevision, CustomLifeProfile candidate, LiveApply live)
            throws IOException {
        if (!canApply.getAsBoolean()) throw new SecurityException("Only a session executor can apply a profile");
        long revision = current == null ? 0 : current.revision();
        if (expectedRevision != revision) {
            throw new IllegalStateException("Profile changed since it was read. Read it again before applying your changes.");
        }
        var errors = validate(candidate);
        if (!errors.isEmpty()) throw new IllegalArgumentException(String.join("; ", errors));

        var next = new CustomLifeProfileStore.SavedProfile(Math.incrementExact(revision), candidate);
        try (var pending = store.prepare(next)) {
            Optional<CustomLifeProfile> previous = read().map(CustomLifeProfileStore.SavedProfile::profile);
            Transition transition = Objects.requireNonNull(live.apply(previous, candidate), "live transition");
            try {
                pending.commit();
            } catch (IOException | RuntimeException failure) {
                try {
                    transition.rollback();
                } catch (RuntimeException rollbackFailure) {
                    failure.addSuppressed(rollbackFailure);
                }
                throw failure;
            }
            current = next;
            transition.commit();
            return next;
        }
    }
}
