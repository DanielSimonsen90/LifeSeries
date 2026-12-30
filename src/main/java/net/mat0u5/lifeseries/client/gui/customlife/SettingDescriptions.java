package net.mat0u5.lifeseries.client.gui.customlife;

import java.util.Map;

/** What each setting does, keyed by {@code <twist>.<setting>}. */
final class SettingDescriptions {
    private static final Map<String, String> DESCRIPTIONS = Map.ofEntries(
            Map.entry(
                    "count_based_lives.default_lives",
                    "Lives each player starts with."),
            Map.entry(
                    "count_based_lives.random_min_lives",
                    "Fewest lives a player can roll. Set both min and max to randomize."),
            Map.entry(
                    "count_based_lives.random_max_lives",
                    "Most lives a player can roll."),
            Map.entry(
                    "time_based_lives.time_default",
                    "Starting time in seconds."),
            Map.entry(
                    "time_based_lives.time_death",
                    "Seconds lost on death, as a negative number."),
            Map.entry(
                    "time_based_lives.time_kill",
                    "Seconds gained for a kill."),
            Map.entry(
                    "time_based_lives.time_death_boogeyman",
                    "Seconds lost when the Boogeyman kills you, as a negative number."),
            Map.entry(
                    "time_based_lives.time_kill_boogeyman",
                    "Seconds the Boogeyman gains for a kill."),
            Map.entry(
                    "time_based_lives.tick_offline_players",
                    "Offline players also lose time while the session runs."),
            Map.entry(
                    "trivia_bot.scheduled",
                    "Bots visit at random times during the session."),
            Map.entry(
                    "trivia_bot.nighttime",
                    "Night stops at midnight until bots have visited."),
            Map.entry(
                    "trivia_bot.in_between",
                    "A bot blocks the In-Between exit on a third death, or at the ability limit."),
            Map.entry(
                    "trivia_bot.trial_percent",
                    "Chance that a right answer lends a random ability. Needs Earned Abilities."),
            Map.entry(
                    "secret_tasks.trial_percent",
                    "Chance that a completed task lends a random ability. Needs Earned Abilities."),
            Map.entry(
                    "earned_abilities.equip_cap",
                    "Most abilities a player can have equipped, 0 for no limit. At the limit, the In-Between gives a Trivia Bot instead of an ability, except with time-based lives, where visits stop."),
            Map.entry(
                    "earned_abilities.dark_red_repeat_percent",
                    "Chance for each In-Between pick past the fifth to be another Dark Red ability, 0 for never."),
            Map.entry(
                    "in_between.end_credits",
                    "Show credits to eliminated players."),
            Map.entry(
                    "random_events.chance_percent",
                    "Chance that a roll starts an event."),
            Map.entry(
                    "random_events.interval_minutes",
                    "Session minutes between rolls. No rolls happen during an event."),
            Map.entry(
                    "random_events.duration_minutes",
                    "How long an event lasts. A Minecraft day is 20 minutes."),
            Map.entry(
                    "callback.turn_off_percent",
                    "How far into the session the rotating wildcards end."),
            Map.entry(
                    "soulmate_bond.assign_seconds",
                    "Session time before players are paired."),
            Map.entry(
                    "soulmate_bond.share_lives",
                    "Soulmates are kept on the same number of lives."),
            Map.entry(
                    "soulmate_bond.allow_partner_pvp",
                    "Soulmates can hurt each other."),
            Map.entry(
                    "boogeyman.activation_mode",
                    "Exclusive runs one objective, Combined runs Boogeyman and Secret Society, Executor Choice waits for your pick in step 2."),
            Map.entry(
                    "boogeyman.choice",
                    "The objective that runs in Exclusive mode when both are on."));

    private SettingDescriptions() {}

    public static String of(String twist, String setting) {
        return DESCRIPTIONS.getOrDefault(twist + "." + setting, "");
    }
}
