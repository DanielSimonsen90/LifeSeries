package net.mat0u5.lifeseries.seasons.season.customlife;

import net.mat0u5.lifeseries.LifeSeries;
import net.mat0u5.lifeseries.seasons.season.limitedlife.LimitedLifeConfig;
import net.mat0u5.lifeseries.seasons.season.secretlife.CustomSecretTasks;
import net.mat0u5.lifeseries.seasons.twist.CustomLifeProfileCodec;

/** What each setting resolves to when a profile leaves it out, as the executor GUI reports it. */
final class CustomLifeSettingDefaults {
    private CustomLifeSettingDefaults() {}

    /** The encoded value, or an empty string when the setting has no default. */
    static String of(String twist, String setting) {
        var time = LimitedLifeConfig.get();
        return switch (twist + "." + setting) {
            case "count_based_lives.default_lives" -> startingLives();
            case "time_based_lives.time_default" -> whole(time.TIME_DEFAULT.get());
            case "time_based_lives.time_death" -> whole(time.TIME_DEATH.get());
            case "time_based_lives.time_kill" -> whole(time.TIME_KILL.get());
            case "time_based_lives.time_death_boogeyman" -> whole(time.TIME_DEATH_BOOGEYMAN.get());
            case "time_based_lives.time_kill_boogeyman" -> whole(time.TIME_KILL_BOOGEYMAN.get());
            case "time_based_lives.tick_offline_players", "in_between.end_credits" -> CustomLifeProfileCodec.flag(false);
            case "trivia_bot.nighttime" -> CustomLifeProfileCodec.flag(false);
            case "trivia_bot.scheduled",
                 "trivia_bot.in_between",
                 "soulmate_bond.share_lives",
                 "soulmate_bond.allow_partner_pvp" -> CustomLifeProfileCodec.flag(true);
            case "trivia_bot.trial_percent", "secret_tasks.trial_percent" -> whole(CustomLife.DEFAULT_TRIAL_PERCENT);
            case "earned_abilities.equip_cap" -> whole(0);
            case "earned_abilities.dark_red_repeat_percent" -> whole(CustomLife.DEFAULT_DARK_RED_REPEAT_PERCENT);
            case "callback.turn_off_percent" -> whole(CustomLife.DEFAULT_TURN_OFF_PERCENT);
            case "soulmate_bond.assign_seconds" -> whole(CustomLife.DEFAULT_ASSIGN_SECONDS);
            case "boogeyman.activation_mode" -> CustomLifeProfileCodec.text("executor_choice");
            case "boogeyman.choice" -> CustomLifeProfileCodec.text(CustomLifeObjectives.BOOGEYMAN);
            case "random_events.chance_percent" -> whole(CustomLifeRandomEvents.DEFAULT_CHANCE_PERCENT);
            case "random_events.interval_minutes" -> whole(CustomLifeRandomEvents.DEFAULT_INTERVAL_MINUTES);
            case "random_events.duration_minutes" -> whole(CustomLifeRandomEvents.DEFAULT_DURATION_MINUTES);
            default -> twist.equals(CustomLifeRandomEvents.ID) ? CustomLifeProfileCodec.flag(true) : "";
        };
    }

    /** The config of another season says nothing about Custom Life's. */
    private static String startingLives() {
        if (!(LifeSeries.currentSeason instanceof CustomLife)) return "";
        return whole(LifeSeries.seasonConfig.DEFAULT_LIVES.get());
    }

    private static String whole(int value) {
        return CustomLifeProfileCodec.whole(Integer.toString(value));
    }
}
