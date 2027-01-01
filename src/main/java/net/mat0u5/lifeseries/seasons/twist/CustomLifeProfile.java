package net.mat0u5.lifeseries.seasons.twist;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.TreeSet;
import java.util.function.Predicate;

/** Server-owned desired configuration, independent of world checkpoints. */
public record CustomLifeProfile(
        int schemaVersion,
        String id,
        TwistSelection selection,
        Rotation rotation,
        Map<String, Map<String, SettingValue>> settings) {
    public static final int CURRENT_SCHEMA_VERSION = 1;

    public CustomLifeProfile {
        Objects.requireNonNull(id, "id");
        Objects.requireNonNull(selection, "selection");
        Objects.requireNonNull(rotation, "rotation");
        var copy = new java.util.LinkedHashMap<String, Map<String, SettingValue>>();
        settings.forEach((twist, values) -> copy.put(twist, Map.copyOf(values)));
        settings = Map.copyOf(copy);
    }

    public record Rotation(boolean enabled, int maxConcurrent) {}

    public sealed interface SettingValue permits Flag, WholeNumber, DecimalNumber, Text {}

    public record Flag(boolean value) implements SettingValue {}

    public record WholeNumber(long value) implements SettingValue {}

    public record DecimalNumber(double value) implements SettingValue {
        public DecimalNumber {
            if (!Double.isFinite(value)) throw new IllegalArgumentException("Expected a finite decimal setting");
        }
    }

    public record Text(String value) implements SettingValue {
        public Text {
            Objects.requireNonNull(value, "value");
        }
    }

    /** Settings may be omitted so the mechanic can keep its own defaults. */
    public record SettingRule(
            Class<? extends SettingValue> type,
            Predicate<SettingValue> accepts,
            String expected,
            List<String> choices) {
        public SettingRule {
            Objects.requireNonNull(type, "type");
            Objects.requireNonNull(accepts, "accepts");
            Objects.requireNonNull(expected, "expected");
            choices = List.copyOf(choices);
        }

        public SettingRule(Class<? extends SettingValue> type, Predicate<SettingValue> accepts, String expected) {
            this(type, accepts, expected, List.of());
        }

        public boolean matches(SettingValue value) {
            return type.isInstance(value) && accepts.test(value);
        }
    }

    public List<String> validate(
            Map<String, TwistDefinition> definitions,
            Map<String, Map<String, SettingRule>> settingRules) {
        List<String> errors = new ArrayList<>();
        if (schemaVersion != CURRENT_SCHEMA_VERSION) {
            errors.add("Unsupported profile schema version: " + schemaVersion);
        }
        if (!id.matches("[a-z0-9][a-z0-9_-]*")) {
            errors.add("Invalid profile ID: use lowercase letters, digits, hyphens or underscores");
        }

        Set<String> selected = new TreeSet<>(selection.ownership().keySet());
        selected.addAll(settings.keySet());
        for (String twist : selected) {
            if (!definitions.containsKey(twist)) errors.add("Unknown twist: " + twist);
        }

        Set<String> active = new TreeSet<>(selection.persistent());
        if (rotation.enabled()) {
            if (rotation.maxConcurrent() < 1) errors.add("Rotation requires a positive concurrent twist limit");
            if (selection.rotating().isEmpty()) errors.add("Rotation requires at least one eligible twist");
            active.addAll(selection.rotating());
        }
        active.retainAll(definitions.keySet());
        errors.addAll(TwistValidator.validate(active, definitions));

        for (String twist : new TreeSet<>(settings.keySet())) {
            if (!definitions.containsKey(twist)) continue;
            var rules = settingRules.getOrDefault(twist, Map.of());
            var values = settings.get(twist);
            for (String key : new TreeSet<>(values.keySet())) {
                SettingRule rule = rules.get(key);
                if (rule == null) errors.add("Unknown setting: " + twist + "." + key);
                else if (!rule.matches(values.get(key))) {
                    errors.add("Invalid setting " + twist + "." + key + ": expected " + rule.expected());
                }
            }
        }
        return List.copyOf(errors);
    }
}
