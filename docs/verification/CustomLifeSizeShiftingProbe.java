package net.mat0u5.lifeseries.seasons.season.customlife;

import com.mojang.authlib.GameProfile;
import net.mat0u5.lifeseries.LifeSeries;
import net.mat0u5.lifeseries.config.CustomLifeProfileConfig;
import net.mat0u5.lifeseries.seasons.season.wildlife.wildcards.wildcard.SizeShifting;
import net.mat0u5.lifeseries.seasons.twist.CustomLifeProfile;
import net.mat0u5.lifeseries.seasons.twist.CustomLifeProfileStore;
import net.mat0u5.lifeseries.seasons.twist.TwistOwnership;
import net.mat0u5.lifeseries.seasons.twist.TwistSelection;
import net.mat0u5.lifeseries.utils.other.TaskScheduler;
import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ClientInformation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Input;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.level.block.Blocks;

import java.util.Map;
import java.util.Set;
import java.util.UUID;

public final class CustomLifeSizeShiftingProbe {
    public static void start(MinecraftServer server) {
        TaskScheduler.schedulePriorityTask(2, () -> {
            try {
                verify(server);
                System.out.println("CUSTOM_LIFE_SIZE_SHIFTING_PASS");
            } catch (Throwable failure) {
                System.out.println("CUSTOM_LIFE_SIZE_SHIFTING_FAILED");
                failure.printStackTrace();
            } finally {
                server.halt(false);
            }
        });
    }

    private static void verify(MinecraftServer server) throws Exception {
        var profiles = CustomLifeProfileConfig.profiles(server);
        long revision = profiles.read().map(CustomLifeProfileStore.SavedProfile::revision).orElse(0L);
        var profile = new CustomLifeProfile(1, "size-probe",
                new TwistSelection(Map.of("count_based_lives", TwistOwnership.PERSISTENT,
                        "size_shifting", TwistOwnership.ROTATING)), new CustomLifeProfile.Rotation(true, 1), Map.of());
        CustomLifeProfileConfig.stagedProfile(server).save(new CustomLifeProfileStore.SavedProfile(1, profile));
        server.getCommands().performPrefixedCommand(server.createCommandSourceStack(), "custom-life profile apply " + revision);
        check(profiles.read().orElseThrow().profile().equals(profile), "profile applied");

        LifeSeries.seasonConfig.SESSION_START_COUNTDOWN.set(false);
        var session = LifeSeries.currentSession;
        check(session.sessionStart(), "Size Shifting starts in a rotation without Time Dilation");
        check(session.getTwistRuntime().manager().activeIds().equals(Set.of("count_based_lives", "size_shifting")),
                "rotating size modifier is active");
        var season = (CustomLife) LifeSeries.currentSeason;
        var player = new ServerPlayer(server, server.overworld(), new GameProfile(UUID.randomUUID(), "SizeProbe"),
                ClientInformation.createDefault());
        var attribute = player.getAttribute(Attributes.SCALE);
        attribute.setBaseValue(1.2);
        season.sizeShifting.resize(player, -0.2);
        close(attribute.getValue(), 1, "shrinking applies the requested scale");
        season.sizeShifting.resize(player, -10);
        close(attribute.getValue(), 0.25, "shrinking respects the preset minimum");

        CustomLifeSizeShifting.clear(player);
        close(attribute.getValue(), 1.2, "cleaning up keeps the player's original scale");
        session.getTwistRuntime().reload();
        season.sizeShifting.reattach(player);
        close(attribute.getValue(), 0.25, "reload reattaches the recorded scale");
        CustomLifeSizeShifting.clear(player);
        verifyStepClearance(server, player);
        session.sessionEnd();
        check(season.sizeShifting == null, "session end releases the binding");
    }

    private static void verifyStepClearance(MinecraftServer server, ServerPlayer player) {
        var level = server.overworld();
        var step = new BlockPos(1, 200, 0);
        player.setPos(0.5, 200, 0.5);
        check(SizeShifting.canGrow(player, 1, 1.01), "open space allows growth");

        level.setBlockAndUpdate(step, Blocks.STONE.defaultBlockState());
        check(SizeShifting.canGrow(player, 1, 1.01), "standing next to a step allows growth");

        player.setLastClientInput(new Input(true, false, false, false, true, false, false));
        check(!SizeShifting.canGrow(player, 1, 1.01), "walking into a step blocks growth");

        level.setBlockAndUpdate(step, Blocks.STONE_SLAB.defaultBlockState());
        check(SizeShifting.canGrow(player, 1, 1.01), "walking into a slab allows growth");

        level.setBlockAndUpdate(step, Blocks.AIR.defaultBlockState());
        player.setLastClientInput(Input.EMPTY);
    }

    private static void close(double actual, double expected, String label) {
        check(Math.abs(actual - expected) < 0.00001, label + " (was " + actual + ")");
    }

    private static void check(boolean passed, String label) {
        if (!passed) throw new AssertionError(label);
    }
}
