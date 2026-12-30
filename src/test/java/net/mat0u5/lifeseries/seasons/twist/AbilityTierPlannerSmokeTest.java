package net.mat0u5.lifeseries.seasons.twist;

import net.mat0u5.lifeseries.seasons.twist.AbilityTierPlanner.Plan;
import net.mat0u5.lifeseries.seasons.twist.AbilityTierPlanner.Progress;
import net.mat0u5.lifeseries.seasons.twist.AbilityTierPlanner.Scaling;
import net.mat0u5.lifeseries.seasons.twist.AbilityTierPlanner.Span;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.TreeMap;
import java.util.TreeSet;

public final class AbilityTierPlannerSmokeTest {
    private enum Tier { GREEN, YELLOW, RED, DARK_RED }

    private static final Plan<Tier> FINAL_LIFE = new Plan<>(
            Map.of(
                    Tier.GREEN, new Span(1, 3),
                    Tier.YELLOW, new Span(2, 4),
                    Tier.RED, new Span(3, 5),
                    Tier.DARK_RED, new Span(4, 5)),
            Map.of(
                    Tier.GREEN, 2,
                    Tier.YELLOW, 1,
                    Tier.RED, 1,
                    Tier.DARK_RED, 1));

    public static void main(String[] args) {
        finalLifeMatchesTheTree();
        scaledPlansOpenGreenAndCloseDarkRed();
        darkRedRepeatsOnlyByChance();
        timeMilestonesSpreadOverTheStartingTime();
        System.out.println("Ability tier planner smoke test passed");
    }

    private static void finalLifeMatchesTheTree() {
        var offers = new TreeMap<String, String>();
        walk(seed -> null, 5, "", new TreeMap<>(), offers);

        var expected = Map.ofEntries(
                Map.entry("", "G"),
                Map.entry("G", "GY"),
                Map.entry("GG", "YR"),
                Map.entry("GY", "G"),
                Map.entry("GGY", "RD"),
                Map.entry("GGR", "Y"),
                Map.entry("GYG", "RD"),
                Map.entry("GGYR", "D"),
                Map.entry("GGYD", "R"),
                Map.entry("GGRY", "D"),
                Map.entry("GYGR", "D"),
                Map.entry("GYGD", "R"));
        check(offers.equals(new TreeMap<>(expected)), "Final Life tree: " + offers);
    }

    private static void scaledPlansOpenGreenAndCloseDarkRed() {
        for (int picks = 1; picks <= 10; picks++) {
            for (int seed = 0; seed < 50; seed++) {
                var offers = new TreeMap<String, String>();
                var scaling = scaling(picks, 0);
                int planSeed = seed;
                walk(progress -> AbilityTierPlanner.scale(scaling, progress, new Random(planSeed)), picks, "", new TreeMap<>(), offers);

                check(offers.get("").contains("G"), "first pick offers green with " + picks + " picks");
                for (String history : offers.keySet()) {
                    if (history.length() != picks - 1) continue;
                    String offered = offers.get(history);
                    if (picks == 1) check(offered.equals("GD"), "single pick offers green or dark red: " + offered);
                    else if (history.contains("D")) check(!offered.contains("D"), "no second dark red: " + history + " " + offered);
                    else check(offered.equals("D"), "dark red held by the last pick: " + history + " " + offered);
                }
            }
        }
    }

    private static void darkRedRepeatsOnlyByChance() {
        var progress = new Progress<Tier>(Map.of(), Map.of(), 1);

        check(AbilityTierPlanner.scale(scaling(8, 0), progress, new Random(1)).targets().get(Tier.DARK_RED) == 1, "no repeat at 0%");
        check(AbilityTierPlanner.scale(scaling(8, 100), progress, new Random(1)).targets().get(Tier.DARK_RED) == 4, "every extra repeats at 100%");
    }

    private static void timeMilestonesSpreadOverTheStartingTime() {
        long hour = 3600;

        check(AbilityTierPlanner.unlockedPicks(4 * hour - 1, 24 * hour, 5) == 0, "nothing before the first milestone");
        check(AbilityTierPlanner.unlockedPicks(4 * hour, 24 * hour, 5) == 1, "first pick at 4 hours lost");
        check(AbilityTierPlanner.unlockedPicks(20 * hour, 24 * hour, 5) == 5, "last pick at 20 hours lost");
        check(AbilityTierPlanner.unlockedPicks(24 * hour, 24 * hour, 5) == 5, "never more than the plan");
        check(AbilityTierPlanner.unlockedPicks(-hour, 24 * hour, 5) == 0, "gained time unlocks nothing");
    }

    private static Scaling<Tier> scaling(int picks, int repeatPercent) {
        return new Scaling<>(FINAL_LIFE, Tier.GREEN, Tier.DARK_RED, picks, repeatPercent);
    }

    private interface PlanSource {
        Plan<Tier> planFor(Progress<Tier> progress);
    }

    // Follows every offered tier, recording what each history of picks leads to
    private static void walk(PlanSource source, int picks, String history, Map<Tier, Integer> held, Map<String, String> offers) {
        if (history.length() >= picks) return;
        var available = new TreeMap<Tier, Integer>();
        for (Tier tier : Tier.values()) available.put(tier, 10);

        var progress = new Progress<Tier>(held, available, history.length() + 1);
        Plan<Tier> scaled = source.planFor(progress);
        var allowed = new TreeSet<>(AbilityTierPlanner.allowedTiers(scaled == null ? FINAL_LIFE : scaled, progress, new Random(7)));
        List<String> letters = new ArrayList<>();
        allowed.forEach(tier -> letters.add(letter(tier)));
        offers.put(history, String.join("", letters));

        for (Tier tier : allowed) {
            var next = new TreeMap<>(held);
            next.merge(tier, 1, Integer::sum);
            walk(source, picks, history + letter(tier), next, offers);
        }
    }

    private static String letter(Tier tier) {
        return tier == Tier.DARK_RED ? "D" : tier.name().substring(0, 1);
    }

    private static void check(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
    }
}
