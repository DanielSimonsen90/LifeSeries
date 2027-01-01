package net.mat0u5.lifeseries.seasons.season.secretlife;

import com.mojang.authlib.GameProfile;
import net.mat0u5.lifeseries.LifeSeries;
import net.mat0u5.lifeseries.config.CustomLifeProfileConfig;
import net.mat0u5.lifeseries.seasons.twist.CustomLifeProfile;
import net.mat0u5.lifeseries.seasons.twist.CustomLifeProfileStore;
import net.mat0u5.lifeseries.seasons.twist.TwistOwnership;
import net.mat0u5.lifeseries.seasons.twist.TwistSelection;
import net.mat0u5.lifeseries.utils.other.TaskScheduler;
import net.minecraft.core.BlockPos;
import net.minecraft.network.Connection;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.network.protocol.game.ServerboundPlayerLoadedPacket;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ClientInformation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.CommonListenerCookie;
import net.minecraft.server.network.ServerGamePacketListenerImpl;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.phys.AABB;

import java.util.Map;
import java.util.Set;
import java.util.UUID;

public final class CustomSecretTasksProbe {
    public static void start(MinecraftServer server) {
        server.getCommands().performPrefixedCommand(server.createCommandSourceStack(), "forceload add 0 0");
        TaskScheduler.schedulePriorityTask(30, () -> {
            try {
                verify(server);
                System.out.println("CUSTOM_SECRET_TASKS_PASS");
            } catch (Throwable failure) {
                System.out.println("CUSTOM_SECRET_TASKS_FAILED");
                failure.printStackTrace();
            } finally {
                server.halt(false);
            }
        });
    }

    private static void verify(MinecraftServer server) throws Exception {
        SecretKeeper.successButtonPos = new BlockPos(0, 70, 0);
        SecretKeeper.rerollButtonPos = new BlockPos(1, 70, 0);
        SecretKeeper.failButtonPos = new BlockPos(2, 70, 0);
        SecretKeeper.itemSpawnerPos = new BlockPos(3, 70, 0);
        var profiles = CustomLifeProfileConfig.profiles(server);
        long revision = profiles.read().map(CustomLifeProfileStore.SavedProfile::revision).orElse(0L);
        var profile = new CustomLifeProfile(1, "secret-task-probe",
                new TwistSelection(Map.of("count_based_lives", TwistOwnership.PERSISTENT,
                        "secret_tasks", TwistOwnership.PERSISTENT,
                        "boogeyman", TwistOwnership.PERSISTENT,
                        "secret_society", TwistOwnership.PERSISTENT)),
                new CustomLifeProfile.Rotation(false, 0), Map.of());
        CustomLifeProfileConfig.stagedProfile(server).save(new CustomLifeProfileStore.SavedProfile(1, profile));
        server.getCommands().performPrefixedCommand(server.createCommandSourceStack(), "custom-life profile apply " + revision);
        check(profiles.read().orElseThrow().profile().equals(profile), "profile applied");

        LifeSeries.seasonConfig.SESSION_START_COUNTDOWN.set(false);
        var session = LifeSeries.currentSession;
        check(session.sessionStart(), "tasks session starts");
        check(session.getTwistRuntime().manager().activeIds().equals(Set.of("count_based_lives", "secret_tasks")),
                "Secret Tasks are independent of the pending objective choice");

        var profileId = new GameProfile(UUID.randomUUID(), "TaskProbe");
        var client = ClientInformation.createDefault();
        var player = new ServerPlayer(server, server.overworld(), profileId, client);
        var connection = new Connection(PacketFlow.SERVERBOUND);
        player.connection = new ServerGamePacketListenerImpl(server, connection, player,
                CommonListenerCookie.createInitial(profileId, false));
        player.connection.handleAcceptPlayerLoad(new ServerboundPlayerLoadedPacket());
        check(player.connection.hasClientLoaded(), "player completed the normal loading handshake");
        LifeSeries.livesManager.setPlayerLives(player, 4);
        float cap = player.getMaxHealth();
        player.setHealth(cap - 10);
        player.heal(1);
        check(player.getHealth() == cap - 9, "normal healing remains enabled");
        TaskManager.setPlayerTask(player, TaskTypes.EASY, new Task("Probe task", TaskTypes.EASY));
        check(TaskManager.getPlayersTaskBook(player) != null, "book belongs to this task session");
        SecretKeeper.rewardHealth(player, 5, TaskTypes.EASY);
        check(player.getHealth() == cap - 4 && player.getMaxHealth() == cap,
                "success restores current health only");
        CustomSecretTasks.penalize(player, -2);
        check(player.getHealth() == cap - 6, "failure reduces current health");
        var rewardArea = new AABB(1, 68, -2, 6, 73, 3);
        int beforeRewards = server.overworld().getEntitiesOfClass(ItemEntity.class, rewardArea).size();
        SecretKeeper.rewardHealth(player, 10, TaskTypes.EASY);
        check(player.getHealth() == cap, "overflow fills remaining hearts");
        check(server.overworld().getEntitiesOfClass(ItemEntity.class, rewardArea).size() > beforeRewards,
                "overflow creates a task loot item at the reward location");

        var checkpoint = session.getTwistRuntime().checkpoint();
        session.getTwistRuntime().reload();
        check(session.getTwistRuntime().checkpoint().state().equals(checkpoint.state()), "task state survives reload");
        check(TaskManager.getPlayersTaskBook(player) != null, "task book remains valid after reload");

        TaskManager.removePlayersTaskBook(player);
        TaskManager.setPlayerTask(player, TaskTypes.HARD, new Task("Probe hard task", TaskTypes.HARD));
        player.setHealth(1);
        session.sessionPause();
        SecretKeeper.clickFail(player, true);
        check(player.isAlive() && TaskManager.getPlayersTaskBook(player) != null,
                "paused session rejects failure without consuming the book");
        session.sessionPause();
        SecretKeeper.clickFail(player, true);
        check(!player.isAlive(), "task failure can be lethal");
        check(LifeSeries.livesManager.getScoreLives(player.getScoreboardName()) == 3,
                "lethal task failure deducts a normal life");
        session.sessionEnd();
    }

    private static void check(boolean passed, String label) {
        if (!passed) throw new AssertionError(label);
    }
}
