package net.mat0u5.lifeseries.seasons.twist;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Properties;
import java.util.TreeMap;

/**
 * The flat {@code key=value} form of a profile, shared by the profile file and the executor GUI.
 * The revision is not part of the profile and is carried separately.
 */
public final class CustomLifeProfileCodec {
    public static final String OWNERSHIP_PREFIX = "ownership.";
    public static final String SETTING_PREFIX = "setting.";
    public static final String ID = "id";
    public static final String SCHEMA = "schema";
    public static final String ROTATION_ENABLED = "rotation.enabled";
    public static final String ROTATION_MAX = "rotation.maxConcurrent";
    private static final String FLAG = "flag:";
    private static final String WHOLE = "whole:";
    private static final String DECIMAL = "decimal:";
    private static final String TEXT = "text:";

    private CustomLifeProfileCodec() {}

    public static Map<String, String> toEntries(CustomLifeProfile profile) {
        Map<String, String> entries = new TreeMap<>();
        entries.put(SCHEMA, Integer.toString(profile.schemaVersion()));
        entries.put(ID, profile.id());
        entries.put(ROTATION_ENABLED, Boolean.toString(profile.rotation().enabled()));
        entries.put(ROTATION_MAX, Integer.toString(profile.rotation().maxConcurrent()));
        profile
                .selection()
                .ownership()
                .forEach((twist, owner) -> entries.put(OWNERSHIP_PREFIX + twist, owner.name()));
        profile.settings().forEach((twist, values) -> {
            if (twist.isBlank() || twist.contains(".")) {
                throw new IllegalArgumentException("Invalid twist ID for a setting: " + twist);
            }
            values.forEach((key, value) -> {
                if (key.isBlank()) throw new IllegalArgumentException("Blank setting ID for " + twist);
                entries.put(settingKey(twist, key), encode(value));
            });
        });
        return entries;
    }

    /** Throws {@link IllegalArgumentException} for a missing or malformed entry. */
    public static CustomLifeProfile fromEntries(Map<String, String> entries) {
        int version = Integer.parseInt(required(entries, SCHEMA));

        if (version != CustomLifeProfile.CURRENT_SCHEMA_VERSION) {
            throw new IllegalArgumentException("Unsupported profile schema version: " + version);
        }
        var rotation = new CustomLifeProfile.Rotation(
                parseBoolean(required(entries, ROTATION_ENABLED)),
                Integer.parseInt(required(entries, ROTATION_MAX)));
        Map<String, TwistOwnership> selection = new LinkedHashMap<>();
        Map<String, Map<String, CustomLifeProfile.SettingValue>> settings = new LinkedHashMap<>();
        for (String key : entries.keySet()) {
            if (key.startsWith(OWNERSHIP_PREFIX)) {
                String twist = key.substring(OWNERSHIP_PREFIX.length());
                selection.put(twist, TwistOwnership.valueOf(required(entries, key)));
            } else if (key.startsWith(SETTING_PREFIX)) {
                String[] address = key.split("\\.", 3);

                if (address.length != 3 || address[1].isBlank() || address[2].isBlank()) {
                    throw new IllegalArgumentException("Invalid setting address: " + key);
                }
                settings
                        .computeIfAbsent(address[1], ignored -> new LinkedHashMap<>())
                        .put(address[2], decode(address[1] + "." + address[2], required(entries, key)));
            }
        }
        return new CustomLifeProfile(version, required(entries, ID), new TwistSelection(selection), rotation, settings);
    }

    public static String settingKey(String twist, String key) {
        return SETTING_PREFIX + twist + "." + key;
    }

    public static String flag(boolean value) { return FLAG + value; }

    public static String whole(String value) { return WHOLE + value; }

    public static String text(String value) { return TEXT + value; }

    /** The value of an encoded setting without its type. */
    public static String plain(String encoded) {
        return encoded.substring(encoded.indexOf(':') + 1);
    }

    static Map<String, String> entries(Properties data) {
        Map<String, String> entries = new TreeMap<>();
        data
                .stringPropertyNames()
                .forEach(key -> entries.put(key, data.getProperty(key)));
        return entries;
    }

    static String required(Map<String, String> entries, String key) {
        String value = entries.get(key);
        if (value == null) throw new IllegalArgumentException("Missing profile field: " + key);
        return value;
    }

    private static boolean parseBoolean(String value) {
        return switch (value) {
            case "true" -> true;
            case "false" -> false;
            default -> throw new IllegalArgumentException("Invalid boolean: " + value);
        };
    }

    private static String encode(CustomLifeProfile.SettingValue value) {
        if (value instanceof CustomLifeProfile.Flag flag) return FLAG + flag.value();
        else if (value instanceof CustomLifeProfile.WholeNumber whole) return WHOLE + whole.value();
        else if (value instanceof CustomLifeProfile.DecimalNumber decimal) return DECIMAL + decimal.value();
        else if (value instanceof CustomLifeProfile.Text text) return TEXT + text.value();
        throw new IllegalArgumentException("Unsupported profile setting: " + value);
    }

    private static CustomLifeProfile.SettingValue decode(String setting, String encoded) {
        try {
            return decodeValue(encoded);
        } catch (IllegalArgumentException invalid) {
            String message = "Invalid setting " + setting + ": \"" + plain(encoded) + "\" is not a valid value";
            throw new IllegalArgumentException(message, invalid);
        }
    }

    private static CustomLifeProfile.SettingValue decodeValue(String encoded) {
        String[] parts = encoded.split(":", 2);
        if (parts.length != 2) throw new IllegalArgumentException("Malformed profile setting");
        String value = parts[1];
        return switch (parts[0] + ":") {
            case FLAG -> new CustomLifeProfile.Flag(parseBoolean(value));
            case WHOLE -> new CustomLifeProfile.WholeNumber(Long.parseLong(value));
            case DECIMAL -> new CustomLifeProfile.DecimalNumber(Double.parseDouble(value));
            case TEXT -> new CustomLifeProfile.Text(value);
            default -> throw new IllegalArgumentException("Unknown profile setting type: " + parts[0]);
        };
    }
}
