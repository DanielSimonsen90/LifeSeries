package net.mat0u5.lifeseries.seasons.twist;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Random;
import java.util.UUID;

public final class LegacyGameplaySmokeTest {
    public static void main(String[] args) {
        soulmatePairs();
        savedChoices();
        finaleRotation();
        worldSpeed();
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
        check(WorldSpeedCurve.shouldRestoreDefault(true, 0, 4), false, "Time Dilation owns non-default rate");
        check(WorldSpeedCurve.shouldRestoreDefault(false, 1, 4), false, "Time Control retains non-default rate");
        check(WorldSpeedCurve.shouldRestoreDefault(false, 0, 4), true, "idle rate resets");
    }

    private static void check(Object actual, Object expected, String description) {
        if (!Objects.equals(actual, expected)) {
            throw new AssertionError(description + ": expected " + expected + ", got " + actual);
        }
    }
}
