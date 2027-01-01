package net.mat0u5.lifeseries.config;

import net.mat0u5.lifeseries.LifeSeries;
import net.mat0u5.lifeseries.seasons.twist.CustomLifeProfile.Flag;
import net.mat0u5.lifeseries.seasons.twist.CustomLifeProfile.SettingRule;
import net.mat0u5.lifeseries.seasons.twist.CustomLifeProfile.WholeNumber;
import net.mat0u5.lifeseries.seasons.twist.CustomLifeProfile.Text;
import net.mat0u5.lifeseries.seasons.twist.CustomLifeProfileStore;
import net.mat0u5.lifeseries.seasons.twist.CustomLifeProfiles;
import net.mat0u5.lifeseries.seasons.twist.TwistDefinition;
import net.mat0u5.lifeseries.seasons.twist.TwistIds;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.storage.LevelResource;

import java.io.IOException;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

/** Binds desired profile configuration to the currently open world. */
public final class CustomLifeProfileConfig {
    private static MinecraftServer owner;
    private static CustomLifeProfileStore store;
    private static CustomLifeProfiles profiles;
    private static final Map<String, TwistDefinition> DEFINITIONS = Map.ofEntries(
            Map.entry("count_based_lives", new TwistDefinition("count_based_lives", Set.of(), Set.of("time_based_lives"))),
            Map.entry("time_based_lives", new TwistDefinition("time_based_lives", Set.of(), Set.of("count_based_lives"))),
            Map.entry("earned_abilities", new TwistDefinition("earned_abilities", Set.of(), Set.of())),
            Map.entry("in_between", new TwistDefinition("in_between", Set.of("earned_abilities"), Set.of())),
            Map.entry("superpowers", new TwistDefinition("superpowers", Set.of(), Set.of())),
            Map.entry("size_shifting", new TwistDefinition("size_shifting", Set.of(), Set.of())),
            Map.entry("final_life_progression", new TwistDefinition(
                    "final_life_progression", Set.of("count_based_lives"), Set.of("time_based_lives"))),
            Map.entry("nice_naughty_voting", new TwistDefinition("nice_naughty_voting", Set.of(), Set.of())),
            Map.entry("mob_swap", new TwistDefinition("mob_swap", Set.of(), Set.of())),
            Map.entry("hunger", new TwistDefinition("hunger", Set.of(), Set.of())),
            Map.entry("winter_progression", new TwistDefinition("winter_progression", Set.of(), Set.of())),
            Map.entry("red_winter", new TwistDefinition("red_winter", Set.of("winter_progression"), Set.of())),
            Map.entry("soulmate_bond", new TwistDefinition("soulmate_bond", Set.of(), Set.of())),
            Map.entry("callback", new TwistDefinition("callback", Set.of(), Set.of())),
            Map.entry("snails", new TwistDefinition("snails", Set.of(), Set.of())),
            Map.entry("sponsor_games", new TwistDefinition("sponsor_games", Set.of(), Set.of())),
            Map.entry("simple_traders", new TwistDefinition("simple_traders", Set.of(), Set.of())),
            Map.entry("time_dilation", new TwistDefinition("time_dilation", Set.of(), Set.of())),
            Map.entry("boogeyman", new TwistDefinition("boogeyman", Set.of(), Set.of())),
            Map.entry("secret_tasks", new TwistDefinition("secret_tasks", Set.of(), Set.of())),
            Map.entry("trivia_bot", new TwistDefinition("trivia_bot", Set.of(), Set.of())),
            Map.entry("secret_society", new TwistDefinition("secret_society", Set.of(), Set.of())),
            Map.entry("random_events", new TwistDefinition("random_events", Set.of(), Set.of())));
    private static final Map<String, Map<String, SettingRule>> SETTINGS = Map.of(
            "in_between", Map.of("end_credits", new SettingRule(Flag.class, value -> true, "boolean")),
            "trivia_bot", Map.of(
                    "scheduled", new SettingRule(Flag.class, value -> true, "boolean"),
                    "nighttime", new SettingRule(Flag.class, value -> true, "boolean"),
                    "in_between", new SettingRule(Flag.class, value -> true, "boolean"),
                    "trial_percent", wholeNumber(0, 100)),
            "secret_tasks", Map.of("trial_percent", wholeNumber(0, 100)),
            "earned_abilities", Map.of(
                    "equip_cap", wholeNumber(0, Integer.MAX_VALUE),
                    "dark_red_repeat_percent", wholeNumber(0, 100)),
            "count_based_lives", Map.of(
                    "default_lives", wholeNumber(1, Integer.MAX_VALUE),
                    "random_min_lives", wholeNumber(1, Integer.MAX_VALUE),
                    "random_max_lives", wholeNumber(1, Integer.MAX_VALUE)),
            "time_based_lives", Map.of(
                    "time_default", wholeNumber(1, Integer.MAX_VALUE),
                    "tick_offline_players", new SettingRule(Flag.class, value -> true, "boolean"),
                    "time_death", wholeNumber(-Integer.MAX_VALUE, 0),
                    "time_kill", wholeNumber(0, Integer.MAX_VALUE),
                    "time_death_boogeyman", wholeNumber(-Integer.MAX_VALUE, 0),
                    "time_kill_boogeyman", wholeNumber(0, Integer.MAX_VALUE)),
            "callback", Map.of("turn_off_percent", wholeNumber(1, 100)),
            "soulmate_bond", Map.of(
                    "assign_seconds", wholeNumber(0, Integer.MAX_VALUE),
                    "share_lives", new SettingRule(Flag.class, value -> true, "boolean"),
                    "allow_partner_pvp", new SettingRule(Flag.class, value -> true, "boolean")),
            "boogeyman", Map.of(
                    "activation_mode", textChoice("exclusive", "combined", "executor_choice"),
                    "choice", textChoice("boogeyman", "secret_society")),
            "random_events", randomEventRules());

