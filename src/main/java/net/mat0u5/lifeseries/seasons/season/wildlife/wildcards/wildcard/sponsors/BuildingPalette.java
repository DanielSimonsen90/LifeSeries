package net.mat0u5.lifeseries.seasons.season.wildlife.wildcards.wildcard.sponsors;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.stream.Stream;

/** Picks blocks to send a builder, based on what they have been placing. */
final class BuildingPalette {
    private static final int MINIMUM_PLACED = 32;

    /**
     * @return the recipient's most placed block of their main style and one matching block,
     * or an empty list while they have not built enough to have a style.
     */
    static List<String> choose(Map<String, Integer> placed, Random random) {
        BlockFamily family = BuildingFamilies.ALL
                .stream()
                .max(Comparator.comparingInt(candidate -> score(candidate, placed)))
                .orElseThrow();
        if (score(family, placed) < MINIMUM_PLACED) return List.of();

        String main = family.members()
                .stream()
                .max(Comparator.comparingInt(block -> placed.getOrDefault(block, 0)))
                .orElseThrow();
        List<String> matching = new ArrayList<>(Stream
                .concat(family.members().stream(), family.complements().stream())
                .toList());
        matching.remove(main);

        return List.of(
                main,
                matching.get(random.nextInt(matching.size()))
        );
    }

    static String favouriteWool(Map<String, Integer> placed) {
        return placed
                .entrySet()
                .stream()
                .filter(entry -> entry.getKey().endsWith("_wool"))
                .max(Map.Entry.comparingByValue())
                .map(Map.Entry::getKey)
                .orElse("minecraft:white_wool");
    }

    private static int score(BlockFamily family, Map<String, Integer> placed) {
        return family.members()
                .stream()
                .mapToInt(block -> placed.getOrDefault(block, 0))
                .sum();
    }
}
