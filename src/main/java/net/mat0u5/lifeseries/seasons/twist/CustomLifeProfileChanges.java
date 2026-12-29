package net.mat0u5.lifeseries.seasons.twist;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.TreeSet;

/** Describes what replacing one profile with another changes, for an executor to read before applying. */
public final class CustomLifeProfileChanges {
    private CustomLifeProfileChanges() {}

    /** One line per changed entry, in key order. An empty previous map describes a first profile. */
    public static List<String> describe(Map<String, String> previous, Map<String, String> next) {
        var keys = new TreeSet<>(previous.keySet());
        keys.addAll(next.keySet());
        List<String> changes = new ArrayList<>();
        for (String key : keys) {
            String before = previous.get(key);
            String after = next.get(key);
            if (Objects.equals(before, after)) continue;
            changes.add(name(key) + ": " + value(key, before) + " -> " + value(key, after));
        }
        return List.copyOf(changes);
    }

    private static String name(String key) {
        if (key.startsWith(CustomLifeProfileCodec.OWNERSHIP_PREFIX)) {
            return key.substring(CustomLifeProfileCodec.OWNERSHIP_PREFIX.length());
        } else if (key.startsWith(CustomLifeProfileCodec.SETTING_PREFIX)) {
            return key.substring(CustomLifeProfileCodec.SETTING_PREFIX.length());
        }
        return key;
    }

    private static String value(String key, String encoded) {
        if (key.startsWith(CustomLifeProfileCodec.OWNERSHIP_PREFIX)) {
            return encoded == null ? "disabled" : encoded.toLowerCase(Locale.ROOT);
        } else if (encoded == null) return "default";
        return key.startsWith(CustomLifeProfileCodec.SETTING_PREFIX) ? CustomLifeProfileCodec.plain(encoded) : encoded;
    }
}
