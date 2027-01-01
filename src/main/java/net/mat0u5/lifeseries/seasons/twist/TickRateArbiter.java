package net.mat0u5.lifeseries.seasons.twist;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.function.DoubleConsumer;
import java.util.function.DoubleSupplier;

/** Coordinates persistent world speed and temporary player overrides on the server thread. */
public final class TickRateArbiter {
    @FunctionalInterface
    public interface Queue {
        void schedule(int delay, Runnable callback);
    }

    private record Override(double rate, int rampTicks) {}

    private final DoubleSupplier current;
    private final DoubleConsumer write;
    private final Queue queue;
    private final Map<Object, Override> overrides = new LinkedHashMap<>();
    private double baseline;
    private long revision;
    private boolean returning;
    private boolean ramping;

    public TickRateArbiter(DoubleSupplier current, DoubleConsumer write, Queue queue) {
        this.current = current;
        this.write = write;
        this.queue = queue;
        baseline = current.getAsDouble();
    }

    public void setBaseline(double rate) {
        baseline = rate;
        if (!overrides.isEmpty() || returning) return;
        ++revision;
        ramping = false;
        write.accept(rate);
    }

    public void rampBaseline(double rate, int ticks) {
        baseline = rate;
        if (overrides.isEmpty() && !returning) rampTo(() -> baseline, ticks);
    }

    public void temporarilySet(double rate, int rampTicks, int durationTicks, Runnable onReturn) {
        if (overrides.isEmpty() && !returning && !ramping) baseline = current.getAsDouble();
        returning = false;
        Object owner = new Object();
        Override request = new Override(rate, rampTicks);
        overrides.put(owner, request);
        rampTo(request::rate, rampTicks);
        queue.schedule(durationTicks, () -> expire(owner, onReturn));
    }

    /** The rate the world returns to, without any temporary override or half finished ramp. */
    public double baseline() {
        return hasTemporarySpeed() || ramping ? baseline : current.getAsDouble();
    }

    public boolean hasTemporarySpeed() {
        return !overrides.isEmpty() || returning;
    }

    public void reset(double rate) {
        overrides.clear();
        returning = false;
        setBaseline(rate);
    }

    /** Drops every temporary override and returns to the current baseline. */
    public void endOverrides() {
        if (hasTemporarySpeed()) reset(baseline);
    }

    private void expire(Object owner, Runnable onReturn) {
        Map.Entry<Object, Override> effective = null;
        for (Map.Entry<Object, Override> entry : overrides.entrySet()) effective = entry;
        Override expired = overrides.remove(owner);
        if (expired == null || effective.getKey() != owner) return;
        if (overrides.isEmpty()) {
            returning = true;
            rampTo(() -> baseline, expired.rampTicks());
            onReturn.run();
        } else {
            Override latest = null;
            for (Override request : overrides.values()) latest = request;
            rampTo(latest::rate, latest.rampTicks());
        }
    }

    private void rampTo(DoubleSupplier target, int ticks) {
        long captured = ++revision;
        ramping = true;
        double start = current.getAsDouble();
        for (int tick = 0; tick < ticks; tick++) {
            double progress = (double) tick / ticks;
            queue.schedule(tick, () -> {
                if (revision == captured) write.accept(start + (target.getAsDouble() - start) * progress);
            });
        }
        queue.schedule(ticks + 1, () -> {
            if (revision != captured) return;
            write.accept(target.getAsDouble());
            ramping = false;
            returning = false;
        });
    }
}
