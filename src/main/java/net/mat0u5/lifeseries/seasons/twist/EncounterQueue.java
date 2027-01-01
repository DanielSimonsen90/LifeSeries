package net.mat0u5.lifeseries.seasons.twist;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.function.Predicate;

/** Orders encounters per player. The first entry is the active one, the rest wait their turn. */
public final class EncounterQueue<S> {
    private final Map<UUID, LinkedList<S>> entries = new LinkedHashMap<>();

    public void add(UUID player, S strategy) {
        entries.computeIfAbsent(player, ignored -> new LinkedList<>()).add(strategy);
    }

    /** The active encounter of the player, or null. */
    public S active(UUID player) {
        var queue = entries.get(player);
        return queue == null ? null : queue.getFirst();
    }

    public void complete(UUID player) {
        var queue = entries.get(player);
        if (queue == null) return;
        queue.removeFirst();
        if (queue.isEmpty()) entries.remove(player);
    }

    public Set<UUID> players() {
        return Set.copyOf(entries.keySet());
    }

    /** Whether any of the matching players has an encounter of the strategy, active or waiting. */
    public boolean contains(S strategy, Predicate<UUID> players) {
        return entries
                .entrySet()
                .stream()
                .anyMatch(entry -> players.test(entry.getKey()) && entry.getValue().contains(strategy));
    }

    /**
     * Removes the encounters of the strategy that have not started.
     * A player's first entry counts as started when the player matches {@code started}.
     */
    public void removeWaiting(S strategy, Predicate<UUID> started) {
        entries.forEach((player, queue) -> queue
                .subList(started.test(player) ? 1 : 0, queue.size())
                .removeIf(strategy::equals));
        entries.values().removeIf(List::isEmpty);
    }

    /** Removes every encounter of the matching strategies and returns the players whose active one was removed. */
    public List<UUID> remove(Predicate<S> removed) {
        List<UUID> interrupted = new ArrayList<>();
        entries.forEach((player, queue) -> {
            if (removed.test(queue.getFirst())) interrupted.add(player);
            queue.removeIf(removed);
        });
        entries.values().removeIf(List::isEmpty);
        return interrupted;
    }

    public void remove(UUID player) {
        entries.remove(player);
    }

    public void clear() {
        entries.clear();
    }

    public Map<UUID, List<S>> snapshot() {
        Map<UUID, List<S>> copy = new LinkedHashMap<>();
        entries.forEach((player, queue) -> copy.put(player, new ArrayList<>(queue)));
        return copy;
    }

    public void restore(Map<UUID, List<S>> saved) {
        entries.clear();
        saved.forEach((player, queue) -> queue.forEach(strategy -> add(player, strategy)));
    }
}
