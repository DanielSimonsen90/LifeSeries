package net.mat0u5.lifeseries.seasons.twist;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;

/** Exercises lifecycle ownership, generation guards and scoped cleanup. */
public final class TwistEventSmokeTest {
    public static void main(String[] args) {
        TwistEventBus bus = new TwistEventBus(1);
        SessionClock clock = new SessionClock(0);
        AtomicInteger hits = new AtomicInteger();
        List<String> cleanup = new ArrayList<>();
        TwistActivationContext first = new TwistActivationContext("snails", bus, clock);
        first.subscribe("kill", event -> hits.incrementAndGet());
        first.own(() -> cleanup.add("first"));
        first.own(() -> cleanup.add("second"));
        bus.publish(new TwistEvent("kill", 1, null));
        check(hits.get() == 1, "dispatch");
        first.close();
        first.close();
        check(cleanup.equals(List.of("second", "first")), "LIFO idempotent cleanup");
        bus.publish(new TwistEvent("kill", 1, null));
        check(hits.get() == 1, "closed subscriber");

        TwistActivationContext second = new TwistActivationContext("trivia", bus, clock);
        second.subscribe("kill", event -> hits.incrementAndGet());
        bus.publish(new TwistEvent("kill", 0, null));
        check(hits.get() == 1, "stale event ignored");
        bus.publish(new TwistEvent("kill", 1, null));
        check(hits.get() == 2, "independent subscriber");
        bus.nextGeneration();
        check(!second.valid(), "old activation invalidated");
        bus.publish(new TwistEvent("kill", 1, null));
        check(hits.get() == 2, "old generation ignored");
        second.close();

        TwistActivationContext third = new TwistActivationContext("snails", bus, clock);
        third.subscribe("kill", event -> hits.incrementAndGet());
        bus.publish(new TwistEvent("kill", 2, null));
        check(hits.get() == 3, "new generation");
        third.close();
    }

    private static void check(boolean valid, String label) {
        if (!valid) throw new AssertionError(label);
    }
}
