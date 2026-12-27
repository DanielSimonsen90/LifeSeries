package net.mat0u5.lifeseries.seasons.twist;

import java.util.Objects;

/**
 * Owns temporary entities, effects, subscriptions and scheduled work for a
 * single activation. Resource adapters must only undo changes made by this
 * owner; never clear another twist's or vanilla player's state.
 */
public final class TwistResourceScope implements AutoCloseable {
    private final TwistTaskScope handles = new TwistTaskScope();

    public void ownEntity(AutoCloseable removal) { own(removal); }
    public void ownEffect(AutoCloseable restoration) { own(restoration); }
    public void ownTask(AutoCloseable cancellation) { own(cancellation); }
    /** Guards a callback queued in a scheduler that has no cancellation handle. */
    public Runnable guardTask(Runnable callback) {
        Objects.requireNonNull(callback);
        return () -> {
            if (!isClosed()) callback.run();
        };
    }

    public void ownSubscription(AutoCloseable cancellation) { own(cancellation); }
    public void own(AutoCloseable handle) { handles.own(Objects.requireNonNull(handle)); }
    public boolean isClosed() { return handles.isClosed(); }

    @Override public void close() { handles.close(); }
}
