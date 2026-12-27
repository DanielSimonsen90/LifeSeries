package net.mat0u5.lifeseries.seasons.twist;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;

public final class TwistSchedulerSmokeTest {
    public static void main(String[] args) throws Exception {
        SessionClock clock = new SessionClock(0);
        TwistEventBus events = new TwistEventBus(1);
        TwistScheduler scheduler = new TwistScheduler(clock, events);
        TwistActivationContext snails = new TwistActivationContext("snails", events, clock);
        List<String> order = new ArrayList<>();
        scheduler.schedule(snails, 2, () -> order.add("first"));
        scheduler.schedule(snails, 2, () -> order.add("second"));
        scheduler.dispatchDue();
        check(order.isEmpty(), "inactive dispatch");
        clock.start();
        clock.tick();
        scheduler.dispatchDue();
        check(order.isEmpty(), "not yet due");
        clock.pause();
        scheduler.dispatchDue();
        check(order.isEmpty(), "paused dispatch");
        clock.start();
        clock.tick();
        scheduler.dispatchDue();
        check(order.equals(List.of("first", "second")), "ordered dispatch");

        scheduler.schedule(snails, 1, () -> order.add("cancelled"));
        snails.close();
        clock.tick();
        scheduler.dispatchDue();
        check(order.size() == 2, "owner cancellation");

        TwistActivationContext trivia = new TwistActivationContext("trivia", events, clock);
        scheduler.schedule(trivia, 1, () -> order.add("stale"));
        events.nextGeneration();
        clock.tick();
        scheduler.dispatchDue();
        check(order.size() == 2 && scheduler.pendingCount() == 0, "generation cancellation");
        trivia.close();

        TwistTransitionPlan plan = TwistTransitionPlan.between(
                Map.of("superpowers", TwistOwnership.PERSISTENT, "snails", TwistOwnership.ROTATING),
                Map.of("superpowers", TwistOwnership.ROTATING, "trivia", TwistOwnership.PERSISTENT));
        check(plan.preserve().equals(Set.of("superpowers")), "ownership migration preserves");
        check(plan.deactivate().equals(Set.of("snails")), "removed twist deactivates");
        check(plan.activate().equals(Set.of("trivia")), "new twist activates");
    }

    private static void check(boolean valid, String label) {
        if (!valid) throw new AssertionError(label);
    }
}
