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
        recoversFromDeactivationFailure();
    }

    private static void recoversFromDeactivationFailure() {
        TwistRegistry registry = new TwistRegistry();
        AtomicInteger remaining = new AtomicInteger(47);
        AtomicInteger liveResources = new AtomicInteger();
        registry.register("a", () -> new Twist() {
            public String id() { return "a"; }
            public void activate(TwistActivationContext context) {
                liveResources.incrementAndGet();
                context.resources().ownEntity(liveResources::decrementAndGet);
            }
            public String saveState() { return Integer.toString(remaining.get()); }
            public void restoreState(String data) { remaining.set(Integer.parseInt(data)); }
            public void deactivate() { remaining.set(0); }
        });
        registry.register("b", () -> new Twist() {
            private boolean fail = true;
            public String id() { return "b"; }
            public void deactivate() {
                if (fail) {
                    fail = false;
                    throw new IllegalStateException("deactivation failed");
                }
            }
        });
        registry.register("c", () -> new Twist() {
            public String id() { return "c"; }
            public void activate(TwistActivationContext context) {
                liveResources.incrementAndGet();
                context.resources().ownEntity(liveResources::decrementAndGet);
            }
        });
        TwistManager manager = new TwistManager(registry);
        TwistTransitionCoordinator coordinator = new TwistTransitionCoordinator(manager, Map.of(
                "a", new TwistDefinition("a", Set.of(), Set.of()),
                "b", new TwistDefinition("b", Set.of(), Set.of()),
                "c", new TwistDefinition("c", Set.of(), Set.of())));
        Map<String, TwistOwnership> original = Map.of("a", TwistOwnership.PERSISTENT, "b", TwistOwnership.ROTATING);
        coordinator.apply(new TwistSelection(original));
        manager.pause("a");
        try {
            coordinator.apply(new TwistSelection(Map.of("c", TwistOwnership.PERSISTENT)));
            throw new AssertionError("expected deactivation failure");
        } catch (IllegalStateException expected) {
            check(coordinator.current().equals(original), "selection rolled back");
            check(manager.activeIds().equals(original.keySet()), "only original twists are active");
            check(manager.state("a") == TwistManager.State.PAUSED, "pause state restored");
            check(remaining.get() == 47, "logical state restored");
            check(liveResources.get() == 1, "only recovered activation owns resources");
        }
        coordinator.apply(new TwistSelection(Map.of()));
        check(liveResources.get() == 0, "cleanup remains retryable after rollback");
    }

    private static void check(boolean value, String message) {
        if (!value) throw new AssertionError(message);
    }
}
