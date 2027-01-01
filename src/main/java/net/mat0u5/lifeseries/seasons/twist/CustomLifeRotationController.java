package net.mat0u5.lifeseries.seasons.twist;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Random;
import java.util.Set;

/** Owns rotation decisions for one Custom Life session on the server thread. */
public final class CustomLifeRotationController {
    private final TwistRuntime runtime;
    private final Random random;
    private final long intervalTicks;
    private CustomLifeProfile profile;
    private long nextWindow;

    public CustomLifeRotationController(TwistRuntime runtime, Random random, long intervalTicks) {
        this.runtime = Objects.requireNonNull(runtime);
        this.random = Objects.requireNonNull(random);
        if (intervalTicks <= 0) throw new IllegalArgumentException("Rotation interval must be positive");
        this.intervalTicks = intervalTicks;
    }

    /**
     * Apply a validated desired profile, retaining still-eligible running twists where possible.
     * The returned rollback must run before another apply or tick.
     */
    public Runnable apply(CustomLifeProfile candidate) {
        return apply(candidate, candidate.rotation().maxConcurrent());
    }

    public Runnable apply(CustomLifeProfile candidate, int limit) {
        Objects.requireNonNull(candidate);
        var previous = profile;
        long previousWindow = nextWindow;
        long window = currentWindow() + 1;
        Runnable rollback = runtime.applyReversible(resolve(candidate, runtime.manager().activeIds(), limit));
        profile = candidate;
        nextWindow = previous == null ? window : Math.max(window, previousWindow);
        return () -> {
            rollback.run();
            profile = previous;
            nextWindow = previousWindow;
        };
    }

    /** Reattach to a recovered runtime without rerolling or reactivating its saved selection. */
    public void recover(CustomLifeProfile saved) {
        Objects.requireNonNull(saved);
        TwistCheckpoint checkpoint = runtime.checkpoint();
        if (checkpoint == null) throw new IllegalStateException("No recovered Custom Life runtime");
        requireCompatibleCheckpoint(saved, checkpoint);
        profile = saved;
        nextWindow = currentWindow() + 1;
    }

    public static void requireCompatibleCheckpoint(CustomLifeProfile saved, TwistCheckpoint checkpoint) {
        var ownership = checkpoint.ownership();
        var expected = saved.selection().persistent();
        if (!new TwistSelection(ownership).persistent().equals(expected)) {
            throw new IllegalArgumentException("Saved profile does not match checkpoint persistent twists");
        }
        var rotating = new LinkedHashSet<>(new TwistSelection(ownership).rotating());
        removeRandomEvent(saved, checkpoint, rotating);
        boolean callbackEnded = expected.contains(CallbackRotation.ID)
                && CallbackRotation.ended(checkpoint.state().get(CallbackRotation.ID));
        if (!saved.selection().rotating().containsAll(rotating)
                || saved.rotation().enabled() && rotating.isEmpty() && !callbackEnded
                || callbackEnded && !rotating.isEmpty()
                || rotating.size() > (saved.rotation().enabled() ? saved.rotation().maxConcurrent() : 0)) {
            throw new IllegalArgumentException("Saved profile does not match checkpoint rotating twists");
        }
    }

    /** A running random event is checkpointed as rotating, without taking a place in the rotation. */
    private static void removeRandomEvent(CustomLifeProfile saved, TwistCheckpoint checkpoint, Set<String> rotating) {
        if (!saved.selection().persistent().contains(TwistIds.RANDOM_EVENTS)) return;

        String event = RandomEventSchedule.eventOf(checkpoint.state().get(TwistIds.RANDOM_EVENTS));
        if (saved.rotation().enabled() && saved.selection().rotating().contains(event)) return;

        rotating.remove(event);
    }

    /** Applies the random event that started or ended, keeping the rotating twists as they are. */
    public void refresh() {
        if (profile == null || !runtime.clock().running()) return;

        var active = runtime.manager().activeIds();
        int rotating = profile.rotation().enabled()
                ? (int) active.stream().filter(profile.selection().rotating()::contains).count()
                : 0;
        runtime.apply(resolve(profile, active, rotating));
    }

    /** Run after the session advances the runtime clock. A paused runtime cannot rotate. */
    public void tick() {
        if (profile == null || !profile.rotation().enabled() || !runtime.clock().running()) return;
        long window = currentWindow();
        if (window < nextWindow) return;
        rotate(profile.rotation().maxConcurrent());
        nextWindow = window + 1;
    }

    private long currentWindow() {
        return runtime.clock().elapsedTicks() / intervalTicks;
    }

    public void rotate(int limit) {
        if (profile == null || !profile.rotation().enabled() || !runtime.clock().running()) return;
        runtime.apply(resolve(profile, Set.of(), limit));
    }

    private TwistSelection resolve(CustomLifeProfile candidate, Set<String> preserve, int limit) {
        Map<String, TwistOwnership> desired = new LinkedHashMap<>();
        candidate.selection().persistent().forEach(id -> desired.put(id, TwistOwnership.PERSISTENT));
        addRandomEvent(candidate, desired);
        if (candidate.rotation().enabled()) {
            var eligible = new ArrayList<>(candidate.selection().rotating().stream().sorted().toList());
            if (eligible.isEmpty()) throw new IllegalArgumentException("Rotation requires at least one eligible twist");
            if (limit < 0 || limit > candidate.rotation().maxConcurrent()) {
                throw new IllegalArgumentException("Rotation exceeds its allowed concurrent twist limit");
            }
            if (limit == 0) return new TwistSelection(desired);
            Set<String> chosen = new LinkedHashSet<>();
            for (String id : eligible) {
                if (preserve.contains(id)) include(id, eligible, chosen, desired.keySet(), limit);
            }
            Collections.shuffle(eligible, random);
            for (String id : eligible) include(id, eligible, chosen, desired.keySet(), limit);
            if (chosen.isEmpty()) throw new IllegalArgumentException("No rotating twist fits the rotation limit and dependencies");
            chosen.forEach(id -> desired.put(id, TwistOwnership.ROTATING));
        }
        return new TwistSelection(desired);
    }

    private void addRandomEvent(CustomLifeProfile candidate, Map<String, TwistOwnership> desired) {
        if (!desired.containsKey(TwistIds.RANDOM_EVENTS)) return;
        else if (!runtime.manager().isActive(TwistIds.RANDOM_EVENTS)) return;

        String event = RandomEventSchedule.eventOf(runtime.manager().snapshot(TwistIds.RANDOM_EVENTS).data());
        if (event.isEmpty() || desired.containsKey(event)) return;
        else if (candidate.rotation().enabled() && candidate.selection().rotating().contains(event)) return;

        desired.put(event, TwistOwnership.ROTATING);
    }

    private void include(String id, List<String> eligible, Set<String> chosen, Set<String> persistent, int limit) {
        Set<String> group = new LinkedHashSet<>();
        if (collect(id, eligible, persistent, group) && unionSize(chosen, group) <= limit) chosen.addAll(group);
    }

    private boolean collect(String id, List<String> eligible, Set<String> persistent, Set<String> group) {
        if (persistent.contains(id)) return true;
        if (!eligible.contains(id)) return false;
        if (!group.add(id)) return true;
        for (String dependency : runtime.definition(id).dependencies()) {
            if (!collect(dependency, eligible, persistent, group)) return false;
        }
        return true;
    }

    private static int unionSize(Set<String> first, Set<String> second) {
        int size = first.size();
        for (String id : second) if (!first.contains(id)) size++;
        return size;
    }
}
