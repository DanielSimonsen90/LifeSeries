package net.mat0u5.lifeseries.seasons.twist;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.TreeMap;

/** Decides which ability tiers a player may be offered, so their picks end up matching a tier plan. */
public final class AbilityTierPlanner {
    private AbilityTierPlanner() {}

    /** The picks on which a tier may be offered, both ends included. */
    public record Span(int first, int last) {
        public boolean contains(int pick) {
            return pick >= first && pick <= last;
        }
    }

    /** When each tier may be offered, and how many of it a player should end up with. */
    public record Plan<T extends Enum<T>>(
            Map<T, Span> spans,
            Map<T, Integer> targets) {}

    /**
     * Fits a plan to a different number of picks.
     * The opener tier is offered on the first pick, and the closer tier is held by the last one.
     * Picks beyond the base plan repeat the closer tier with a chance of closerRepeatPercent each.
     */
    public record Scaling<T extends Enum<T>>(
            Plan<T> base,
            T opener,
            T closer,
            int picks,
            int closerRepeatPercent) {}

    /** A player's position in their plan: abilities held per tier, abilities left to offer per tier. */
    public record Progress<T extends Enum<T>>(
            Map<T, Integer> held,
            Map<T, Integer> available,
            int pick) {}

    /**
     * How many picks a player has unlocked by losing time, spread evenly over their starting time.
     * Five picks on 24 hours unlock one for every 4 hours lost.
     */
    public static int unlockedPicks(long timeLost, long startingTime, int picks) {
        if (timeLost <= 0 || startingTime <= 0) return 0;
        return (int) Math.min(picks, timeLost * (picks + 1) / startingTime);
    }

    public static <T extends Enum<T>> Plan<T> scale(Scaling<T> scaling, Progress<T> progress, Random random) {
        Map<T, Integer> targets = scaledTargets(scaling, progress.held(), random);
        Map<T, Span> spans = scaledSpans(scaling);
        boolean closerDue = scaling.picks() > 1
                && progress.pick() >= scaling.picks()
                && targets.getOrDefault(scaling.closer(), 0) > 0
                && progress.held().getOrDefault(scaling.closer(), 0) == 0;

        if (!closerDue) return new Plan<>(spans, targets);
        spans.put(scaling.closer(), new Span(progress.pick(), progress.pick()));
        return new Plan<>(spans, Map.of(scaling.closer(), 1));
    }

    /**
     * The tiers to offer on this pick, most flexible first.
     * A tier is only offered if the rest of the plan can still be filled after taking it.
     */
    public static <T extends Enum<T>> List<T> allowedTiers(Plan<T> plan, Progress<T> progress, Random random) {
        Map<T, Integer> needed = new TreeMap<>();
        progress.available().forEach((tier, available) -> {
            int need = Math.min(plan.targets().getOrDefault(tier, 0) - progress.held().getOrDefault(tier, 0), available);
            if (need > 0) needed.put(tier, need);
        });

        List<T> inRange = new ArrayList<>(progress
                .available()
                .keySet()
                .stream()
                .filter(tier -> plan.spans().containsKey(tier) && plan.spans().get(tier).contains(progress.pick()))
                .sorted()
                .toList());
        Collections.shuffle(inRange, random);

        Map<T, Long> paths = new TreeMap<>();
        Map<String, Long> memo = new HashMap<>();
        for (T tier : needed.keySet()) {
            if (!inRange.contains(tier)) continue;
            Map<T, Integer> after = new TreeMap<>(needed);
            after.merge(tier, -1, Integer::sum);
            long count = countPaths(plan.spans(), after, progress.pick() + 1, memo);
            if (count > 0) paths.put(tier, count);
        }

        if (!paths.isEmpty()) {
            List<T> allowed = new ArrayList<>(paths.keySet());
            Collections.shuffle(allowed, random);
            allowed.sort(Comparator
                    .<T, Long>comparing(paths::get)
                    .reversed());
            return allowed;
        }

        // Targets cannot be reached / are already reached.
        List<T> stillNeeded = inRange
                .stream()
                .filter(needed::containsKey)
                .toList();
        if (!stillNeeded.isEmpty()) return stillNeeded;
        else if (!inRange.isEmpty()) return inRange;

        List<T> any = new ArrayList<>(progress.available().keySet());
        Collections.shuffle(any, random);
        return any;
    }

    private static <T extends Enum<T>> Map<T, Integer> scaledTargets(Scaling<T> scaling, Map<T, Integer> held, Random random) {
        Map<T, Integer> targets = new TreeMap<>(scaling.base().targets());
        trimTargets(scaling, held, targets, random);
        extendTargets(scaling, targets, random);
        return targets;
    }

