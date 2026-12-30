package net.mat0u5.lifeseries.seasons.twist;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.Collection;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Properties;
import java.util.Set;
import java.util.UUID;
import java.util.function.Predicate;

/** Rewards that were agreed on but not yet durably granted, so that an interrupted grant is finished later. */
public final class PendingRewards {
    private static final String SEPARATOR = ",";
    private final Map<UUID, Set<String>> rewards = new HashMap<>();
    private Path file;

    public void load(Path source) throws IOException {
        rewards.clear();
        file = source;
        if (!Files.exists(file)) return;

        var saved = new Properties();
        try (var reader = Files.newBufferedReader(file)) {
            saved.load(reader);
        }
        saved
                .stringPropertyNames()
                .forEach(player -> rewards.put(
                        UUID.fromString(player),
                        new LinkedHashSet<>(List.of(saved.getProperty(player).split(SEPARATOR)))));
    }

    /** Records the reward for every player, or for none of them when it cannot be saved. */
    public boolean add(Collection<UUID> players, String reward) {
        var added = players
                .stream()
                .filter(player -> rewards
                        .computeIfAbsent(player, ignored -> new LinkedHashSet<>())
                        .add(reward))
                .toList();
        if (save()) return true;

        added.forEach(player -> remove(player, reward));
        return false;
    }

    public boolean has(UUID player) {
        return rewards.containsKey(player);
    }

    /** Keeps each reward until the grant reports that it is saved. Granting one twice must change nothing. */
    public void deliver(UUID player, Predicate<String> grant) {
        for (String reward : List.copyOf(rewards.getOrDefault(player, Set.of()))) {
            if (!grant.test(reward)) continue;
            remove(player, reward);
            save();
        }
    }

    private void remove(UUID player, String reward) {
        var held = rewards.get(player);
        if (held == null) return;

        held.remove(reward);
        if (held.isEmpty()) rewards.remove(player);
    }

    private boolean save() {
        if (file == null) return false;
        var saved = new Properties();
        rewards.forEach((player, held) -> saved.setProperty(player.toString(), String.join(SEPARATOR, held)));
        try {
            Files.createDirectories(file.toAbsolutePath().getParent());
            Path temporary = file.resolveSibling(file.getFileName() + ".tmp");
            try (var writer = Files.newBufferedWriter(temporary)) {
                saved.store(writer, null);
            }
            Files.move(temporary, file, StandardCopyOption.REPLACE_EXISTING);
            return true;
        } catch (IOException failure) {
            return false;
        }
    }
}
