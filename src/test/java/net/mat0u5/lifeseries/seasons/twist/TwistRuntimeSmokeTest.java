package net.mat0u5.lifeseries.seasons.twist;

import java.nio.file.Files;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;

public final class TwistRuntimeSmokeTest {
    public static void main(String[] args) throws Exception {
        verifyCustomLifeRotation();
        verifyCallbackRotation();
        verifyCustomLifeObjectives();
        verifyProfileValidation();
        verifyProfileRollback();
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
            AtomicBoolean resumedRunning = new AtomicBoolean();
            balance.set(0);
            restored.register(definition, () -> new Twist() {
                public String id() { return definition.id(); }
                public String saveState() { return Integer.toString(balance.get()); }
                public void restoreState(String data) { balance.set(Integer.parseInt(data)); }
                public void resume() { resumedRunning.set(restored.clock().running()); }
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
            check(resumedRunning.get(), "twists resume against a running clock");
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

    private static void verifyProfileValidation() {
        var definitions = Map.of(
                "count", new TwistDefinition("count", Set.of(), Set.of("time")),
                "time", new TwistDefinition("time", Set.of(), Set.of()),
                "progression", new TwistDefinition("progression", Set.of("realm"), Set.of()));
        var selection = new TwistSelection(Map.of(
                "count", TwistOwnership.PERSISTENT, "time", TwistOwnership.PERSISTENT,
                "progression", TwistOwnership.PERSISTENT, "unknown", TwistOwnership.DISABLED));
        var settings = Map.of("count", Map.<String, CustomLifeProfile.SettingValue>of(
                "start", new CustomLifeProfile.Text("3")));
        var rule = new CustomLifeProfile.SettingRule(CustomLifeProfile.WholeNumber.class,
                value -> ((CustomLifeProfile.WholeNumber) value).value() > 0, "positive integer");
        var profile = new CustomLifeProfile(99, "test", selection, new CustomLifeProfile.Rotation(true, 0), settings);
        var errors = profile.validate(definitions, Map.of("count", Map.of("start", rule)));
        for (String expected : java.util.List.of("Unsupported profile schema version: 99",
                "Unknown twist: unknown", "Rotation requires a positive concurrent twist limit",
                "Rotation requires at least one eligible twist", "count conflicts with time",
                "progression requires realm", "Invalid setting count.start: expected positive integer")) {
            check(errors.contains(expected), "profile validation reports " + expected);
        }
    }

    private static void verifyProfileRollback() throws Exception {
        var directory = Files.createTempDirectory("custom-life-profile");
        var path = directory.resolve("profile.properties");
        var old = new TwistDefinition("old", Set.of(), Set.of());
        var next = new TwistDefinition("next", Set.of(), Set.of());
        var runtime = new TwistRuntime(new TwistRegistry());
        runtime.register(old, () -> new Twist() {
            private String state = "original";
            public String id() { return "old"; }
            public String saveState() { return state; }
            public void restoreState(String saved) { state = saved; }
        });
        runtime.register(next, () -> new Twist() {
            public String id() { return "next"; }
        });
        var oldSelection = new TwistSelection(Map.of("old", TwistOwnership.PERSISTENT));
        var newSelection = new TwistSelection(Map.of("next", TwistOwnership.PERSISTENT));
        var profile = new CustomLifeProfile(1, "example", newSelection,
                new CustomLifeProfile.Rotation(false, 0), Map.of());
        var store = new CustomLifeProfileStore(path);
        var profiles = new CustomLifeProfiles(store, Map.of("old", old, "next", next), Map.of());
        runtime.start();
        runtime.apply(oldSelection);
        runtime.tick();
        var originalState = runtime.checkpoint();
        try {
            // A directory at the destination makes atomic publication fail after activation.
            Files.createDirectory(path);
            try {
                profiles.apply(() -> true, 0, profile, (previous, candidate) ->
                        runtime.applyReversible(candidate.selection())::run);
                throw new AssertionError("profile persistence failure accepted");
            } catch (java.io.IOException expected) {
                check(runtime.checkpoint().equals(originalState), "failed profile save restores running state");
                check(profiles.read().isEmpty(), "failed profile save leaves revision unchanged");
            }
            Files.delete(path);
            var saved = profiles.apply(() -> true, 0, profile, (previous, candidate) ->
                    runtime.applyReversible(candidate.selection())::run);
            check(store.load().orElseThrow().equals(saved), "profile round-trips after successful apply");
            check(runtime.manager().isActive("next"), "successful apply activates selection");
            try {
                profiles.apply(() -> true, 0, profile, (previous, candidate) -> {
                    throw new AssertionError("stale edit mutated running session");
                });
                throw new AssertionError("stale profile edit accepted");
            } catch (IllegalStateException expected) {
                check(store.load().orElseThrow().equals(saved), "stale edit preserves saved profile");
            }
        } finally {
            runtime.stop();
            Files.deleteIfExists(path);
            Files.delete(directory);
        }
    }

    private static void verifyCallbackRotation() {
        var callback = new CallbackRotation();
        callback.start(0);
        check(callback.tick(5999, 144000, .75, 2) == -1, "callback holds its first selection for five minutes");
        check(callback.tick(6000, 144000, .75, 2) == 1, "callback begins with one rotating twist");
        check(callback.tick(60000, 144000, .75, 2) == 2, "callback respects the cap when ramping up");
        check(callback.tick(102000, 144000, .75, 2) == 2, "callback finale respects the cap");
        check(callback.tick(108000, 144000, .75, 2) == 0, "callback releases rotating twists at the cutoff");
        var restored = new CallbackRotation();
        restored.restore(callback.save());
        check(CallbackRotation.ended(restored.save()) && restored.activeLimit(2, 0) == 0,
                "callback checkpoint retains the completed finale");
        check(restored.tick(112000, 144000, .75, 2) == -1, "completed callback does not start again");
    }

    private static void verifyCustomLifeRotation() {
        var runtime = new TwistRuntime(new TwistRegistry());
        var activations = new AtomicInteger();
        var ticks = new AtomicInteger();
        runtime.register(new TwistDefinition("base", Set.of(), Set.of()), () -> new Twist() {
            public String id() { return "base"; }
            public void activate() { activations.incrementAndGet(); }
        });
        runtime.register(new TwistDefinition("extra", Set.of("base"), Set.of()), () -> new Twist() {
            public String id() { return "extra"; }
            public void onSessionTick() { ticks.incrementAndGet(); }
        });
        runtime.start();
        var controller = new CustomLifeRotationController(runtime, new java.util.Random(0), 2);
        var original = new CustomLifeProfile(1, "test",
                new TwistSelection(Map.of("base", TwistOwnership.PERSISTENT, "extra", TwistOwnership.ROTATING)),
                new CustomLifeProfile.Rotation(true, 1), Map.of());
        controller.apply(original);
        check(runtime.manager().activeIds().equals(Set.of("base", "extra")), "rotation satisfies persistent prerequisite");

        var migrated = new CustomLifeProfile(1, "test",
                new TwistSelection(Map.of("base", TwistOwnership.ROTATING, "extra", TwistOwnership.ROTATING)),
                new CustomLifeProfile.Rotation(true, 2), Map.of());
        var rollback = controller.apply(migrated);
        check(activations.get() == 1, "migration preserves active instance");
        check(runtime.checkpoint().ownership().get("base") == TwistOwnership.ROTATING, "ownership moved");
        rollback.run();
        check(runtime.checkpoint().ownership().get("base") == TwistOwnership.PERSISTENT
                && activations.get() == 1, "migration rollback preserves active instance");

        runtime.tick();
        runtime.pause();
        runtime.tick();
        controller.tick();
        check(runtime.clock().elapsedTicks() == 1 && ticks.get() == 1, "paused rotation does not tick world modifiers");
        runtime.resume();
        runtime.tick();
        controller.tick();
        check(runtime.manager().activeIds().contains("extra") && ticks.get() == 2,
                "rotation and world modifier tick after resume");

        var saved = runtime.checkpoint();
        var resumed = new TwistRuntime(new TwistRegistry());
        for (String id : Set.of("base", "extra")) {
            resumed.register(runtime.definition(id), () -> new Twist() {
                public String id() { return id; }
            });
        }
        resumed.restore(saved);
        var reopened = new CustomLifeRotationController(resumed, new java.util.Random(1), 2);
        reopened.recover(original);
        reopened.tick();
        check(resumed.checkpoint().ownership().equals(saved.ownership()), "paused recovery keeps checkpoint selection");
        resumed.stop();
        runtime.stop();
    }

    private static void verifyCustomLifeObjectives() {
        var boogeyman = CustomLifeObjectiveActivation.Objective.BOOGEYMAN;
        var society = CustomLifeObjectiveActivation.Objective.SECRET_SOCIETY;
        var tasks = CustomLifeObjectiveActivation.Objective.SECRET_TASKS;
        var enabled = Set.of(boogeyman, society, tasks);
        check(CustomLifeObjectiveActivation.resolve(CustomLifeObjectiveActivation.Mode.COMBINED, enabled, null)
                .equals(enabled), "combined objectives run together");
        check(CustomLifeObjectiveActivation.resolve(CustomLifeObjectiveActivation.Mode.EXCLUSIVE, enabled, boogeyman)
                .equals(Set.of(boogeyman, tasks)), "exclusive objective leaves independent tasks");
        check(CustomLifeObjectiveActivation.resolve(CustomLifeObjectiveActivation.Mode.EXECUTOR_CHOICE, enabled, null)
                .equals(Set.of(tasks)), "pending executor choice leaves independent tasks");
        check(CustomLifeObjectiveActivation.resolve(CustomLifeObjectiveActivation.Mode.EXECUTOR_CHOICE, enabled, society)
                .equals(Set.of(society, tasks)), "executor choice activates one managed objective");
    }

    private static void check(boolean valid, String label) {
        if (!valid) throw new AssertionError(label);
    }
}
