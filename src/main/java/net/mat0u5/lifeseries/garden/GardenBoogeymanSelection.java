package net.mat0u5.lifeseries.garden;

import java.util.ArrayList;
import java.util.Collection;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Random;
import java.util.Set;
import java.util.UUID;

/**
 * Pure selection policy. The caller supplies natively eligible singleton or
 * soulbound groups and persists credits only after a successful native roll.
 */
public final class GardenBoogeymanSelection {
    private GardenBoogeymanSelection() {}

    public static Optional<List<UUID>> choose(
            Collection<? extends Collection<UUID>> eligibleGroups,
            Set<UUID> denied,
            Map<UUID, Integer> counts,
            Set<UUID> previousSelection,
            Random random) {
        List<List<UUID>> best = new ArrayList<>();
        Set<Set<UUID>> seen = new HashSet<>();
        long bestTotal = Long.MAX_VALUE;
        int bestSize = 1;
        for (Collection<UUID> candidate : eligibleGroups) {
            Set<UUID> group = new HashSet<>(candidate);
            if (group.isEmpty() || group.contains(null) ||
                    group.stream().anyMatch(denied::contains) || !seen.add(group)) continue;
            long total = 0;
            for (UUID id : group) total += Math.max(0, counts.getOrDefault(id, 0));
            int comparison = Long.compare(total * bestSize, bestTotal == Long.MAX_VALUE
                    ? Long.MAX_VALUE : bestTotal * group.size());
            if (comparison < 0) {
                best.clear();
                bestTotal = total;
                bestSize = group.size();
            }
            if (comparison <= 0) best.add(List.copyOf(group));
        }
        if (best.isEmpty()) return Optional.empty();
        List<List<UUID>> nonConsecutive = best.stream()
                .filter(group -> group.stream().noneMatch(previousSelection::contains)).toList();
        List<List<UUID>> pool = nonConsecutive.isEmpty() ? best : nonConsecutive;
        return Optional.of(pool.get(random.nextInt(pool.size())));
    }
}
