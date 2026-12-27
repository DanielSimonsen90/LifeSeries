package net.mat0u5.lifeseries.seasons.twist;

import java.nio.file.Files;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicInteger;

public final class TwistRuntimeSmokeTest {
    public static void main(String[] args) throws Exception {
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
        var legacyQueue = new TwistResourceScope();
        Runnable countdown = legacyQueue.guardTask(callbacks::incrementAndGet);
        legacyQueue.close();
        countdown.run();
        check(callbacks.get() == 1, "queued gameplay task ignored after scope closes");
        restoresPausedAndDiscardsOldCallbacks();
    }

    private static void restoresPausedAndDiscardsOldCallbacks() throws Exception {
        TwistDefinition definition = new TwistDefinition("recovery", Set.of(), Set.of());
        TwistRuntime original = new TwistRuntime(new TwistRegistry());
        AtomicInteger balance = new AtomicInteger(8);
        AtomicInteger callbacks = new AtomicInteger();
        original.register(definition, () -> new Twist() {
            public String id() { return definition.id(); }
            public void activate(TwistActivationContext context) {
                original.scheduler().schedule(context, 3, callbacks::incrementAndGet);
            }
            public String saveState() { return Integer.toString(balance.get()); }
        });
        original.start();
        original.apply(new TwistSelection(Map.of(definition.id(), TwistOwnership.PERSISTENT)));
        original.tick();
        var directory = Files.createTempDirectory("twist-recovery");
        var checkpointPath = directory.resolve("twists.properties");
        try {
            TwistCheckpointStore.save(checkpointPath, original.checkpoint());
            original.stop();

            var restored = new TwistRuntime(new TwistRegistry());
            UUID player = UUID.randomUUID();
            UUID other = UUID.randomUUID();
            AtomicInteger playerResources = new AtomicInteger();
            AtomicInteger otherResources = new AtomicInteger();
            balance.set(0);
            restored.register(definition, () -> new Twist() {
                public String id() { return definition.id(); }
                public String saveState() { return Integer.toString(balance.get()); }
                public void restoreState(String data) { balance.set(Integer.parseInt(data)); }
                public void activate(TwistActivationContext context) {
                    playerResources.incrementAndGet();
                    otherResources.incrementAndGet();
                    context.resources(player).ownEffect(playerResources::decrementAndGet);
                    context.resources(other).ownEntity(otherResources::decrementAndGet);
                }
            });
            restored.restore(TwistCheckpointStore.load(checkpointPath));
            restored.tick();
            check(balance.get() == 8, "durable twist state restored");
            check(restored.clock().elapsedTicks() == 1, "restored paused without advancing");
            check(restored.manager().state(definition.id()) == TwistManager.State.PAUSED, "restored twist paused");
            restored.manager().disconnect(player);
            check(playerResources.get() == 0 && otherResources.get() == 1, "disconnect cleans only that player's resources");
            restored.resume();
            restored.tick();
            restored.tick();
            check(callbacks.get() == 0, "old callbacks never replay");
            restored.stop();
            check(otherResources.get() == 0, "stop cleans the remaining player's resources");
        } finally {
            Files.deleteIfExists(checkpointPath);
            Files.delete(directory);
        }
    }

    private static void check(boolean valid, String label) {
        if (!valid) throw new AssertionError(label);
    }
}
