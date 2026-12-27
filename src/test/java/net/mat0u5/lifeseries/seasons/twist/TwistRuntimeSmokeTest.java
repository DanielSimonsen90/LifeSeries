package net.mat0u5.lifeseries.seasons.twist;

import java.util.concurrent.atomic.AtomicInteger;

public final class TwistRuntimeSmokeTest {
    public static void main(String[] args) {
        TwistRegistry registry = new TwistRegistry();
        AtomicInteger activations = new AtomicInteger();
        AtomicInteger pauses = new AtomicInteger();
        AtomicInteger resumes = new AtomicInteger();
        registry.register("test", () -> new Twist() {
            public String id() { return "test"; }
            public void activate() { activations.incrementAndGet(); }
            public void pause() { pauses.incrementAndGet(); }
            public void resume() { resumes.incrementAndGet(); }
        });
        TwistRuntime runtime = new TwistRuntime(registry);
        runtime.start();
        runtime.manager().activate("test");
        TwistActivationContext context = new TwistActivationContext("test", runtime.events(), runtime.clock());
        AtomicInteger callbacks = new AtomicInteger();
        runtime.scheduler().schedule(context, 2, callbacks::incrementAndGet);
        runtime.tick();
        runtime.pause();
        runtime.tick();
        check(runtime.clock().elapsedTicks() == 1, "pause freezes clock");
        runtime.resume();
        check(pauses.get() == 1 && resumes.get() == 1, "twist lifecycle pause/resume");
        runtime.tick();
        check(callbacks.get() == 1, "callback after resume");
        runtime.stop();
        check(!runtime.manager().isActive("test"), "stop cleans twist");
        check(!context.valid(), "stop invalidates activation");
        runtime.start();
        check(runtime.clock().elapsedTicks() == 0, "new session resets elapsed time");
        check(activations.get() == 1, "no automatic reactivation");
        runtime.stop();
        context.close();
    }

    private static void check(boolean valid, String label) {
        if (!valid) throw new AssertionError(label);
    }
}
