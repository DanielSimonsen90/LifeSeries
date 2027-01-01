package net.mat0u5.lifeseries.seasons.season.wildlife.wildcards.wildcard.trivia;

import net.mat0u5.lifeseries.LifeSeries;
import org.jetbrains.annotations.Nullable;

import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

/** The layout of {@code config/lifeseries/trivia}: question packs in {@code packs/<pack>}, personal questions in {@code players/<name>}. */
public final class TriviaFolders {
    public static final Path ROOT = Path.of("./config/lifeseries/trivia");
    public static final Path PACKS = ROOT.resolve("packs");
    public static final Path PLAYERS = ROOT.resolve("players");
    private static final Path LEGACY_PACKS = Path.of("./config/lifeseries/wildlife/questions");

    private TriviaFolders() {}

    /** Creates the pack and player folders, and moves packs from {@code wildlife/questions} into the pack folder. */
    public static void createFolders() {
        try {
            Files.createDirectories(PACKS);
            Files.createDirectories(PLAYERS);
            moveLegacyPacks();
        } catch (IOException e) {
            LifeSeries.LOGGER.error("Failed to set up the trivia folders in {}", ROOT, e);
        }
    }

    /** @return the player's question folder, matched regardless of casing, or null if they have none */
    @Nullable
    public static Path findPlayerFolder(String playerName) {
        File[] folders = PLAYERS
                .toFile()
                .listFiles(file -> file.isDirectory() && file.getName().equalsIgnoreCase(playerName));
        if (folders == null || folders.length == 0) return null;
        return folders[0].toPath();
    }

    private static void moveLegacyPacks() throws IOException {
        File[] packs = LEGACY_PACKS.toFile().listFiles(File::isDirectory);
        if (packs == null) return;

        for (File pack : packs) {
            Path target = PACKS.resolve(pack.getName());
            if (Files.exists(target)) continue;
            Files.move(pack.toPath(), target);
            LifeSeries.LOGGER.info("Moved trivia question pack {} to {}", pack.getName(), target);
        }
        String[] leftovers = LEGACY_PACKS.toFile().list();
        if (leftovers != null && leftovers.length == 0) Files.delete(LEGACY_PACKS);
    }
}
