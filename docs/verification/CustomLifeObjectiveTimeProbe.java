package net.mat0u5.lifeseries.events;

import net.mat0u5.lifeseries.LifeSeries;
import net.mat0u5.lifeseries.config.CustomLifeProfileConfig;
import net.mat0u5.lifeseries.seasons.boogeyman.Boogeyman;
import net.mat0u5.lifeseries.seasons.season.limitedlife.LimitedLifeBoogeymanManager;
import net.mat0u5.lifeseries.seasons.season.limitedlife.LimitedLifeSecretSociety;
import net.mat0u5.lifeseries.seasons.season.Seasons;
import net.mat0u5.lifeseries.seasons.season.limitedlife.LimitedLifeLivesManager;
import net.mat0u5.lifeseries.seasons.util.SeasonChanger;
import net.mat0u5.lifeseries.seasons.twist.*;
import net.mat0u5.lifeseries.utils.other.TaskScheduler;
import net.mat0u5.matlib.utils.other.Time;
import net.minecraft.server.MinecraftServer;

import java.util.Map;
import java.util.Set;
import java.util.UUID;

final class CustomLifeObjectiveTimeProbe {
    static void start(MinecraftServer server) {
        TaskScheduler.schedulePriorityTask(2, () -> run(server, () -> {
            check(LifeSeries.getSeason() == Seasons.CUSTOM_LIFE, "Custom Life selected");
            var profiles = CustomLifeProfileConfig.profiles(server);
            var session = LifeSeries.currentSession;
            var saved = profiles.read();
            if (session.statusPaused() && saved.orElseThrow().profile().id().equals("time-probe")) {
                check(session.getTwistRuntime().manager().activeIds().equals(Set.of("time_based_lives", "boogeyman", "secret_society")),
                        "time provider recovered separately");
                check(LifeSeries.livesManager.getScoreLives("ProbeOffline") == 119, "time score recovered");
                check(LifeSeries.currentSeason.getDefaultLives() == 120, "starting seconds recovered");
                session.sessionPause();
                check(session.statusStarted(), "executor resumes recovered session");
                session.queuePause(session.getPassedTime(), Time.ticks(30));
                TaskScheduler.schedulePriorityTask(3, () -> run(server, () -> {
                    check(session.statusPaused(), "queued pause starts");
                    TaskScheduler.schedulePriorityTask(32, () -> run(server, () -> {
                        check(session.statusStarted(), "queued pause resumes automatically");
                        int green = LimitedLifeLivesManager.DEFAULT_TIME.get();
                        LifeSeries.livesManager.setScore("ProbeTimeCurse", green + 1);
                        LifeSeries.currentSeason.boogeymanManager.boogeymen.add(
                                new Boogeyman(UUID.randomUUID(), "ProbeTimeCurse"));
                        session.sessionEnd();
                        check(LifeSeries.livesManager.getScoreLives("ProbeTimeCurse") == green,
                                "offline Boogeyman punishment drops time to next color");
                        verifyLimitedLife();
                        System.out.println("CUSTOM_LIFE_TIME_RECOVERED");
                        server.halt(false);
                    }));
                }));
            } else if (session.statusPaused()) {
                check(LifeSeries.currentSeason.secretSociety.societyStarted, "selected Society state recovered");
                check(session.getTwistRuntime().manager().isActive("secret_society"), "selected objective recovered");
                check(LifeSeries.livesManager.getScoreLives("ProbeOffline") == 4, "count score recovered");
                SeasonChanger.reloadConfig();
                check(LifeSeries.currentSeason.secretSociety.societyStarted, "selected Society state survives reload");
                check(LifeSeries.seasonConfig.SECRET_SOCIETY.get(), "Society stays enabled after reload");
                session.sessionEnd();
                stage(server, saved.orElseThrow().revision(), new CustomLifeProfile(1, "time-probe",
                        new TwistSelection(Map.of("time_based_lives", TwistOwnership.PERSISTENT,
                                "boogeyman", TwistOwnership.PERSISTENT, "secret_society", TwistOwnership.PERSISTENT)),
                        new CustomLifeProfile.Rotation(false, 0), Map.of("time_based_lives", Map.of(
                                "time_default", new CustomLifeProfile.WholeNumber(120),
                                "tick_offline_players", new CustomLifeProfile.Flag(true)),
                                "boogeyman", Map.of("activation_mode", new CustomLifeProfile.Text("combined")))));
                LifeSeries.seasonConfig.SESSION_START_COUNTDOWN.set(false);
                check(session.sessionStart(), "time session starts");
                check(LifeSeries.currentSeason.boogeymanManager instanceof LimitedLifeBoogeymanManager,
                        "time Boogeyman rules selected");
                check(LifeSeries.currentSeason.secretSociety instanceof LimitedLifeSecretSociety,
                        "time Society rules selected");
                check(LifeSeries.livesManager.getScoreLives("ProbeOffline") == null, "count scores not reused as seconds");
                LifeSeries.livesManager.setScore("ProbeOffline", 120);
                TaskScheduler.schedulePriorityTask(3, () -> run(server, () -> {
                    check(LifeSeries.livesManager.getScoreLives("ProbeOffline") == 119, "offline timer deducts one second");
                    session.sessionPause();
                    var checkpoint = session.getTwistRuntime().checkpoint();
                    TaskScheduler.schedulePriorityTask(3, () -> run(server, () -> {
                        check(session.getTwistRuntime().checkpoint().equals(checkpoint), "paused timer keeps cadence");
                        System.out.println("CUSTOM_LIFE_TIME_STARTED");
                        server.halt(false);
                    }));
                }));
            } else {
                stage(server, saved.map(CustomLifeProfileStore.SavedProfile::revision).orElse(0L),
                        new CustomLifeProfile(1, "objectives-probe", new TwistSelection(Map.of(
                                "count_based_lives", TwistOwnership.PERSISTENT,
                                "boogeyman", TwistOwnership.PERSISTENT,
                                "secret_society", TwistOwnership.PERSISTENT)),
                                new CustomLifeProfile.Rotation(false, 0), Map.of()));
                LifeSeries.seasonConfig.SESSION_START_COUNTDOWN.set(false);
                LifeSeries.seasonConfig.SECRET_SOCIETY_START_TIME.set(0.0);
                check(session.sessionStart(), "count session starts");
                check(session.getTwistRuntime().manager().activeIds().equals(Set.of("count_based_lives")),
                        "executor choice does not preactivate either objective");
                command(server, "custom-life objective secret_society");
                check(session.getTwistRuntime().manager().activeIds().equals(Set.of("count_based_lives", "secret_society")),
                        "executor can activate only the chosen objective");
                LifeSeries.livesManager.setScore("ProbeOffline", 4);
                TaskScheduler.schedulePriorityTask(3, () -> run(server, () -> {
                    check(LifeSeries.currentSeason.secretSociety.societyStarted, "Society fires on the session clock");
                    System.out.println("CUSTOM_LIFE_OBJECTIVES_STARTED");
                    server.halt(false);
                }));
            }
        }));
    }

