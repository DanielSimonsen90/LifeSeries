package net.mat0u5.lifeseries.seasons.twist;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Random;
import java.util.ArrayList;
import java.util.NavigableMap;
import java.util.TreeMap;
import java.util.UUID;

public final class LegacyGameplaySmokeTest {
    public static void main(String[] args) {
        soulmatePairs();
        savedChoices();
        finaleRotation();
        worldSpeed();
        overlappingRates();
        endedOverrides();
        baselineUnderOverride();
        snow();
    }

    private static void soulmatePairs() {
        UUID one = new UUID(0, 1);
        UUID two = new UUID(0, 2);
        UUID three = new UUID(0, 3);
        UUID four = new UUID(0, 4);
        Map<UUID, UUID> proposals = new LinkedHashMap<>();
        proposals.put(one, two);
        proposals.put(two, three);
        proposals.put(four, four);
        proposals.put(null, three);

        var update = SoulmatePairs.replace(Map.of(), proposals);
        check(update.links(), Map.of(one, two, two, one), "invalid and overlapping pairs are ignored");
        check(update.added(), List.of(Map.entry(one, two)), "only newly accepted pair is announced");
        check(SoulmatePairs.replace(update.links(), proposals).added(), List.of(), "existing pairs are silent");
        check(SoulmatePairs.uniquePairs(update.links()).size(), 1, "both directions count as one pair");
        check(SoulmatePairs.without(update.links(), two), Map.of(), "removal clears both directions");
    }

    private static void savedChoices() {
        var choices = new ChoicesByDeath<String>();
        UUID player = new UUID(0, 1);
        check(choices.getOrChoose(player, 1, () -> List.of("first")), List.of("first"), "fresh choice");
        check(choices.getOrChoose(player, 1, () -> { throw new AssertionError("rerolled"); }),
                List.of("first"), "reconnect retains offers");
        check(choices.getOrChoose(player, 2, () -> List.of("second")), List.of("second"), "new death rerolls");
        choices.remove(player);
        check(choices.getOrChoose(player, 2, () -> List.of("restored")), List.of("restored"), "discard removes offers");
    }

    private static void finaleRotation() {
        var random = new Random(31);
        check(WildcardRotation.choose(List.of("excluded", "new", "old"), "excluded"::equals, "new", random),
                "old", "newest wildcard remains while another can fade");
        check(WildcardRotation.choose(List.of("new"), ignored -> false, "new", random), "new", "only candidate may fade");
        check(WildcardRotation.choose(List.of("excluded"), "excluded"::equals, null, random), null, "empty pool");
        check(WildcardRotation.allWildcardsThreshold(0.9, 60_000), 0.8, "all wildcards before cutoff");
        check(WildcardRotation.finalRotationThreshold(0.9, 60_000), 0.79, "rotations stop before the all-wildcard phase");
        check(WildcardRotation.activeTarget(0.4, 0.8), 3, "inclusive halfway threshold");
        check(WildcardRotation.activationInterval(6_000, 0.8), 3_000, "activation interval floor");
        check(WildcardRotation.deactivationInterval(600, 0.9, 0.9), 3_000, "finale deactivation interval cap");
    }

    private static void worldSpeed() {
        check(WorldSpeedCurve.rateAt(0, 4, 20, 40), 4f, "first rate");
        check(WorldSpeedCurve.rateAt(0.5f, 4, 20, 40), 20f, "midpoint rate");
        check(WorldSpeedCurve.rateAt(0.75f, 4, 20, 40), 30f, "faster second half");
        check(WorldSpeedCurve.daylightCompensation(30), 5f, "extra daylight ticks");
        check(WorldSpeedCurve.shouldRestoreDefault(true, false, 4), false, "Time Dilation owns non-default rate");
        check(WorldSpeedCurve.shouldRestoreDefault(false, true, 4), false, "Time Control retains non-default rate");
        check(WorldSpeedCurve.shouldRestoreDefault(false, false, 4), true, "idle rate resets");
    }

