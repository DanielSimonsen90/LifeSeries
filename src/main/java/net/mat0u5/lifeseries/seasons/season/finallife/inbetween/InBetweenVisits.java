package net.mat0u5.lifeseries.seasons.season.finallife.inbetween;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/** Owns live visits, build slots, and the handoff from death to respawn. */
final class InBetweenVisits {
    private final Map<UUID, InBetweenInstance> instances = new HashMap<>();
    private final Set<UUID> preparedRespawns = new HashSet<>();

    InBetweenInstance get(UUID player) { return instances.get(player); }
    boolean contains(UUID player) { return instances.containsKey(player); }
    void add(UUID player, InBetweenInstance instance) { instances.put(player, instance); }
    InBetweenInstance remove(UUID player) { return instances.remove(player); }

    void markPrepared(UUID player) { preparedRespawns.add(player); }
    boolean consumePrepared(UUID player) { return preparedRespawns.remove(player); }

    List<Map.Entry<UUID, InBetweenInstance>> entries() {
        return new ArrayList<>(instances.entrySet());
    }

    List<UUID> owners() {
        return new ArrayList<>(instances.keySet());
    }

    void close() {
        instances.values().forEach(InBetweenInstance::destroy);
        instances.clear();
        preparedRespawns.clear();
    }

    int firstFreeSlot() {
        Set<Integer> used = new HashSet<>();
        for (InBetweenInstance instance : instances.values()) used.add(instance.inBetweenSlot);
        int slot = 0;
        while (used.contains(slot)) slot++;
        return slot;
    }
}
