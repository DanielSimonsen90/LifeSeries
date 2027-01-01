package net.mat0u5.lifeseries.seasons.twist;

import java.util.List;
import java.util.Objects;
import java.util.Random;

/**
 * Decides when a random event starts and ends, in active session ticks.
 * At most one event runs at a time, and the next roll comes one interval after it ends.
 */
public final class RandomEventSchedule {
    private static final String NONE = "";

    private long next = -1;
    private long until;
    private String event = NONE;

    /** How often to roll, how likely a roll starts an event, and how long that event lasts. */
    public record Rules(
            int chancePercent,
            long intervalTicks,
            long durationTicks) {}

    public void start(long elapsedTicks, Rules rules) {
        if (next < 0) next = elapsedTicks + rules.intervalTicks();
    }

    /**
     * @param candidates what an event may run right now. A running event that is no longer listed ends.
     * @return whether {@link #event()} changed
     */
    public boolean tick(long elapsedTicks, Rules rules, List<String> candidates, Random random) {
        start(elapsedTicks, rules);

        if (!event.isEmpty()) {
            if (elapsedTicks < until && candidates.contains(event)) return false;

            end(elapsedTicks, rules);
            return true;
        }
        if (elapsedTicks < next) return false;

        next = elapsedTicks + rules.intervalTicks();
        if (candidates.isEmpty() || random.nextInt(100) >= rules.chancePercent()) return false;

        event = candidates.get(random.nextInt(candidates.size()));
        until = elapsedTicks + rules.durationTicks();
        return true;
    }

    public void end(long elapsedTicks, Rules rules) {
        event = NONE;
        next = elapsedTicks + rules.intervalTicks();
    }

    /** The running event, or an empty string when there is none. */
    public String event() { return event; }

    public String save() {
        return next + ":" + until + ":" + event;
    }

    public void restore(String state) {
        String[] parts = state.split(":", -1);
        if (parts.length != 3) throw new IllegalArgumentException("Invalid random event checkpoint");

        next = Long.parseLong(parts[0]);
        until = Long.parseLong(parts[1]);
        event = Objects.requireNonNull(parts[2]);
    }

    /** The running event of a saved state, or an empty string when there is none or no state. */
    public static String eventOf(String state) {
        if (state == null || state.isEmpty()) return NONE;

        var schedule = new RandomEventSchedule();
        schedule.restore(state);
        return schedule.event;
    }
}
