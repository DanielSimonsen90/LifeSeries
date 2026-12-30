package net.mat0u5.lifeseries.seasons.season.customlife;

import net.mat0u5.lifeseries.seasons.twist.CustomLifeProfile;
import net.mat0u5.lifeseries.seasons.twist.RandomEventSchedule;
import net.mat0u5.lifeseries.seasons.twist.Twist;
import net.mat0u5.lifeseries.seasons.twist.TwistActivationContext;
import net.mat0u5.lifeseries.seasons.twist.TwistIds;
import net.mat0u5.lifeseries.seasons.twist.TwistOwnership;

import java.util.List;
import java.util.Map;

/** Owns the random event schedule, which is saved with the session like any other twist state. */
final class CustomLifeRandomEvents implements Twist {
    static final String ID = TwistIds.RANDOM_EVENTS;
    static final String CHANCE = "chance_percent";
    static final String INTERVAL = "interval_minutes";
    static final String DURATION = "duration_minutes";
    static final int DEFAULT_CHANCE_PERCENT = 10;
    static final int DEFAULT_INTERVAL_MINUTES = 5;
    /** One Minecraft day. */
    static final int DEFAULT_DURATION_MINUTES = 20;
    private static final long TICKS_PER_MINUTE = 60 * 20L;

    private final CustomLife season;
    final RandomEventSchedule schedule = new RandomEventSchedule();

    CustomLifeRandomEvents(CustomLife season) {
        this.season = season;
    }

    @Override public String id() { return ID; }

    @Override public void activate(TwistActivationContext context) {
        season.randomEvents = this;
        context.own(() -> season.randomEvents = null);
    }

    @Override public String saveState() { return schedule.save(); }

    @Override public void restoreState(String state) { schedule.restore(state); }

    static RandomEventSchedule.Rules rules(CustomLifeProfile profile) {
        return new RandomEventSchedule.Rules(
                CustomLife.number(profile, ID, CHANCE, DEFAULT_CHANCE_PERCENT),
                CustomLife.number(profile, ID, INTERVAL, DEFAULT_INTERVAL_MINUTES) * TICKS_PER_MINUTE,
                CustomLife.number(profile, ID, DURATION, DEFAULT_DURATION_MINUTES) * TICKS_PER_MINUTE);
    }

    /** The wildcards the profile lets an event pick, whether or not they are free to run right now. */
    static List<String> pool(CustomLifeProfile profile) {
        var settings = profile.settings().getOrDefault(ID, Map.of());

        return TwistIds.RANDOM_EVENT_WILDCARDS
                .stream()
                .filter(id -> !(settings.get("allow_" + id) instanceof CustomLifeProfile.Flag flag) || flag.value())
                .filter(id -> CustomLife.allowedModes(id).contains(TwistOwnership.PERSISTENT))
                .toList();
    }

    /** The pool without the wildcards that are already on or taking turns in the rotation. */
    static List<String> candidates(CustomLifeProfile profile) {
        var persistent = profile.selection().persistent();
        var rotating = profile.rotation().enabled() ? profile.selection().rotating() : java.util.Set.<String>of();

        return pool(profile)
                .stream()
                .filter(id -> !persistent.contains(id) && !rotating.contains(id))
                .toList();
    }
}