    private static Map<String, SettingRule> randomEventRules() {
        var rules = new HashMap<String, SettingRule>();
        rules.put("chance_percent", wholeNumber(1, 100));
        rules.put("interval_minutes", wholeNumber(1, 1440));
        rules.put("duration_minutes", wholeNumber(1, 1440));
        TwistIds.RANDOM_EVENT_WILDCARDS.forEach(id -> rules.put("allow_" + id, new SettingRule(Flag.class, value -> true, "boolean")));
        return Map.copyOf(rules);
    }

    private static SettingRule textChoice(String... choices) {
        var allowed = Set.of(choices);
        return new SettingRule(
                Text.class,
                value -> allowed.contains(((Text) value).value()),
                String.join(", ", choices),
                List.of(choices));
    }

    private static SettingRule wholeNumber(int minimum, int maximum) {
        return new SettingRule(WholeNumber.class, value -> {
            long number = ((WholeNumber) value).value();
            return number >= minimum && number <= maximum;
        }, "integer from " + minimum + " to " + maximum);
    }

    private CustomLifeProfileConfig() {}

    public static void open(MinecraftServer server) {
        owner = Objects.requireNonNull(server);
        var path = server.getWorldPath(LevelResource.ROOT).resolve("lifeseries")
                .resolve("custom-life-profile.properties");
        store = new CustomLifeProfileStore(path);
        profiles = null;
        try {
            profiles(server);
        } catch (IOException failure) {
            LifeSeries.LOGGER.error("Could not read Custom Life profile from {}", path, failure);
        }
    }

    public static TwistDefinition definition(String id) {
        var definition = DEFINITIONS.get(id);
        if (definition == null) throw new IllegalArgumentException("Unknown profile twist: " + id);
        return definition;
    }

    public static Map<String, TwistDefinition> definitions() {
        return DEFINITIONS;
    }

    public static Map<String, Map<String, SettingRule>> settingRules() {
        return SETTINGS;
    }

    /** Access from the server thread. The caller owns validation and live application. */
    public static CustomLifeProfileStore store(MinecraftServer server) {
        if (store == null || owner != server) throw new IllegalStateException("No Custom Life profile store for this world");
        return store;
    }

    public static CustomLifeProfiles profiles(MinecraftServer server) throws IOException {
        var worldStore = store(server);
        if (profiles == null) profiles = new CustomLifeProfiles(worldStore, DEFINITIONS, SETTINGS);
        return profiles;
    }

    public static CustomLifeProfileStore stagedProfile(MinecraftServer server) {
        store(server);
        return new CustomLifeProfileStore(server.getWorldPath(LevelResource.ROOT).resolve("lifeseries")
                .resolve("custom-life-profile.staged.properties"));
    }

    public static void close(MinecraftServer server) {
        if (owner == server) {
            owner = null;
            store = null;
            profiles = null;
        }
    }
}
