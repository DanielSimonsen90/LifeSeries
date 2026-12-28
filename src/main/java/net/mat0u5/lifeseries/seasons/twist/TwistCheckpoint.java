package net.mat0u5.lifeseries.seasons.twist;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;

/**
 * Immutable durable checkpoint. Only persistent logical state belongs here;
 * live entity IDs, subscriptions and callbacks must be recreated or discarded.
 */
public record TwistCheckpoint(long sessionGeneration, long elapsedTicks,
                              Map<String, TwistOwnership> ownership,
                              Map<String, String> state, SessionTime sessionTime) {
    /** Session timers can diverge from logical ticks after a pause or administrator adjustment. */
    public record SessionTime(long elapsedMicros, long totalElapsedMicros) {}

    public TwistCheckpoint(long sessionGeneration, long elapsedTicks, Map<String, TwistOwnership> ownership,
                           Map<String, String> state) {
        this(sessionGeneration, elapsedTicks, ownership, state, null);
    }

    public TwistCheckpoint {
        if (sessionGeneration < 0 || elapsedTicks < 0)
            throw new IllegalArgumentException("Negative checkpoint counter");
        ownership = Map.copyOf(Objects.requireNonNull(ownership));
        state = Map.copyOf(Objects.requireNonNull(state));
        if (ownership.keySet().stream().anyMatch(id -> id == null || id.isBlank()))
            throw new IllegalArgumentException("Blank twist ID");
        if (state.keySet().stream().anyMatch(id -> id == null || id.isBlank()))
            throw new IllegalArgumentException("Blank state key");
    }

    /** Encode a versioned checkpoint without requiring Minecraft classes. */
    public Map<String, String> fields() {
        Map<String, String> result = new LinkedHashMap<>();
        result.put("version", "1");
        result.put("generation", Long.toString(sessionGeneration));
        result.put("ticks", Long.toString(elapsedTicks));
        if (sessionTime != null) {
            result.put("session.elapsedMicros", Long.toString(sessionTime.elapsedMicros()));
            result.put("session.totalElapsedMicros", Long.toString(sessionTime.totalElapsedMicros()));
        }
        ownership.entrySet().stream().sorted(Map.Entry.comparingByKey()).forEach(entry ->
                result.put("twist." + escape(entry.getKey()), entry.getValue().name()));
        state.entrySet().stream().sorted(Map.Entry.comparingByKey()).forEach(entry ->
                result.put("state." + escape(entry.getKey()), entry.getValue()));
        return Map.copyOf(result);
    }

    public static TwistCheckpoint fromFields(Map<String, String> fields) {
        if (!"1".equals(fields.get("version")))
            throw new IllegalArgumentException("Unsupported twist checkpoint version");
        long generation = Long.parseLong(fields.get("generation"));
        long ticks = Long.parseLong(fields.get("ticks"));
        Map<String, TwistOwnership> ownership = new LinkedHashMap<>();
        Map<String, String> state = new LinkedHashMap<>();
        for (Map.Entry<String, String> entry : fields.entrySet()) {
            String key = entry.getKey();
            if (key.startsWith("twist.")) {
                String id = unescape(key.substring(6));
                if (ownership.put(id, TwistOwnership.valueOf(entry.getValue())) != null)
                    throw new IllegalArgumentException("Duplicate twist: " + id);
            } else if (key.startsWith("state.")) {
                String id = unescape(key.substring(6));
                if (state.put(id, entry.getValue()) != null)
                    throw new IllegalArgumentException("Duplicate state: " + id);
            }
        }
        SessionTime sessionTime = null;
        if (fields.containsKey("session.elapsedMicros") || fields.containsKey("session.totalElapsedMicros")) {
            sessionTime = new SessionTime(Long.parseLong(fields.get("session.elapsedMicros")),
                    Long.parseLong(fields.get("session.totalElapsedMicros")));
        }
        return new TwistCheckpoint(generation, ticks, ownership, state, sessionTime);
    }

    private static String escape(String key) {
        return key.replace("%", "%25").replace(".", "%2E");
    }
    private static String unescape(String key) {
        // Decode in reverse order to prevent double decoding.
        return key.replace("%2E", ".").replace("%25", "%");
    }
}
