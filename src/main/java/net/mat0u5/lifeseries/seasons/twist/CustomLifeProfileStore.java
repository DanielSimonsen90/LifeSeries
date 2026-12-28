package net.mat0u5.lifeseries.seasons.twist;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Optional;
import java.util.Properties;

/** Persists desired profile configuration separately from the world checkpoint. */
public final class CustomLifeProfileStore {
    private final Path path;

    public CustomLifeProfileStore(Path path) {
        this.path = path.toAbsolutePath();
    }

    public record SavedProfile(long revision, CustomLifeProfile profile) {
        public SavedProfile {
            if (revision < 1) throw new IllegalArgumentException("Profile revision must be positive");
            java.util.Objects.requireNonNull(profile, "profile");
        }
    }

    public Optional<SavedProfile> load() throws IOException {
        Properties data = new Properties();
        try (var input = Files.newInputStream(path)) {
            data.load(input);
        } catch (java.nio.file.NoSuchFileException absent) {
            return Optional.empty();
        } catch (IllegalArgumentException malformed) {
            throw new IOException("Malformed Custom Life profile: " + path, malformed);
        }
        try {
            int version = Integer.parseInt(required(data, "schema"));
            if (version != CustomLifeProfile.CURRENT_SCHEMA_VERSION) {
                throw new IllegalArgumentException("Unsupported profile schema version: " + version);
            }
            long revision = Long.parseLong(required(data, "revision"));
            var rotation = new CustomLifeProfile.Rotation(
                    parseBoolean(required(data, "rotation.enabled")),
                    Integer.parseInt(required(data, "rotation.maxConcurrent")));
            Map<String, TwistOwnership> selection = new LinkedHashMap<>();
            Map<String, Map<String, CustomLifeProfile.SettingValue>> settings = new LinkedHashMap<>();
            for (String key : data.stringPropertyNames()) {
                if (key.startsWith("ownership.")) {
                    String twist = key.substring("ownership.".length());
                    selection.put(twist, TwistOwnership.valueOf(required(data, key)));
                } else if (key.startsWith("setting.")) {
                    String[] address = key.split("\\.", 3);
                    if (address.length != 3 || address[1].isBlank() || address[2].isBlank()) {
                        throw new IllegalArgumentException("Invalid setting address: " + key);
                    }
                    settings.computeIfAbsent(address[1], ignored -> new LinkedHashMap<>())
                            .put(address[2], decode(required(data, key)));
                }
            }
            return Optional.of(new SavedProfile(revision, new CustomLifeProfile(version,
                    required(data, "id"), new TwistSelection(selection), rotation, settings)));
        } catch (IllegalArgumentException invalid) {
            throw new IOException("Invalid Custom Life profile: " + invalid.getMessage(), invalid);
        }
    }

    public void save(SavedProfile saved) throws IOException {
        try (PreparedSave pending = prepare(saved)) {
            pending.commit();
        }
    }

    PreparedSave prepare(SavedProfile saved) throws IOException {
        var profile = saved.profile();
        if (profile.schemaVersion() != CustomLifeProfile.CURRENT_SCHEMA_VERSION) {
            throw new IllegalArgumentException("Unsupported profile schema version: " + profile.schemaVersion());
        }
        Properties data = new Properties();
        data.setProperty("schema", Integer.toString(profile.schemaVersion()));
        data.setProperty("revision", Long.toString(saved.revision()));
        data.setProperty("id", profile.id());
        data.setProperty("rotation.enabled", Boolean.toString(profile.rotation().enabled()));
        data.setProperty("rotation.maxConcurrent", Integer.toString(profile.rotation().maxConcurrent()));
        profile.selection().ownership().forEach((twist, owner) ->
                data.setProperty("ownership." + twist, owner.name()));
        profile.settings().forEach((twist, values) -> {
            if (twist.isBlank() || twist.contains(".")) {
                throw new IllegalArgumentException("Invalid twist ID for a setting: " + twist);
            }
            values.forEach((key, value) -> {
                if (key.isBlank()) throw new IllegalArgumentException("Blank setting ID for " + twist);
                data.setProperty("setting." + twist + "." + key, encode(value));
            });
        });

        Path parent = path.getParent();
        Files.createDirectories(parent);
        Path temporary = Files.createTempFile(parent, ".custom-life-profile-", ".tmp");
        try (var output = Files.newOutputStream(temporary)) {
            data.store(output, "Custom Life desired profile");
        } catch (IOException failure) {
            try {
                Files.deleteIfExists(temporary);
            } catch (IOException cleanup) {
                failure.addSuppressed(cleanup);
            }
            throw failure;
        }
        return new PreparedSave(temporary);
    }

    final class PreparedSave implements AutoCloseable {
        private final Path temporary;
        private boolean committed;

        private PreparedSave(Path temporary) {
            this.temporary = temporary;
        }

        void commit() throws IOException {
            Files.move(temporary, path, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
            committed = true;
        }

        @Override
        public void close() throws IOException {
            if (!committed) Files.deleteIfExists(temporary);
        }
    }

    private static String required(Properties data, String key) {
        String value = data.getProperty(key);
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
        if (value instanceof CustomLifeProfile.Flag flag) return "flag:" + flag.value();
        if (value instanceof CustomLifeProfile.WholeNumber whole) return "whole:" + whole.value();
        if (value instanceof CustomLifeProfile.DecimalNumber decimal) return "decimal:" + decimal.value();
        if (value instanceof CustomLifeProfile.Text text) return "text:" + text.value();
        throw new IllegalArgumentException("Unsupported profile setting: " + value);
    }

    private static CustomLifeProfile.SettingValue decode(String encoded) {
        String[] parts = encoded.split(":", 2);
        if (parts.length != 2) throw new IllegalArgumentException("Malformed profile setting");
        String value = parts[1];
        return switch (parts[0]) {
            case "flag" -> new CustomLifeProfile.Flag(parseBoolean(value));
            case "whole" -> new CustomLifeProfile.WholeNumber(Long.parseLong(value));
            case "decimal" -> new CustomLifeProfile.DecimalNumber(Double.parseDouble(value));
            case "text" -> new CustomLifeProfile.Text(value);
            default -> throw new IllegalArgumentException("Unknown profile setting type: " + parts[0]);
        };
    }
}
