package net.mat0u5.lifeseries.seasons.twist;

import java.util.List;
import java.util.Set;

/** The id of every twist a preset or a Custom Life profile can run. */
public final class TwistIds {
    public static final String COUNT_BASED_LIVES = "count_based_lives";
    public static final String TIME_BASED_LIVES = "time_based_lives";
    public static final String EARNED_ABILITIES = "earned_abilities";
    public static final String IN_BETWEEN = "in_between";
    public static final String SUPERPOWERS = "superpowers";
    public static final String SIZE_SHIFTING = "size_shifting";
    public static final String FINAL_LIFE_PROGRESSION = "final_life_progression";
    public static final String NICE_NAUGHTY_VOTING = "nice_naughty_voting";
    public static final String MOB_SWAP = "mob_swap";
    public static final String HUNGER = "hunger";
    public static final String WINTER_PROGRESSION = "winter_progression";
    public static final String RED_WINTER = "red_winter";
    public static final String SOULMATE_BOND = "soulmate_bond";
    public static final String CALLBACK = "callback";
    public static final String SNAILS = "snails";
    public static final String SPONSOR_GAMES = "sponsor_games";
    public static final String SIMPLE_TRADERS = "simple_traders";
    public static final String TIME_DILATION = "time_dilation";
    public static final String BOOGEYMAN = "boogeyman";
    public static final String SECRET_TASKS = "secret_tasks";
    public static final String TRIVIA_BOT = "trivia_bot";
    public static final String SECRET_SOCIETY = "secret_society";
    public static final String RANDOM_EVENTS = "random_events";

    /** The wildcards a random event can run. Callback is left out, since it only drives the rotation. */
    public static final List<String> RANDOM_EVENT_WILDCARDS = List.of(
            HUNGER,
            SIZE_SHIFTING,
            TIME_DILATION,
            MOB_SWAP,
            SNAILS,
            TRIVIA_BOT,
            SUPERPOWERS,
            SPONSOR_GAMES);

    /** The twists that {@code /wildcard} covers. */
    public static final Set<String> WILDCARDS = Set.of(
            SIZE_SHIFTING,
            HUNGER,
            SNAILS,
            TIME_DILATION,
            TRIVIA_BOT,
            MOB_SWAP,
            SUPERPOWERS,
            CALLBACK,
            SPONSOR_GAMES);

    private TwistIds() {}
}
