package net.mat0u5.lifeseries.seasons.twist;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

/**
 * Owns cleanup handles for one activation. Closing never affects other twists.
 * Registrations after close are immediately disposed.
 */
public final class TwistTaskScope implements AutoCloseable {
    private final List<AutoCloseable> handles = new ArrayList<>();
    private boolean closed;

    public void own(AutoCloseable handle) {
        Objects.requireNonNull(handle, "handle");
        if (closed) {
            closeHandle(handle);
        } else {
            handles.add(handle);
        }
    }

    public boolean isClosed() { return closed; }

    @Override
    public void close() {
        if (closed) return;
        closed = true;
        RuntimeException failure = null;
        for (int i = handles.size() - 1; i >= 0; i--) {
            try {
                handles.get(i).close();
            } catch (Exception exception) {
                if (failure == null) failure = new IllegalStateException("Twist cleanup failed");
                failure.addSuppressed(exception);
            }
        }
        handles.clear();
        if (failure != null) throw failure;
    }

    private static void closeHandle(AutoCloseable handle) {
        try {
            handle.close();
        } catch (Exception exception) {
            throw new IllegalStateException("Twist cleanup failed", exception);
        }
    }
}
