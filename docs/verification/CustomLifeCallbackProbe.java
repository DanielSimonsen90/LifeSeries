package net.mat0u5.lifeseries.events;

import net.mat0u5.lifeseries.LifeSeries;
import net.mat0u5.lifeseries.config.CustomLifeProfileConfig;
import net.mat0u5.lifeseries.seasons.season.customlife.CustomLife;
import net.mat0u5.lifeseries.seasons.twist.CustomLifeProfile;
import net.mat0u5.lifeseries.seasons.twist.CustomLifeProfileStore;
import net.mat0u5.lifeseries.seasons.twist.TwistOwnership;
import net.mat0u5.lifeseries.seasons.twist.TwistSelection;
import net.mat0u5.lifeseries.utils.other.TaskScheduler;
import net.mat0u5.matlib.utils.other.Time;
import net.minecraft.server.MinecraftServer;

import java.util.Map;
import java.util.Set;

final class CustomLifeCallbackProbe {
    static void start(MinecraftServer server) {
        TaskScheduler.schedulePriorityTask(2, () -> {
            try {
                verify(server);
                System.out.println("CUSTOM_LIFE_CALLBACK_PASS");
            } catch (Throwable failure) {
                System.out.println("CUSTOM_LIFE_CALLBACK_FAILED");
                failure.printStackTrace();
            } finally {
                server.halt(false);
            }
        });
    }

    private static void verify(MinecraftServer server) throws Exception {
        var profiles = CustomLifeProfileConfig.profiles(server);
        long revision = profiles.read().map(CustomLifeProfileStore.SavedProfile::revision).orElse(0L);
        var profile = new CustomLifeProfile(1, "callback-probe",
                new TwistSelection(Map.of("count_based_lives", TwistOwnership.PERSISTENT,
                        "callback", TwistOwnership.PERSISTENT, "size_shifting", TwistOwnership.ROTATING,
                        "time_dilation", TwistOwnership.ROTATING)), new CustomLifeProfile.Rotation(true, 2), Map.of());
        CustomLifeProfileConfig.stagedProfile(server).save(new CustomLifeProfileStore.SavedProfile(1, profile));
        server.getCommands().performPrefixedCommand(server.createCommandSourceStack(), "custom-life profile apply " + revision);
        check(profiles.read().orElseThrow().profile().equals(profile), "profile applied");

        LifeSeries.seasonConfig.SESSION_START_COUNTDOWN.set(false);
        var session = LifeSeries.currentSession;
        session.setSessionLength(Time.ticks(24000));
        check(session.sessionStart(), "Callback session starts");
        var runtime = session.getTwistRuntime();
        var custom = (CustomLife) LifeSeries.currentSeason;
        check(runtime.manager().activeIds().size() == 3, "Callback begins with one rotating mechanic");
        advanceTo(6000);
        custom.tickComposition();
        check(runtime.manager().activeIds().size() == 4, "Callback adds a second mechanic at its first cadence");
        advanceTo(12000);
        custom.tickComposition();
        check(runtime.manager().activeIds().size() == 4, "finale stays within the configured cap");
        advanceTo(18000);
        custom.tickComposition();
        check(runtime.manager().activeIds().equals(Set.of("count_based_lives", "callback")),
                "Callback cutoff releases only rotating mechanics");

        var checkpoint = runtime.checkpoint();
        net.mat0u5.lifeseries.seasons.twist.CustomLifeRotationController.requireCompatibleCheckpoint(
                custom.effectiveProfile(profile), checkpoint);
        runtime.reload();
        custom.tickComposition();
        check(runtime.manager().activeIds().equals(Set.of("count_based_lives", "callback")),
                "Callback stays finished after reload");
        session.sessionEnd();
    }

    private static void advanceTo(long tick) {
        var clock = LifeSeries.currentSession.getTwistRuntime().clock();
        while (clock.elapsedTicks() < tick) clock.tick();
    }

    private static void check(boolean passed, String label) {
        if (!passed) throw new AssertionError(label);
    }
}
