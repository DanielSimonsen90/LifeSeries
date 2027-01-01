package net.mat0u5.lifeseries.seasons.twist;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;

/** Pair updates shared by offline storage, live pairing and Garden Life. */
public final class SoulmatePairs {
    public record Replacement(Map<UUID, UUID> links, List<Map.Entry<UUID, UUID>> added) {}

    private SoulmatePairs() {}

    public static void link(Map<UUID, UUID> links, UUID first, UUID second) {
        links.put(first, second);
        links.put(second, first);
    }

    public static Map<UUID, UUID> without(Map<UUID, UUID> links, UUID player) {
        Map<UUID, UUID> remaining = new HashMap<>();
        for (Map.Entry<UUID, UUID> entry : links.entrySet()) {
            if (entry.getKey().equals(player) || entry.getValue().equals(player)) continue;
            remaining.put(entry.getKey(), entry.getValue());
        }
        return remaining;
    }

    public static Map<UUID, UUID> uniquePairs(Map<UUID, UUID> links) {
        Map<UUID, UUID> pairs = new HashMap<>();
        for (Map.Entry<UUID, UUID> link : links.entrySet()) {
            UUID first = link.getKey();
            UUID second = link.getValue();
            if (pairs.containsKey(first) || pairs.containsValue(first)
                    || pairs.containsKey(second) || pairs.containsValue(second)) continue;
            pairs.put(first, second);
        }
        return pairs;
    }

    public static Replacement replace(Map<UUID, UUID> previous, Map<UUID, UUID> proposals) {
        Map<UUID, UUID> links = new HashMap<>();
        List<Map.Entry<UUID, UUID>> added = new ArrayList<>();
        for (Map.Entry<UUID, UUID> proposal : proposals.entrySet()) {
            UUID first = proposal.getKey();
            UUID second = proposal.getValue();
            if (first == null || second == null || first.equals(second)) continue;
            if (links.containsKey(first) || links.containsKey(second)) continue;
            link(links, first, second);
            if (!Objects.equals(previous.get(first), second)) added.add(Map.entry(first, second));
        }
        return new Replacement(links, added);
    }
}
