package net.mat0u5.lifeseries.seasons.season.wildlife.wildcards.wildcard.sponsors;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.reflect.TypeToken;
import net.mat0u5.lifeseries.LifeSeries;
import net.minecraft.world.level.storage.LevelResource;

import java.io.IOException;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

import static net.mat0u5.matlib.MatLib.server;

/**
 * What the sponsors remember about each player, stored with the world in {@code lifeseries/sponsor_memory.json}.
 * Survives sessions and restarts until {@link #reset()} is called.
 */
public final class SponsorMemory {
    private static final Gson GSON = new GsonBuilder()
            .setPrettyPrinting()
            .create();
    private static final String FILE_NAME = "sponsor_memory.json";
    private static final int PLACEMENT_LIMIT = 1000;
    private static Map<UUID, PlayerMemory> players;
    private static boolean dirty;

    static PlayerMemory of(UUID player) {
        if (players == null) players = load();
        return players.computeIfAbsent(player, ignored -> new PlayerMemory());
    }

    static void markDirty() { dirty = true; }

    public static void recordPlacement(UUID player, String block) {
        PlayerMemory memory = of(player);
        memory.placedBlocks.merge(block, 1, Integer::sum);
        memory.usesRedstone |= block.equals("minecraft:redstone_wire") || RewardRules.isRedstoneComponent(block);
        markDirty();

        int total = memory.placedBlocks
                .values()
                .stream()
                .mapToInt(Integer::intValue)
                .sum();
        if (total <= PLACEMENT_LIMIT) return;

        // Older builds fade out, so the palette follows what is being built now
        memory.placedBlocks.replaceAll((id, count) -> count / 2);
        memory.placedBlocks
                .values()
                .removeIf(count -> count == 0);
    }

    public static void save() {
        Path file = file();
        if (!dirty || players == null || file == null) return;

        try {
            Files.createDirectories(file.getParent());
            Path temp = file.resolveSibling(FILE_NAME + ".tmp");
            Files.writeString(temp, GSON.toJson(players), StandardCharsets.UTF_8);
            Files.move(temp, file, StandardCopyOption.REPLACE_EXISTING);
            dirty = false;
        } catch (IOException e) {
            LifeSeries.LOGGER.error("Failed to save sponsor memory to {}", file, e);
        }
    }

    public static void unload() {
        save();
        players = null;
        dirty = false;
    }

    public static void reset() {
        players = new HashMap<>();
        markDirty();
        save();
    }

    private static Path file() {
        if (server == null) return null;
        return server
                .getWorldPath(LevelResource.ROOT)
                .resolve("lifeseries")
                .resolve(FILE_NAME);
    }

    private static Map<UUID, PlayerMemory> load() {
        Path file = file();
        if (file == null || !Files.exists(file)) return new HashMap<>();

        try (Reader reader = Files.newBufferedReader(file, StandardCharsets.UTF_8)) {
            Map<UUID, PlayerMemory> loaded = GSON.fromJson(reader, new TypeToken<HashMap<UUID, PlayerMemory>>(){}.getType());
            return loaded == null ? new HashMap<>() : loaded;
        } catch (Exception e) {
            LifeSeries.LOGGER.error("Failed to load sponsor memory from {}, moving it to {}.broken", file, FILE_NAME, e);
            quarantine(file);
            return new HashMap<>();
        }
    }

    private static void quarantine(Path file) {
        try {
            Files.move(file, file.resolveSibling(FILE_NAME + ".broken"), StandardCopyOption.REPLACE_EXISTING);
        } catch (IOException e) {
            LifeSeries.LOGGER.error("Failed to move broken sponsor memory {}", file, e);
        }
    }
}
