package net.mat0u5.lifeseries.seasons.twist;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;
import java.util.function.Supplier;

/**
 * Session-owned runtime boundary. Existing preset mechanics remain authoritative
 * until their characterization tests and adapters are in place.
 */
public final class TwistRuntime {
    private final SessionClock clock;
    private final TwistEventBus events;
    private final TwistScheduler scheduler;
    private final TwistManager manager;
    private final TwistRegistry registry;
    private final Map<String, TwistDefinition> definitions = new LinkedHashMap<>();
    private TwistTransitionCoordinator transitions;
    private boolean started;
    private boolean checkpointActive;

    public void register(TwistDefinition definition, Supplier<? extends Twist> factory) {
        if (started) throw new IllegalStateException("Twist session already running");
        registry.register(definition.id(), factory);
        definitions.put(definition.id(), definition);
    }

    TwistDefinition definition(String id) {
        var definition = definitions.get(id);
        if (definition == null) throw new IllegalArgumentException("Unknown twist: " + id);
        return definition;
    }

    public void apply(TwistSelection selection) {
        if (!started) throw new IllegalStateException("No running twist session");
        transitions.apply(selection, clock.running() ? TwistManager.State.ACTIVE : TwistManager.State.PAUSED,
                Map.of());
        checkpointActive = true;
    }

    /** Apply on the server thread and return a rollback for use until the profile save commits. */
    public Runnable applyReversible(TwistSelection selection) {
        if (!started) throw new IllegalStateException("No running twist session");
        var previous = new TwistSelection(transitions.current());
        var previousState = new LinkedHashMap<String, String>();
        manager.activeIds().forEach(id -> previousState.put(id, manager.snapshot(id).data()));
        boolean previousCheckpointActive = checkpointActive;
        apply(selection);
        return () -> {
            transitions.apply(previous, clock.running() ? TwistManager.State.ACTIVE : TwistManager.State.PAUSED,
                    previousState);
            checkpointActive = previousCheckpointActive;
        };
    }

    public void restore(TwistCheckpoint checkpoint) {
        if (started || !manager.activeIds().isEmpty()) throw new IllegalStateException("Twist session already initialized");
        clock.restore(checkpoint.elapsedTicks());
        events.advancePast(checkpoint.sessionGeneration());
        transitions = new TwistTransitionCoordinator(manager, definitions);
        transitions.apply(new TwistSelection(checkpoint.ownership()), TwistManager.State.PAUSED, checkpoint.state());
        started = true;
        checkpointActive = true;
    }

    public TwistCheckpoint checkpoint() {
        if (!started || !checkpointActive) return null;
        Map<String, String> state = new LinkedHashMap<>();
        manager.activeIds().forEach(id -> state.put(id, manager.snapshot(id).data()));
        return new TwistCheckpoint(events.generation(), clock.elapsedTicks(), transitions.current(), state);
    }

    public TwistRuntime(TwistRegistry registry) {
        this.clock = new SessionClock(0);
        this.events = new TwistEventBus(0);
        this.scheduler = new TwistScheduler(clock, events);
        this.registry = Objects.requireNonNull(registry);
        this.manager = new TwistManager(registry, events, clock);
    }

    public SessionClock clock() { return clock; }
    public TwistEventBus events() { return events; }
    public TwistScheduler scheduler() { return scheduler; }
    public TwistManager manager() { return manager; }

    /** Called when the actual session starts, not when countdown begins. */
    public void start() {
        if (started) throw new IllegalStateException("Session already running");
        clock.reset();
        events.nextGeneration();
        transitions = new TwistTransitionCoordinator(manager, definitions);
        started = true;
        clock.start();
    }

    public void pause() {
        if (!started) return;
        clock.pause();
        manager.pauseAll();
    }

    public void resume() {
        if (!started) return;
        // Twists read the clock while resuming, e.g. to decide whether abilities are usable
        clock.start();
        manager.resumeAll();
    }

    /** Rebuild activation resources after configuration reload, keeping per-twist logical state. */
    public void reload() {
        if (!started || manager.activeIds().isEmpty()) return;
        var snapshots = manager.activeIds().stream().sorted().map(manager::snapshot).toList();
        events.nextGeneration();
        scheduler.discardStale();
        RuntimeException failure = null;
        try {
            manager.deactivateAll();
        } catch (RuntimeException cleanup) {
            failure = cleanup;
        }
        for (TwistManager.Snapshot snapshot : snapshots) {
            try {
                manager.restore(snapshot);
            } catch (RuntimeException activation) {
                if (failure == null) failure = new IllegalStateException("Twist reload failed");
                failure.addSuppressed(activation);
            }
        }
        transitions.reconcileActive();
        if (failure != null) throw failure;
    }

    public void tick() {
        if (!started || !clock.running()) return;
        clock.tick();
        scheduler.dispatchDue();
        manager.tickActive();
    }

    public void stop() {
        clock.pause();
        started = false;
        checkpointActive = false;
        events.nextGeneration();
        scheduler.discardStale();
        manager.deactivateAll();
    }
}
