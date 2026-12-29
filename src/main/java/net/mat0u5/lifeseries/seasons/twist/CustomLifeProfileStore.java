package net.mat0u5.lifeseries.seasons.twist;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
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
            var entries = CustomLifeProfileCodec.entries(data);
            var profile = CustomLifeProfileCodec.fromEntries(entries);
            long revision = Long.parseLong(CustomLifeProfileCodec.required(entries, "revision"));
            return Optional.of(new SavedProfile(revision, profile));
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
        CustomLifeProfileCodec.toEntries(profile).forEach(data::setProperty);
        data.setProperty("revision", Long.toString(saved.revision()));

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
}
