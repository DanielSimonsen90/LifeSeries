package net.mat0u5.lifeseries.seasons.season.customlife;

import net.mat0u5.lifeseries.LifeSeries;
import net.mat0u5.lifeseries.config.CustomLifeProfileConfig;
import net.mat0u5.lifeseries.config.SeasonConfig;
import net.mat0u5.lifeseries.seasons.season.Season;
import net.mat0u5.lifeseries.seasons.season.Seasons;
import net.mat0u5.lifeseries.seasons.session.Session;
import net.mat0u5.lifeseries.seasons.twist.CustomLifeProfile;
import net.mat0u5.lifeseries.seasons.twist.CustomLifeRotationController;
import net.mat0u5.lifeseries.seasons.twist.TwistOwnership;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;

import java.io.IOException;
import java.util.Map;
import java.util.Random;

import static net.mat0u5.matlib.MatLib.server;

public final class CustomLife extends Season {
    public static final String COUNT_LIVES = "count_based_lives";
    public static final String TIME_DILATION = "time_dilation";
    private static final long DEFAULT_ROTATION_TICKS = 5 * 60 * 20L;

    private Session owner;
    private CustomLifeRotationController rotation;
    private CustomLifeProfile profile;

    @Override public Seasons getSeason() { return Seasons.CUSTOM_LIFE; }

    @Override public SeasonConfig createConfig() {
        return new SeasonConfig(Seasons.CUSTOM_LIFE) {};
    }

    private CustomLifeProfile readProfile(MinecraftServer server) throws IOException {
        var saved = CustomLifeProfileConfig.profiles(server).read().orElseThrow(
                () -> new IllegalStateException("Save a Custom Life profile before starting the session"));
        validateBindings(saved.profile());
        return saved.profile();
    }

    private static void validateBindings(CustomLifeProfile candidate) {
        if (candidate.rotation().enabled()
                && candidate.selection().ownership().get(TIME_DILATION) != TwistOwnership.ROTATING) {
            throw new IllegalArgumentException("Enabled rotation requires Time Dilation to be eligible");
        }
        if (candidate.selection().ownership().get(COUNT_LIVES) != TwistOwnership.PERSISTENT) {
            throw new IllegalArgumentException("Custom Life currently requires persistent Count-Based Lives");
        }
        candidate.selection().ownership().forEach((id, mode) -> {
            if (mode != TwistOwnership.DISABLED && !COUNT_LIVES.equals(id) && !TIME_DILATION.equals(id)) {
                throw new IllegalArgumentException("No Custom Life runtime binding for " + id);
            }
        });
    }

    public void prepareRuntime(Session session) {
        if (owner == session) return;
        var runtime = session.getTwistRuntime();
        runtime.register(CustomLifeProfileConfig.definition(COUNT_LIVES), livesManager::newCountLivesBinding);
        runtime.register(CustomLifeProfileConfig.definition(TIME_DILATION), CustomLifeTimeDilation::new);
        owner = session;
        rotation = new CustomLifeRotationController(runtime, new Random(), DEFAULT_ROTATION_TICKS);
    }

    @Override
    public boolean sessionStart() {
        try {
            if (livesManager.LIVES_SYSTEM_DISABLED.get()) {
                throw new IllegalStateException("Enable the lives system before starting Custom Life");
            }
            profile = readProfile(server);
            prepareRuntime(LifeSeries.currentSession);
            return super.sessionStart();
        } catch (IOException | RuntimeException failure) {
            server.createCommandSourceStack().sendFailure(Component.literal("Custom Life: " + failure.getMessage()));
            return false;
        }
    }

    @Override
    public void addSessionActions() {
        // Composition-controlled mechanics own their session actions.
    }

    @Override
    public Integer getDefaultLives() {
        CustomLifeProfile desired = profile;
        if (desired == null) {
            if (server == null) return null;
            try {
                desired = readProfile(server);
            } catch (IOException | RuntimeException unavailable) {
                return null;
            }
        }
        if (desired.settings().getOrDefault(COUNT_LIVES, Map.of())
                .get("default_lives") instanceof CustomLifeProfile.WholeNumber value) {
            return Math.toIntExact(value.value());
        }
        return LifeSeries.seasonConfig.DEFAULT_LIVES.get();
    }

    public void startComposition() {
        rotation.apply(profile);
    }

    public CustomLifeProfile prepareRecovery(MinecraftServer server, Session session) throws IOException {
        var saved = readProfile(server);
        prepareRuntime(session);
        return saved;
    }

    public void recoverComposition(CustomLifeProfile saved) {
        rotation.recover(saved);
        profile = saved;
    }

    public void tickComposition() {
        if (rotation != null) rotation.tick();
    }

    public Runnable applyLive(CustomLifeProfile candidate) {
        validateBindings(candidate);
        if (LifeSeries.currentSession.isStarting()) {
            throw new IllegalStateException("Profile edits must wait until the session countdown completes");
        }
        if (!LifeSeries.currentSession.statusStarted() && !LifeSeries.currentSession.statusPaused()) {
            return () -> {};
        }
        var previous = profile;
        Runnable rollback = rotation.apply(candidate);
        profile = candidate;
        return () -> {
            rollback.run();
            profile = previous;
        };
    }

    @Override
    public void sessionEnd() {
        profile = null;
        if (owner != null) {
            rotation = new CustomLifeRotationController(owner.getTwistRuntime(), new Random(), DEFAULT_ROTATION_TICKS);
        }
        super.sessionEnd();
    }
}
