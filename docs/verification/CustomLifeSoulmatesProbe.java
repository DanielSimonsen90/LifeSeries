package net.mat0u5.lifeseries.events;

import com.mojang.authlib.GameProfile;
import net.mat0u5.lifeseries.LifeSeries;
import net.mat0u5.lifeseries.config.CustomLifeProfileConfig;
import net.mat0u5.lifeseries.seasons.twist.CustomLifeProfile;
import net.mat0u5.lifeseries.seasons.twist.CustomLifeProfileStore;
import net.mat0u5.lifeseries.seasons.twist.TwistOwnership;
import net.mat0u5.lifeseries.seasons.twist.TwistSelection;
import net.mat0u5.lifeseries.utils.other.TaskScheduler;
import net.minecraft.network.Connection;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.network.protocol.game.ServerboundPlayerLoadedPacket;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ClientInformation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.CommonListenerCookie;
import net.minecraft.server.network.ServerGamePacketListenerImpl;

import java.util.ArrayList;
import java.util.Map;
import java.util.UUID;

final class CustomLifeSoulmatesProbe {
    private static final String ID = "soulmate_bond";

    static void start(MinecraftServer server) {
        after(server, 2, () -> {
            var profiles = CustomLifeProfileConfig.profiles(server);
            long revision = profiles.read().map(CustomLifeProfileStore.SavedProfile::revision).orElse(0L);
            var profile = new CustomLifeProfile(1, "soulmate-probe",
                    new TwistSelection(Map.of("count_based_lives", TwistOwnership.PERSISTENT, ID, TwistOwnership.PERSISTENT,
                            "boogeyman", TwistOwnership.PERSISTENT)),
                    new CustomLifeProfile.Rotation(false, 0), Map.of(ID, Map.of(
                            "assign_seconds", new CustomLifeProfile.WholeNumber(0),
                            "allow_partner_pvp", new CustomLifeProfile.Flag(false)),
                            "boogeyman", Map.of("activation_mode", new CustomLifeProfile.Text("combined"))));
            CustomLifeProfileConfig.stagedProfile(server).save(new CustomLifeProfileStore.SavedProfile(1, profile));
            server.getCommands().performPrefixedCommand(server.createCommandSourceStack(), "custom-life profile apply " + revision);
            check(profiles.read().orElseThrow().profile().equals(profile), "profile applied");

            LifeSeries.seasonConfig.SESSION_START_COUNTDOWN.set(false);
            var session = LifeSeries.currentSession;
            check(session.sessionStart(), "soulmate session starts");
            var first = join(server, "BondOne");
            var second = join(server, "BondTwo");
            after(server, 5, () -> {
                check(session.getTwistRuntime().checkpoint().state().get(ID).contains(first.getUUID().toString()),
                        "online players paired");
                var third = join(server, "BondThree");
                var level = server.overworld();
                check(!first.hurtServer(level, first.damageSources().playerAttack(second), 2),
                        "paired PvP is rejected when disabled");
                check(first.hurtServer(level, first.damageSources().magic(), 4), "fixture damage accepted");
                check(first.getHealth() < first.getMaxHealth(), "damage reached the victim");
                after(server, 2, () -> {
                    check(first.getHealth() == second.getHealth(), "damage mirrors to the partner");
                    first.heal(1);
                    check(first.getHealth() == second.getHealth(), "healing mirrors to the partner");
                    var before = session.getTwistRuntime().checkpoint().state().get(ID);
                    session.getTwistRuntime().reload();
                    check(session.getTwistRuntime().checkpoint().state().get(ID).equals(before), "pair survives reload");

                    var curse = LifeSeries.currentSeason.boogeymanManager.addBoogeyman(third);
                    check(curse != null, "Boogeyman can coexist with Soulmate Bond");
                    curse.killsNeeded = 2;
                    first.hurtServer(level, first.damageSources().playerAttack(third), 1000);
                    check(curse.killsNeeded == 1, "linked death does not count as a second credited kill");
                    check(!first.isAlive() && !second.isAlive(), "death propagates to the partner");
                    check(LifeSeries.livesManager.getScoreLives("BondOne") == 3
                            && LifeSeries.livesManager.getScoreLives("BondTwo") == 3,
                            "both linked players lose one life");
                    session.sessionEnd();
                    removePlayers(server);
                    System.out.println("CUSTOM_LIFE_SOULMATES_PASS");
                    server.halt(false);
                });
            });
        });
    }

    private static ServerPlayer join(MinecraftServer server, String name) {
        var profile = new GameProfile(UUID.randomUUID(), name);
        var player = new ServerPlayer(server, server.overworld(), profile, ClientInformation.createDefault());
        player.connection = new ServerGamePacketListenerImpl(server, new Connection(PacketFlow.SERVERBOUND), player,
                CommonListenerCookie.createInitial(profile, false));
        player.connection.handleAcceptPlayerLoad(new ServerboundPlayerLoadedPacket());
        server.getPlayerList().getPlayers().add(player);
        server.getPlayerList().getPlayersByUUID().put(player.getUUID(), player);
        LifeSeries.livesManager.setPlayerLives(player, 4);
        return player;
    }

    private static void removePlayers(MinecraftServer server) {
        for (var player : new ArrayList<>(server.getPlayerList().getPlayers())) {
            if (!player.getScoreboardName().startsWith("Bond")) continue;
            server.getPlayerList().getPlayers().remove(player);
            server.getPlayerList().getPlayersByUUID().remove(player.getUUID());
        }
    }

    private static void check(boolean passed, String label) {
        if (!passed) throw new AssertionError(label);
    }

    private static void after(MinecraftServer server, int ticks, Checked task) {
        TaskScheduler.schedulePriorityTask(ticks, () -> {
            try {
                task.run();
            } catch (Throwable failure) {
                System.out.println("CUSTOM_LIFE_SOULMATES_FAILED");
                failure.printStackTrace();
                removePlayers(server);
                server.halt(false);
            }
        });
    }

    private interface Checked {
        void run() throws Exception;
    }
}
