package net.mat0u5.lifeseries.seasons.season.wildlife.wildcards.wildcard.trivia;

import java.io.File;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/** Discovers complete question packs on the server, without creating or changing their files. */
public final class TriviaQuestionPacks {
    // A slash cannot occur in a directory name, so this label cannot collide with a custom pack.
    public static final String DEFAULT = "Default (wildlife/)";
    public static final Path WILDLIFE_FOLDER = Path.of("./config/lifeseries/wildlife");
    private static final List<String> REQUIRED_FILES = List.of(
            "easy-trivia.json", "normal-trivia.json", "hard-trivia.json");

    private TriviaQuestionPacks() {}

    public static List<String> getAvailablePacks() {
        return getAvailablePacks(WILDLIFE_FOLDER);
    }

    static List<String> getAvailablePacks(Path wildlifeFolder) {
        List<String> options = new ArrayList<>();
        options.add(DEFAULT);
        validFolders(wildlifeFolder).stream()
                .map(path -> path.getFileName().toString())
                .sorted(Comparator.naturalOrder())
                .forEach(options::add);
        return options;
    }

    /** Returns null for an unknown or incomplete pack. Never resolves a user-supplied path. */
    public static Path getFolder(String pack) {
        return getFolder(WILDLIFE_FOLDER, pack);
    }

    static Path getFolder(Path wildlifeFolder, String pack) {
        if (DEFAULT.equals(pack)) return wildlifeFolder;
        if (pack == null) return null;
        return validFolders(wildlifeFolder).stream()
                .filter(path -> path.getFileName().toString().equals(pack))
                .findFirst().orElse(null);
    }

    private static List<Path> validFolders(Path wildlifeFolder) {
        Path root = wildlifeFolder.resolve("questions");
        List<Path> result = new ArrayList<>();
        if (!Files.isDirectory(root, LinkOption.NOFOLLOW_LINKS)) return result;
        File[] children = root.toFile().listFiles();
        if (children == null) return result;
        for (File child : children) {
            Path folder = child.toPath();
            if (!Files.isDirectory(folder, LinkOption.NOFOLLOW_LINKS)) continue;
            if (REQUIRED_FILES.stream().allMatch(name ->
                    Files.isRegularFile(folder.resolve(name), LinkOption.NOFOLLOW_LINKS))) {
                result.add(folder);
            }
        }
        return result;
    }
}
