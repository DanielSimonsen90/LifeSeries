package net.mat0u5.lifeseries.events;

import net.mat0u5.lifeseries.LifeSeries;
import net.mat0u5.lifeseries.config.CustomLifeProfileConfig;
import net.mat0u5.lifeseries.seasons.season.Seasons;
import net.mat0u5.lifeseries.seasons.twist.*;
import net.mat0u5.lifeseries.utils.other.TaskScheduler;
import net.mat0u5.lifeseries.utils.world.WorldTickRate;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.storage.LevelResource;

import java.nio.file.Files;
import java.util.Map;

final class CustomLifeRuntimeProbe {
    static void start(MinecraftServer server) {
        TaskScheduler.schedulePriorityTask(2, () -> {
            try {
                check(LifeSeries.getSeason() == Seasons.CUSTOM_LIFE, "Custom Life selected");
                var session = LifeSeries.currentSession;
                var runtime = session.getTwistRuntime();
                var profiles = CustomLifeProfileConfig.profiles(server);
                if (session.statusPaused()) {
                    check(runtime.manager().activeIds().size() == 2, "both bindings recovered");
                    check(LifeSeries.livesManager.getScoreLives("ProbeOffline") == 4, "score restored");
                    check(WorldTickRate.current() == 20, "rate restored while paused");
                    session.sessionPause();
                    check(WorldTickRate.current() < 20, "curve resumes");
                    session.sessionEnd();
                    check(runtime.manager().activeIds().isEmpty() && WorldTickRate.current() == 20, "stop cleans bindings");
                    System.out.println("CUSTOM_LIFE_RESTART_PASS");
                } else {
                    var revision = profiles.read().map(CustomLifeProfileStore.SavedProfile::revision).orElse(0L);
                    var desired = new CustomLifeProfile(1, "test",
                            new TwistSelection(Map.of("count_based_lives", TwistOwnership.PERSISTENT,
                                    "time_dilation", TwistOwnership.ROTATING)),
                            new CustomLifeProfile.Rotation(true, 1),
                            Map.of("count_based_lives", Map.of("default_lives", new CustomLifeProfile.WholeNumber(4))));
                    CustomLifeProfileConfig.stagedProfile(server).save(new CustomLifeProfileStore.SavedProfile(1, desired));
                    server.getCommands().performPrefixedCommand(server.createCommandSourceStack(),
                            "custom-life profile apply " + revision);
                    check(profiles.read().orElseThrow().profile().equals(desired), "profile command saved");
                    LifeSeries.seasonConfig.SESSION_START_COUNTDOWN.set(false);
                    check(session.sessionStart(), "mixed session starts");
                    check(runtime.manager().activeIds().size() == 2 && WorldTickRate.current() == 10, "both bindings activated");
                    check(LifeSeries.currentSeason.getDefaultLives() == 4, "starting lives from profile");
                    LifeSeries.livesManager.setScore("ProbeOffline", 4);
                    session.sessionPause();
                    check(WorldTickRate.current() == 20, "pause restores prior rate");
                    session.sessionPause();
                    var oldDilationState = runtime.checkpoint().state().get("time_dilation");
                    var migrated = new CustomLifeProfile(1, "test",
                            new TwistSelection(Map.of("count_based_lives", TwistOwnership.PERSISTENT,
                                    "time_dilation", TwistOwnership.PERSISTENT)),
                            new CustomLifeProfile.Rotation(false, 0), desired.settings());
                    CustomLifeProfileConfig.stagedProfile(server).save(new CustomLifeProfileStore.SavedProfile(1, migrated));
                    server.getCommands().performPrefixedCommand(server.createCommandSourceStack(),
                            "custom-life profile apply " + (revision + 1));
                    check(runtime.checkpoint().ownership().get("time_dilation") == TwistOwnership.PERSISTENT,
                            "live edit migrated ownership");
                    check(oldDilationState.equals(runtime.checkpoint().state().get("time_dilation")), "activation curve retained");
                    System.out.println("CUSTOM_LIFE_FIRST_START_PASS");
                }
            } catch (Throwable failure) {
                System.out.println("CUSTOM_LIFE_PROBE_FAILED");
                failure.printStackTrace();
            } finally {
                server.halt(false);
            }
        });
    }

    private static void check(boolean passed, String label) {
        if (!passed) throw new AssertionError(label);
    }
}