    private static void overlappingRates() {
        var clock = new RateClock();
        int[] returns = {0};
        var rate = new TickRateArbiter(() -> clock.rate, value -> clock.rate = value, clock::schedule);
        rate.setBaseline(30);
        rate.temporarilySet(4, 2, 10, () -> returns[0]++);
        clock.advance(4);
        check(clock.rate, 4d, "first temporary rate");
        rate.temporarilySet(6, 2, 10, () -> returns[0]++);
        rate.setBaseline(35);
        clock.advance(11);
        check(clock.rate, 6d, "earlier expiry leaves the newer rate in effect");
        check(returns[0], 0, "earlier expiry cannot announce return");
        clock.advance(15);
        check(rate.hasTemporarySpeed(), true, "return ramp still owns the speed");
        rate.setBaseline(40);
        clock.advance(21);
        check(clock.rate, 40d, "returns to the latest wildcard rate");
        check(returns[0], 1, "one return announcement");

        rate.temporarilySet(4, 2, 10, () -> returns[0]++);
        rate.reset(20);
        clock.advance(40);
        check(clock.rate, 20d, "stopped sessions discard pending rate writes");
        check(rate.hasTemporarySpeed(), false, "session stop clears outstanding overrides");
        check(returns[0], 1, "stopped sessions discard pending announcements");

        rate.temporarilySet(4, 2, 20, () -> returns[0]++);
        clock.advance(44);
        rate.temporarilySet(8, 2, 5, () -> returns[0]++);
        clock.advance(48);
        check(clock.rate, 8d, "latest overlapping override wins");
        clock.advance(54);
        check(clock.rate, 4d, "an older unexpired override resumes");
        clock.advance(68);
        check(clock.rate, 20d, "final override releases to normal");
        check(returns[0], 2, "only the final release announces the return");
    }

    private static void baselineUnderOverride() {
        var clock = new RateClock();
        var rate = new TickRateArbiter(() -> clock.rate, value -> clock.rate = value, clock::schedule);
        check(rate.baseline(), 20d, "an untouched world is its own baseline");
        rate.temporarilySet(5, 2, 10, () -> {});
        clock.advance(4);
        check(rate.baseline(), 20d, "an override is not the baseline");

        double previous = rate.baseline();
        rate.setBaseline(10);
        rate.setBaseline(previous);
        clock.advance(20);
        check(clock.rate, 20d, "a slowdown started during an override restores the normal rate");
    }

    private static void endedOverrides() {
        var clock = new RateClock();
        int[] returns = {0};
        var rate = new TickRateArbiter(() -> clock.rate, value -> clock.rate = value, clock::schedule);
        rate.setBaseline(30);
        rate.temporarilySet(4, 2, 10, () -> returns[0]++);
        clock.advance(4);
        rate.setBaseline(35);
        rate.endOverrides();
        check(clock.rate, 35d, "ending overrides returns to the current baseline");
        check(rate.hasTemporarySpeed(), false, "no override survives");
        clock.advance(40);
        check(clock.rate, 35d, "pending ramps and expiries are discarded");
        check(returns[0], 0, "an ended override announces no return");
    }

    private static final class RateClock {
        private final NavigableMap<Integer, List<Runnable>> tasks = new TreeMap<>();
        private double rate = 20;
        private int now;

        void schedule(int delay, Runnable task) {
            tasks.computeIfAbsent(now + delay, ignored -> new ArrayList<>()).add(task);
        }

        void advance(int target) {
            while (!tasks.isEmpty() && tasks.firstKey() <= target) {
                var ready = tasks.pollFirstEntry();
                now = ready.getKey();
                ready.getValue().forEach(Runnable::run);
            }
            now = target;
        }
    }

    private static void snow() {
        check(SnowfallRules.nextLayerLimit(7), 8, "snow increases up to a full layer");
        check(SnowfallRules.nextLayerLimit(8), 1, "full snow resets the layer cycle");
        check(SnowfallRules.sample(0.5, false, 1), new SnowfallRules.Sampling(1, 0.5),
                "ordinary snow uses one precipitation attempt");
        check(SnowfallRules.sample(0.5, true, 8), new SnowfallRules.Sampling(8, 0.9375),
                "Red Winter and full-layer multipliers combine");
        check(SnowfallRules.advanceDaylight(true, true, false), false, "midnight remains stopped during a session");
        check(SnowfallRules.advanceDaylight(false, false, true), false, "daylight follows session pause");
        check(SnowfallRules.advanceDaylight(false, false, false), true, "daylight can advance between sessions");
    }

    private static void check(Object actual, Object expected, String description) {
        if (!Objects.equals(actual, expected)) {
            throw new AssertionError(description + ": expected " + expected + ", got " + actual);
        }
    }
}