    private static void verifyLimitedLife() {
        SeasonChanger.initializeSeason(Seasons.LIMITED_LIFE);
        var presetLives = (LimitedLifeLivesManager) LifeSeries.livesManager;
        check(presetLives.getScoreLives("ProbeTimeCurse") == null, "time punishment left preset scoreboard alone");
        check(presetLives.getScoreLives("ProbeOffline") == 4, "preset keeps its existing scoreboard");
        presetLives.setScore("PresetOffline", 7201);
        check(presetLives.chargeSecond() && !presetLives.chargeSecond(), "Limited Life keeps its tick cadence");
        presetLives.chargeOfflinePlayers();
        check(presetLives.getScoreLives("PresetOffline") == 7200, "Limited Life charges its own offline score");
        System.out.println("CUSTOM_LIFE_LIMITED_LIFE_PRESET_PASS");
    }

    private static void stage(MinecraftServer server, long revision, CustomLifeProfile profile) throws Exception {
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

    private static void run(MinecraftServer server, Checked task) {
        try {
            task.run();
        } catch (Throwable failure) {
            System.out.println("CUSTOM_LIFE_OBJECTIVE_TIME_FAILED");
            failure.printStackTrace();
            server.halt(false);
        }
    }

    private interface Checked { void run() throws Exception; }
}
