package net.mat0u5.lifeseries.config;

import net.mat0u5.lifeseries.LifeSeries;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.storage.LevelResource;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Optional;

/**
 * Keeps the season settings and the chosen series separate for every world.
 * The files in ./config/lifeseries are the template: a world copies them the first time it needs them,
 * and everything changed afterwards is written to the world's own lifeseries folder.
 * With no world open, every lookup falls back to the global files.
 */
public final class WorldOverrides {
    private static final String CURRENT_SERIES = "currentSeries";
    private static final Path GLOBAL_ROOT = Path.of("./config");

    private static Path worldRoot;
    private static WorldConfig worldConfig;

    private WorldOverrides() {}

    public static void open(MinecraftServer server) {
        worldRoot = server.getWorldPath(LevelResource.ROOT);
        worldConfig = new WorldConfig(worldRoot);
    }

    public static void close() {
        worldRoot = null;
        worldConfig = null;
    }

    public static String getSeriesId(String fallback) {
        if (worldConfig == null) return fallback;
        return worldConfig.getOrCreateProperty(CURRENT_SERIES, fallback);
    }

    public static void setSeriesId(String seriesId) {
        if (worldConfig == null) return;
        worldConfig.setProperty(CURRENT_SERIES, seriesId);
    }

    /**
     * Picks the folder a season config file should be read from, copying the global file into the world if needed.
     *
     * @param globalFolder folder of the global file, relative to ./config (e.g. "lifeseries/aprilfools")
     * @param fileName name of the config file
     * @return a folder relative to ./config: the world's folder, or globalFolder if no world folder is usable
     */
    public static String resolveFolder(String globalFolder, String fileName) {
        Optional<Path> worldFolder = findWorldFolder(globalFolder);
        if (worldFolder.isEmpty()) return globalFolder;

        Path globalFile = GLOBAL_ROOT.resolve(globalFolder).resolve(fileName);
        Path worldFile = worldFolder.get().resolve(fileName);

        try {
            // The config classes only accept folders relative to ./config
            String relativeFolder = GLOBAL_ROOT
                    .toAbsolutePath()
                    .normalize()
                    .relativize(worldFolder.get().toAbsolutePath().normalize())
                    .toString();

            if (Files.notExists(worldFile) && Files.exists(globalFile)) {
                Files.createDirectories(worldFolder.get());
                Files.copy(globalFile, worldFile);
            }
            return relativeFolder;
        } catch (IOException | IllegalArgumentException failure) {
            LifeSeries.LOGGER.error("Could not use a world specific {}, using the global one", fileName, failure);
            return globalFolder;
        }
    }

    public static Optional<Path> findWorldFolder(String globalFolder) {
        if (worldRoot == null) return Optional.empty();

        Path subFolder = Path
                .of(LifeSeries.MOD_ID)
                .relativize(Path.of(globalFolder));
        return Optional.of(worldRoot
                .resolve(LifeSeries.MOD_ID)
                .resolve("config")
                .resolve(subFolder));
    }
}
