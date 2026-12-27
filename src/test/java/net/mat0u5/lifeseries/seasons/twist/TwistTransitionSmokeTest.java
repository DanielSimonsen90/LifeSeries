package net.mat0u5.lifeseries.seasons.twist;

import java.util.Map;
import java.util.Set;
import java.util.concurrent.atomic.AtomicInteger;

public final class TwistTransitionSmokeTest {
    public static void main(String[] args) {
        TwistRegistry registry = new TwistRegistry();
        AtomicInteger created = new AtomicInteger();
        AtomicInteger failedCleanup = new AtomicInteger();
        registry.register("a", () -> new Twist() {
            public String id() { return "a"; }
            public void activate() { created.incrementAndGet(); }
        });
        registry.register("b", () -> new Twist() {
            public String id() { return "b"; }
            public void activate() { throw new IllegalStateException("activation failed"); }
            public void deactivate() { failedCleanup.incrementAndGet(); }
        });
        TwistManager manager = new TwistManager(registry);
        TwistTransitionCoordinator coordinator = new TwistTransitionCoordinator(manager, Map.of(
                "a", new TwistDefinition("a", Set.of(), Set.of()),
                "b", new TwistDefinition("b", Set.of(), Set.of())
        ));
        coordinator.apply(new TwistSelection(Map.of("a", TwistOwnership.PERSISTENT)));
        check(manager.isActive("a"), "initial activation");
        coordinator.apply(new TwistSelection(Map.of("a", TwistOwnership.ROTATING)));
        check(created.get() == 1, "ownership migration preserves instance");
        try {
            coordinator.apply(new TwistSelection(Map.of("a", TwistOwnership.DISABLED, "b", TwistOwnership.PERSISTENT)));
            throw new AssertionError("expected activation failure");
        } catch (IllegalStateException expected) {
            check(manager.isActive("a"), "failed activation preserves old twist");
            check(!manager.isActive("b"), "failed activation does not register new twist");
            check(failedCleanup.get() == 1, "failed activation performs cleanup");
            check(coordinator.current().get("a") == TwistOwnership.ROTATING, "failed activation preserves selection");
        }
        try {
            coordinator.apply(new TwistSelection(Map.of("unknown", TwistOwnership.PERSISTENT)));
            throw new AssertionError("expected validation failure");
        } catch (IllegalArgumentException expected) {
            check(manager.isActive("a"), "validation cannot mutate runtime");
        }
        coordinator.apply(new TwistSelection(Map.of()));
        check(!manager.isActive("a"), "disabled twist cleaned up");
    }

    private static void check(boolean value, String message) {
        if (!value) throw new AssertionError(message);
    }
}
