package net.mat0u5.lifeseries.seasons.twist;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Supplier;

/** Keeps a player's offers stable for one death, including across reconnects. */
public final class ChoicesByDeath<T> {
    private record Entry<T>(int deathNumber, List<T> choices) {}

    private final Map<UUID, Entry<T>> offers = new HashMap<>();

    public List<T> getOrChoose(UUID player, int deathNumber, Supplier<List<T>> choose) {
        Entry<T> saved = offers.get(player);
        if (saved != null && saved.deathNumber() == deathNumber) return saved.choices();
        List<T> choices = choose.get();
        offers.put(player, new Entry<>(deathNumber, choices));
        return choices;
    }

    public void remove(UUID player) {
        offers.remove(player);
    }

    public void clear() {
        offers.clear();
    }
}
