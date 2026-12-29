package net.mat0u5.lifeseries.config;

import net.mat0u5.lifeseries.LifeSeries;
import net.mat0u5.lifeseries.seasons.twist.CustomLifeProfile.Flag;
import net.mat0u5.lifeseries.seasons.twist.CustomLifeProfile.SettingRule;
import net.mat0u5.lifeseries.seasons.twist.CustomLifeProfile.WholeNumber;
import net.mat0u5.lifeseries.seasons.twist.CustomLifeProfile.Text;
import net.mat0u5.lifeseries.seasons.twist.CustomLifeProfileStore;
import net.mat0u5.lifeseries.seasons.twist.CustomLifeProfiles;
import net.mat0u5.lifeseries.seasons.twist.TwistDefinition;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.storage.LevelResource;

import java.io.IOException;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

/** Binds desired profile configuration to the currently open world. */
public final class CustomLifeProfileConfig {
    private static MinecraftServer owner;
    private static CustomLifeProfileStore store;
    private static CustomLifeProfiles profiles;
    private static final Map<String, TwistDefinition> DEFINITIONS = Map.of(
            "count_based_lives", new TwistDefinition("count_based_lives", Set.of(), Set.of("time_based_lives")),
            "time_based_lives", new TwistDefinition("time_based_lives", Set.of(), Set.of("count_based_lives")),
            "size_shifting", new TwistDefinition("size_shifting", Set.of(), Set.of()),
            "simple_traders", new TwistDefinition("simple_traders", Set.of(), Set.of()),
            "time_dilation", new TwistDefinition("time_dilation", Set.of(), Set.of()),
            "boogeyman", new TwistDefinition("boogeyman", Set.of(), Set.of()),
            "secret_tasks", new TwistDefinition("secret_tasks", Set.of(), Set.of()),
            "secret_society", new TwistDefinition("secret_society", Set.of(), Set.of()));
    private static final Map<String, Map<String, SettingRule>> SETTINGS = Map.of(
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
            "boogeyman", Map.of(
                    "activation_mode", textChoice("exclusive", "combined", "executor_choice"),
                    "choice", textChoice("boogeyman", "secret_society")));

    private static SettingRule textChoice(String... choices) {
        var allowed = Set.of(choices);
        return new SettingRule(Text.class, value -> allowed.contains(((Text) value).value()),
                String.join(", ", choices));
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
