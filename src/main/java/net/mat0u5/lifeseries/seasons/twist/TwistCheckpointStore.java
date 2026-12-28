package net.mat0u5.lifeseries.seasons.twist;

import java.io.InputStream;
import java.io.OutputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.HashMap;
import java.util.Map;
import java.util.Objects;
import java.util.Properties;

/** Atomic checkpoint persistence; the Minecraft integration supplies the world save path. */
public final class TwistCheckpointStore {
    private TwistCheckpointStore() {}

    public static void save(Path path, TwistCheckpoint checkpoint) throws java.io.IOException {
        Objects.requireNonNull(path);
        Objects.requireNonNull(checkpoint);
        Path absolute = path.toAbsolutePath();
        Path parent = absolute.getParent();
        Files.createDirectories(parent);
        Path temporary = Files.createTempFile(parent, ".twist-checkpoint-", ".tmp");
        try {
            Properties properties = new Properties();
            properties.putAll(checkpoint.fields());
            try (OutputStream output = Files.newOutputStream(temporary)) {
                properties.store(output, "Custom Life twist checkpoint");
            }
            Files.move(temporary, absolute, StandardCopyOption.ATOMIC_MOVE,
                    StandardCopyOption.REPLACE_EXISTING);
        } finally {
            Files.deleteIfExists(temporary);
        }
    }

    public static TwistCheckpoint load(Path path) throws java.io.IOException {
        Properties properties = new Properties();
        try (InputStream input = Files.newInputStream(path)) {
            properties.load(input);
        }
        Map<String, String> fields = new HashMap<>();
        for (String key : properties.stringPropertyNames()) fields.put(key, properties.getProperty(key));
        try {
            return TwistCheckpoint.fromFields(fields);
        } catch (RuntimeException invalid) {
            throw new java.io.IOException("Invalid twist checkpoint: " + path, invalid);
        }
    }
}