    private static <T extends Enum<T>> void trimTargets(Scaling<T> scaling, Map<T, Integer> held, Map<T, Integer> targets, Random random) {
        if (total(targets) <= scaling.picks()) return;
        targets.computeIfPresent(scaling.closer(), (tier, target) -> Math.min(target, 1));

        while (total(targets) > scaling.picks()) {
            int largest = targets
                    .entrySet()
                    .stream()
                    .filter(entry -> entry.getKey() != scaling.closer())
                    .mapToInt(Map.Entry::getValue)
                    .max()
                    .orElse(0);
            if (largest <= 0) return;

            List<T> candidates = new ArrayList<>(targets
                    .keySet()
                    .stream()
                    .filter(tier -> tier != scaling.closer() && targets.get(tier) == largest)
                    .toList());
            if (candidates.size() > 1) candidates.remove(scaling.opener());
            else if (largest == 1 && candidates.contains(scaling.opener())) return;

            List<T> unheld = candidates
                    .stream()
                    .filter(tier -> held.getOrDefault(tier, 0) == 0)
                    .toList();
            List<T> droppable = unheld.isEmpty() ? candidates : unheld;
            targets.merge(droppable.get(random.nextInt(droppable.size())), -1, Integer::sum);
        }
    }

    private static <T extends Enum<T>> void extendTargets(Scaling<T> scaling, Map<T, Integer> targets, Random random) {
        List<T> rotation = targets
                .keySet()
                .stream()
                .filter(tier -> tier != scaling.closer() && targets.get(tier) > 0)
                .toList();
        if (rotation.isEmpty()) return;

        int rotated = 0;
        while (total(targets) < scaling.picks()) {
            boolean repeatsCloser = targets.getOrDefault(scaling.closer(), 0) > 0
                    && random.nextInt(100) < scaling.closerRepeatPercent();
            T tier = repeatsCloser ? scaling.closer() : rotation.get(rotated++ % rotation.size());
            targets.merge(tier, 1, Integer::sum);
        }
    }

    // Each pick is mapped onto the base plan's step at the same relative progress
    private static <T extends Enum<T>> Map<T, Span> scaledSpans(Scaling<T> scaling) {
        int picks = scaling.picks();
        int steps = scaling
                .base()
                .spans()
                .values()
                .stream()
                .mapToInt(Span::last)
                .max()
                .orElse(picks);

        Map<T, Span> spans = new TreeMap<>();
        scaling.base().spans().forEach((tier, base) -> {
            if (picks <= 1) {
                spans.put(tier, new Span(1, 1));
                return;
            }
            int first = 0;
            int last = 0;
            for (int pick = 1; pick <= picks; pick++) {
                int step = 1 + Math.round((pick - 1) * (steps - 1) / (float) (picks - 1));
                if (!base.contains(step)) continue;
                if (first == 0) first = pick;
                last = pick;
            }
            spans.put(tier, first == 0 ? new Span(picks, picks) : new Span(first, last));
        });
        return spans;
    }

    private static <T extends Enum<T>> int total(Map<T, Integer> targets) {
        return targets
                .values()
                .stream()
                .mapToInt(Integer::intValue)
                .sum();
    }

    private static <T extends Enum<T>> long countPaths(Map<T, Span> spans, Map<T, Integer> needed, int pick, Map<String, Long> memo) {
        if (!canFillTargets(spans, needed, pick)) return 0;
        else if (needed.values().stream().allMatch(count -> count <= 0)) return 1;

        String key = pick + needed.toString();
        Long cached = memo.get(key);
        if (cached != null) return cached;

        long paths = 0;
        boolean anyInRange = false;
        for (Map.Entry<T, Integer> entry : needed.entrySet()) {
            if (entry.getValue() <= 0 || !spans.get(entry.getKey()).contains(pick)) continue;
            anyInRange = true;
            Map<T, Integer> after = new TreeMap<>(needed);
            after.merge(entry.getKey(), -1, Integer::sum);
            long count = countPaths(spans, after, pick + 1, memo);
            paths = paths + count < 0 ? Long.MAX_VALUE : paths + count;
        }

        if (!anyInRange) paths = countPaths(spans, needed, pick + 1, memo);
        memo.put(key, paths);
        return paths;
    }

    private static <T extends Enum<T>> boolean canFillTargets(Map<T, Span> spans, Map<T, Integer> needed, int firstPick) {
        List<Span> remaining = new ArrayList<>();
        for (Map.Entry<T, Integer> entry : needed.entrySet()) {
            if (entry.getValue() <= 0) continue;
            Span span = spans.get(entry.getKey());
            if (span == null) return false;
            for (int i = 0; i < entry.getValue(); i++) remaining.add(span);
        }

        remaining.sort(Comparator.comparingInt(Span::last));
        int pick = firstPick;
        while (!remaining.isEmpty()) {
            Span next = null;
            for (Span span : remaining) {
                if (span.last() < pick) return false;
                if (span.first() <= pick) {
                    next = span;
                    break;
                }
            }
            if (next != null) remaining.remove(next);
            pick++;
        }
        return true;
    }
}
