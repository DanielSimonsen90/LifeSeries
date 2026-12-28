package net.mat0u5.lifeseries.seasons.twist;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.Iterator;
import java.util.List;
import java.util.Objects;

/**
 * Session-clock scheduler. All due work executes only while the clock runs.
 * Tasks are scoped to their owner's activation generation, and stale tasks
 * are dropped rather than replayed after reload.
 */
public final class TwistScheduler {
    private final SessionClock clock;
    private final TwistEventBus events;
    private final List<Task> tasks = new ArrayList<>();
    private long nextSequence;

    public TwistScheduler(SessionClock clock, TwistEventBus events) {
        this.clock = Objects.requireNonNull(clock);
        this.events = Objects.requireNonNull(events);
    }

    public AutoCloseable schedule(TwistActivationContext owner, long delayTicks, Runnable callback) {
        Objects.requireNonNull(owner, "owner");
        Objects.requireNonNull(callback, "callback");
        if (!owner.valid() || owner.generation() != events.generation()) {
            throw new IllegalStateException("Expired activation");
        }
        if (delayTicks < 0) throw new IllegalArgumentException("Negative delay");
        Task task = new Task(owner, clock.deadlineAfter(delayTicks), nextSequence++, callback);
        tasks.add(task);
        AutoCloseable cancellation = () -> task.cancelled = true;
        owner.own(cancellation);
        return cancellation;
    }

    /** Call once after advancing the session clock; never call during pause. */
    public void dispatchDue() {
        if (!clock.running()) return;
        long now = clock.elapsedTicks();
        List<Task> due = new ArrayList<>();
        Iterator<Task> iterator = tasks.iterator();
        while (iterator.hasNext()) {
            Task task = iterator.next();
            if (task.cancelled || !task.owner.valid()) {
                iterator.remove();
            } else if (task.deadline <= now) {
                due.add(task);
                iterator.remove();
            }
        }
        due.sort(Comparator.comparingLong((Task task) -> task.deadline)
                .thenComparingLong(task -> task.sequence));
        RuntimeException failure = null;
        for (Task task : due) {
            if (task.cancelled || !task.owner.valid()) continue;
            try {
                task.callback.run();
            } catch (RuntimeException exception) {
                if (failure == null) failure = new IllegalStateException("Scheduled twist callback failed");
                failure.addSuppressed(exception);
            }
        }
        if (failure != null) throw failure;
    }

    public void discardStale() {
        tasks.removeIf(task -> task.cancelled || !task.owner.valid());
    }

    public int pendingCount() {
        discardStale();
        return tasks.size();
    }

    private static final class Task {
        final TwistActivationContext owner;
        final long deadline;
        final long sequence;
        final Runnable callback;
        boolean cancelled;

        Task(TwistActivationContext owner, long deadline, long sequence, Runnable callback) {
            this.owner = owner;
            this.deadline = deadline;
            this.sequence = sequence;
            this.callback = callback;
        }
    }
}
