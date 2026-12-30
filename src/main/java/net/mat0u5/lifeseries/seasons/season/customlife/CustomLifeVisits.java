package net.mat0u5.lifeseries.seasons.season.customlife;

import com.google.gson.Gson;
import com.google.gson.JsonParseException;
import com.google.gson.reflect.TypeToken;
import net.mat0u5.lifeseries.LifeSeries;
import net.mat0u5.lifeseries.seasons.season.wildlife.wildcards.wildcard.trivia.TriviaQuestion;
import net.mat0u5.lifeseries.seasons.twist.LinkedVisit;
import net.mat0u5.lifeseries.seasons.twist.PendingRewards;
import net.minecraft.world.level.storage.LevelResource;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static net.mat0u5.matlib.MatLib.server;

/**
 * The open soulmate visits of the world.
 * Owned by the season rather than a twist, because a visit outlives its session and the server.
 */
public final class CustomLifeVisits {
    private static final Gson GSON = new Gson();
    private static final String FILE_NAME = "custom-life-visits.json";
    private static final String REWARDS_FILE_NAME = "custom-life-visit-rewards.properties";
    private final Map<UUID, Entry> visits = new HashMap<>();
    private final PendingRewards rewards = new PendingRewards();

    public static final class Entry {
        private final LinkedVisit visit;
        private TriviaQuestion question;

        private Entry(LinkedVisit visit) {
            this.visit = visit;
        }

        public LinkedVisit visit() {
            return visit;
        }

        public TriviaQuestion question() {
            return question;
        }
    }

    public Entry find(UUID player) {
        return visits
                .values()
                .stream()
                .filter(entry -> entry.visit.includes(player) && !entry.visit.departed(player))
                .findFirst()
                .orElse(null);
    }

    PendingRewards rewards() {
        return rewards;
    }

    List<Entry> all() {
        return List.copyOf(visits.values());
    }

    /** Closes that very visit, if it is still around. Later visits of the same players stay open. */
    void close(UUID visit) {
        if (visit == null) return;
        visits
                .values()
                .stream()
                .map(Entry::visit)
                .filter(candidate -> visit.equals(candidate.id()) && !candidate.closed())
                .findFirst()
                .ifPresent(candidate -> {
                    candidate.close();
                    save();
                });
    }

    void open(UUID owner, UUID partner) {
        visits.put(owner, new Entry(new LinkedVisit(owner, partner)));
        save();
    }

    void depart(UUID player) {
        Entry entry = find(player);
        if (entry == null) return;
        if (entry.visit.depart(player)) visits.remove(entry.visit.owner());
        save();
    }

    public void setQuestion(Entry entry, TriviaQuestion question) {
        entry.question = question;
        save();
    }

    void load() {
        visits.clear();
        Path file = file();
        if (file == null) return;
        loadRewards(file.resolveSibling(REWARDS_FILE_NAME));
        if (!Files.exists(file)) return;
        try {
            Map<UUID, Entry> saved = GSON.fromJson(Files.readString(file), new TypeToken<Map<UUID, Entry>>() {}.getType());
            if (saved != null) visits.putAll(saved);

            boolean assigned = false;
            for (Entry entry : visits.values()) assigned |= entry.visit.assignMissingId();
            if (assigned) save();
        } catch (IOException | JsonParseException failure) {
            LifeSeries.LOGGER.error("Could not read the Custom Life visits from {}, moving them to {}.broken", file, FILE_NAME, failure);
            setAside(file);
        }
    }

    public void save() {
        Path file = file();
        if (file == null) return;
        try {
            Files.createDirectories(file.getParent());
            Path temporary = file.resolveSibling(FILE_NAME + ".tmp");
            Files.writeString(temporary, GSON.toJson(visits));
            Files.move(temporary, file, StandardCopyOption.REPLACE_EXISTING);
        } catch (IOException failure) {
            LifeSeries.LOGGER.error("Could not save the Custom Life visits to {}", file, failure);
        }
    }

    private void loadRewards(Path source) {
        try {
            rewards.load(source);
        } catch (IOException | IllegalArgumentException failure) {
            LifeSeries.LOGGER.error("Could not read the Custom Life visit rewards from {}, moving them aside", source, failure);
            setAside(source);
        }
    }

    private static void setAside(Path file) {
        try {
            Files.move(file, file.resolveSibling(file.getFileName() + ".broken"), StandardCopyOption.REPLACE_EXISTING);
        } catch (IOException failure) {
            LifeSeries.LOGGER.error("Could not move {} aside", file, failure);
        }
    }

    private static Path file() {
        return server == null ? null : server.getWorldPath(LevelResource.ROOT).resolve("lifeseries").resolve(FILE_NAME);
    }
}
