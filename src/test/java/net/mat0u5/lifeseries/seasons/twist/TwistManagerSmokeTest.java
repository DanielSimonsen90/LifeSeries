package net.mat0u5.lifeseries.seasons.twist;

/**
 * Dependency-free smoke test runnable with javac/java on the three pure-Java
 * twist core classes. This does not replace loader/server integration tests.
 */
public final class TwistManagerSmokeTest {
    private static final class FakeTwist implements Twist {
        int activations, pauses, resumes, deactivations;
        public String id() { return "test"; }
        public void activate() { activations++; }
        public void pause() { pauses++; }
        public void resume() { resumes++; }
        public void deactivate() { deactivations++; }
    }

    public static void main(String[] args) {
        TwistRegistry registry = new TwistRegistry();
        FakeTwist fake = new FakeTwist();
        registry.register("test", () -> fake);
        TwistManager manager = new TwistManager(registry);
        manager.activate("test");
        assertState(manager.isActive("test") && fake.activations == 1, "activation");
        manager.pause("test");
        manager.pause("test");
        assertState(manager.state("test") == TwistManager.State.PAUSED && fake.pauses == 1, "pause idempotence");
        manager.resume("test");
        manager.resume("test");
        assertState(fake.resumes == 1, "resume idempotence");
        manager.deactivate("test");
        assertState(!manager.isActive("test") && fake.deactivations == 1, "deactivation");
        try {
            registry.register("test", FakeTwist::new);
            throw new AssertionError("Duplicate registration was accepted");
        } catch (IllegalArgumentException expected) {
            // Expected.
        }
    }

    private static void assertState(boolean condition, String label) {
        if (!condition) throw new AssertionError(label);
    }
}
