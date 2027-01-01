package net.mat0u5.lifeseries.seasons.twist;

import java.util.Map;
import java.util.Set;

/** Pure-Java contract checks; run with the smoke test before Minecraft integration. */
public final class TwistCoreSmokeTest {
    public static void main(String[] args) {
        SessionClock clock = new SessionClock(15);
        clock.tick();
        check(clock.elapsedTicks() == 15, "inactive clock");
        clock.start();
        long deadline = clock.deadlineAfter(5);
        clock.tick();
        check(clock.remaining(deadline) == 4, "running clock");
        clock.pause();
        clock.tick();
        check(clock.remaining(deadline) == 4, "paused clock");
        SessionClock restored = new SessionClock(clock.elapsedTicks());
        check(restored.remaining(deadline) == 4, "restored clock");

        TwistDefinition bond = new TwistDefinition("bond", Set.of("lives"), Set.of("incompatible"));
        TwistDefinition lives = new TwistDefinition("lives", Set.of(), Set.of());
        TwistDefinition incompatible = new TwistDefinition("incompatible", Set.of(), Set.of());
        Map<String, TwistDefinition> definitions = Map.of("bond", bond, "lives", lives, "incompatible", incompatible);
        check(TwistValidator.validate(Set.of("bond"), definitions).contains("bond requires lives"), "dependency");
        check(TwistValidator.validate(Set.of("bond", "lives", "incompatible"), definitions)
                .contains("bond conflicts with incompatible"), "one-sided conflict");
        check(TwistValidator.validate(Set.of("bond", "lives"), definitions).isEmpty(), "valid selection");
        check(TwistValidator.validate(Set.of("missing"), definitions).contains("Unknown twist: missing"), "unknown twist");

        TwistSelection selection = new TwistSelection(Map.of(
                "bond", TwistOwnership.PERSISTENT,
                "lives", TwistOwnership.ROTATING,
                "incompatible", TwistOwnership.DISABLED));
        check(selection.persistent().equals(Set.of("bond")), "persistent selection");
        check(selection.rotating().equals(Set.of("lives")), "rotating selection");
    }

    private static void check(boolean valid, String message) {
        if (!valid) throw new AssertionError(message);
    }
}
