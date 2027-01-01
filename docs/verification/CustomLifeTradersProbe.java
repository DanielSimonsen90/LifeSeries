package net.mat0u5.lifeseries.events;

import net.mat0u5.lifeseries.LifeSeries;
import net.mat0u5.lifeseries.config.CustomLifeProfileConfig;
import net.mat0u5.lifeseries.seasons.season.customlife.CustomLife;
import net.mat0u5.lifeseries.seasons.twist.CustomLifeProfile;
import net.mat0u5.lifeseries.seasons.twist.CustomLifeProfileStore;
import net.mat0u5.lifeseries.seasons.twist.TwistOwnership;
import net.mat0u5.lifeseries.seasons.twist.TwistSelection;
import net.mat0u5.lifeseries.utils.other.TaskScheduler;
import net.minecraft.server.MinecraftServer;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.EntityTypes;
import net.mat0u5.matlib.utils.world.LevelUtils;

import java.util.Map;
import java.util.Set;

final class CustomLifeTradersProbe {
    static void start(MinecraftServer server) {
        command(server, "forceload add 0 0");
        after(server, 30, () -> {
            var season = (CustomLife) LifeSeries.currentSeason;
            var session = LifeSeries.currentSession;
            var runtime = session.getTwistRuntime();
            var profiles = CustomLifeProfileConfig.profiles(server);
            long revision = profiles.read().map(CustomLifeProfileStore.SavedProfile::revision).orElse(0L);
            stage(server, revision, TwistOwnership.ROTATING);
            LifeSeries.seasonConfig.SESSION_START_COUNTDOWN.set(false);
            check(session.sessionStart(), "mixed rotation starts");
            check(runtime.manager().activeIds().equals(Set.of("count_based_lives", "time_dilation", "simple_traders")),
                    "both eligible twists activate");
            check(season.hasSimpleTraders(), "trader binding overrides the vanilla spawner");
            String before = runtime.checkpoint().state().get("simple_traders");
            String owner = before.split(":")[0];
            String tag = "lifeseries.custom_traders." + owner;
            var level = server.overworld();
            var ownedTrader = LevelUtils.spawnEntity(EntityTypes.WANDERING_TRADER, level, new BlockPos(0, 70, 0));
            var ownedLlama = LevelUtils.spawnEntity(EntityTypes.TRADER_LLAMA, level, new BlockPos(0, 70, 1));
            var presetTrader = LevelUtils.spawnEntity(EntityTypes.WANDERING_TRADER, level, new BlockPos(0, 70, 2));
            check(ownedTrader != null && ownedLlama != null && presetTrader != null, "probe traders created");
            ownedTrader.addTag(tag);
            ownedLlama.addTag(tag);
            presetTrader.addTag("SimpleLifeTrader");
            stage(server, revision + 1, TwistOwnership.PERSISTENT);
            check(runtime.checkpoint().state().get("simple_traders").equals(before),
                    "live ownership migration preserves generation and cooldown");
            session.sessionPause();
            after(server, 4, () -> {
                check(runtime.checkpoint().state().get("simple_traders").equals(before), "pause freezes cooldown");
                check(!ownedTrader.isRemoved() && !ownedLlama.isRemoved(), "ownership migration and pause preserve the entities");
                stage(server, revision + 2, TwistOwnership.DISABLED);
                check(!season.hasSimpleTraders(), "vanilla spawner override is released");
                after(server, 6, () -> {
                    check(ownedTrader.isRemoved() && ownedLlama.isRemoved(), "inactive binding removes only its own entities");
                    check(!presetTrader.isRemoved(), "preset entity survives");
                    session.sessionEnd();
                    System.out.println("CUSTOM_LIFE_TRADERS_PASS");
                    server.halt(false);
                });
            });
        });
    }

    private static void stage(MinecraftServer server, long revision, TwistOwnership traders) throws Exception {
        var profile = new CustomLifeProfile(1, "trader-probe",
                new TwistSelection(Map.of("count_based_lives", TwistOwnership.PERSISTENT,
                        "time_dilation", TwistOwnership.ROTATING, "simple_traders", traders)),
                new CustomLifeProfile.Rotation(true, 2), Map.of());
        CustomLifeProfileConfig.stagedProfile(server).save(new CustomLifeProfileStore.SavedProfile(1, profile));
        command(server, "custom-life profile apply " + revision);
        check(CustomLifeProfileConfig.profiles(server).read().orElseThrow().profile().equals(profile), "profile applied");
    }

    private static void command(MinecraftServer server, String command) {
        server.getCommands().performPrefixedCommand(server.createCommandSourceStack(), command);
    }

    private static void check(boolean passed, String label) {
        if (!passed) throw new AssertionError(label);
    }

    private static void after(MinecraftServer server, int ticks, Checked task) {
        TaskScheduler.schedulePriorityTask(ticks, () -> {
            try {
                task.run();
            } catch (Throwable failure) {
                System.out.println("CUSTOM_LIFE_TRADERS_FAILED");
                failure.printStackTrace();
                server.halt(false);
            }
        });
    }

    private interface Checked {
        void run() throws Exception;
    }
}
