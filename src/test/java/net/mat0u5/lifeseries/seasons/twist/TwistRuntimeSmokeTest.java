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
        var checkpointPath = directory.resolve("world").resolve("lifeseries").resolve("twists.properties");
        var otherWorldPath = directory.resolve("other-world").resolve("lifeseries").resolve("twists.properties");
        try {
            var checkpoint = new TwistWorldCheckpoint(checkpointPath);
            var sessionTime = new TwistCheckpoint.SessionTime(75_000L, 400_000L);
            checkpoint.save(original, sessionTime);
            var missingWorld = new TwistWorldCheckpoint(otherWorldPath);
            check(missingWorld.restore(new TwistRuntime(new TwistRegistry())).isEmpty(), "new world cannot inherit another world");
            original.reload();
            check(original.scheduler().pendingCount() == 1, "reload replaces old callback with one new callback");
            original.tick();
            original.tick();
            check(callbacks.get() == 0, "pre-reload callback cannot run at its former deadline");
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
            var reopenedWorld = new TwistWorldCheckpoint(checkpointPath);
            check(reopenedWorld.restore(restored).orElseThrow().equals(sessionTime),
                    "world reopen restores session timing independently of logical ticks");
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
            reopenedWorld.finish();
            check(!Files.exists(checkpointPath), "finished sessions cannot be restored on restart");
            TwistCheckpointStore.save(checkpointPath, new TwistCheckpoint(0, 3, Map.of(), Map.of()));
            var legacyWorld = new TwistWorldCheckpoint(checkpointPath);
            check(legacyWorld.restore(new TwistRuntime(new TwistRegistry())).orElseThrow().elapsedMicros() == 150_000L,
                    "checkpoints written before session timing was recorded still recover");
            legacyWorld.finish();
            Files.writeString(checkpointPath, "version=unsupported");
            var unreadable = new TwistWorldCheckpoint(checkpointPath);
            try {
                unreadable.restore(new TwistRuntime(new TwistRegistry()));
                throw new AssertionError("unsupported checkpoint accepted");
            } catch (java.io.IOException expected) {
                unreadable.finish();
                check(Files.exists(checkpointPath), "unreadable checkpoint stays available for inspection");
            }
        } finally {
            Files.deleteIfExists(checkpointPath);
            Files.deleteIfExists(checkpointPath.getParent());
            Files.deleteIfExists(checkpointPath.getParent().getParent());
            Files.delete(directory);
        }
    }

    private static void check(boolean valid, String label) {
        if (!valid) throw new AssertionError(label);
    }
}
