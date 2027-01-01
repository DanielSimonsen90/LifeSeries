package net.mat0u5.lifeseries.events;

import com.google.gson.JsonParser;
import com.mojang.authlib.GameProfile;
import net.mat0u5.lifeseries.LifeSeries;
import net.mat0u5.lifeseries.config.CustomLifeProfileConfig;
import net.mat0u5.lifeseries.seasons.season.wildlife.WildLifeConfig;
import net.mat0u5.lifeseries.seasons.season.wildlife.wildcards.wildcard.sponsors.SponsorGames;
import net.mat0u5.lifeseries.seasons.season.wildlife.wildcards.wildcard.sponsors.SponsorMemory;
import net.mat0u5.lifeseries.seasons.season.wildlife.wildcards.wildcard.snails.Snails;
import net.mat0u5.lifeseries.entity.snail.Snail;
import net.mat0u5.lifeseries.seasons.twist.CustomLifeProfile;
import net.mat0u5.lifeseries.seasons.twist.CustomLifeProfileStore;
import net.mat0u5.lifeseries.seasons.twist.TwistOwnership;
import net.mat0u5.lifeseries.seasons.twist.TwistSelection;
import net.mat0u5.lifeseries.utils.other.TaskScheduler;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.Connection;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.network.protocol.game.ServerboundPlayerLoadedPacket;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ClientInformation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.CommonListenerCookie;
import net.minecraft.server.network.ServerGamePacketListenerImpl;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.storage.LevelResource;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.Map;
import java.util.UUID;

final class CustomLifeSponsorsProbe {
    private static final UUID RECIPIENT = UUID.nameUUIDFromBytes("SponsorProbe".getBytes(StandardCharsets.UTF_8));
    static void start(MinecraftServer server) {
        command(server, "forceload add 0 0");
        after(server, 35, () -> {
            var session = LifeSeries.currentSession;
            var profiles = CustomLifeProfileConfig.profiles(server);
            long revision = profiles.read().map(CustomLifeProfileStore.SavedProfile::revision).orElse(0L);
            if (session.statusPaused()) {
                var savedDrops = dropState().getAsJsonObject("drops");
                check(!savedDrops.isEmpty(), "unclaimed package inventory survived restart");
                var items = savedDrops.entrySet().iterator().next().getValue().getAsJsonObject().get("items");
                joinRecipient(server);
                session.sessionPause();
                after(server, 35, () -> {
                    check(!packages(server).isEmpty(), "package reattached after resume");
                    check(dropState().getAsJsonObject("drops").entrySet().stream()
                                    .anyMatch(entry -> items.equals(entry.getValue().getAsJsonObject().get("items"))),
                            "reattached package has the original inventory");
                    check(snail() != null, "snail rebound to returning player");
                    stage(server, revision, TwistOwnership.DISABLED);
                    after(server, 8, () -> {
                        check(packages(server).isEmpty(), "disable clears outstanding package");
                        check(snail() == null, "disable removes the owned snail");
                        leaveRecipient(server);
                        session.sessionEnd();
                        System.out.println("CUSTOM_LIFE_SPONSORS_RECOVERED");
                        server.halt(false);
                    });
                });
                return;
            }

            var config = WildLifeConfig.get();
            config.SPONSOR_MIN_INTERVAL.set(1);
            config.SPONSOR_MAX_INTERVAL.set(1);
            stage(server, revision, TwistOwnership.PERSISTENT);
            LifeSeries.seasonConfig.SESSION_START_COUNTDOWN.set(false);
            check(session.sessionStart(), "sponsor profile starts");
            joinRecipient(server);
            placeCobblestone(server);
            check(placedBlocks(server).has("minecraft:cobblestone"), "block placement remembered in Custom Life");
            after(server, 65, () -> {
                check(!packages(server).isEmpty(), "a sponsor package was delivered");
                var pursuer = snail();
                check(pursuer != null && pursuer.isAlive(), "a native snail was bound to the player");
                var before = dropState();
                check(!before.getAsJsonObject("recipientReadyAt").isEmpty(), "recipient cooldown recorded");
                session.sessionPause();
                double height = packages(server).getFirst().getY();
                var snailPosition = pursuer.position();
                after(server, 6, () -> {
                    check(dropState().equals(before), "pause freezes packages and cooldowns");
                    check(packages(server).getFirst().getY() == height, "package did not descend while paused");
                    check(snail() == pursuer && pursuer.position().equals(snailPosition), "snail does not move while paused");
                    session.getTwistRuntime().reload();
                    check(snail() == pursuer && pursuer.isAlive(), "reload preserves the live snail");
                    leaveRecipient(server);
                    System.out.println("CUSTOM_LIFE_SPONSORS_STARTED");
                    server.halt(false);
                });
            });
        });
    }

    private static void stage(MinecraftServer server, long revision, TwistOwnership sponsorMode) throws Exception {
        var profile = new CustomLifeProfile(1, "sponsor-probe",
                new TwistSelection(Map.of("count_based_lives", TwistOwnership.PERSISTENT, "sponsor_games", sponsorMode, "snails", sponsorMode)),
                new CustomLifeProfile.Rotation(false, 0), Map.of());
        CustomLifeProfileConfig.stagedProfile(server).save(new CustomLifeProfileStore.SavedProfile(1, profile));
        command(server, "custom-life profile apply " + revision);
        check(CustomLifeProfileConfig.profiles(server).read().orElseThrow().profile().equals(profile), "profile applied");
    }

    private static void joinRecipient(MinecraftServer server) {
        var profile = new GameProfile(RECIPIENT, "SponsorProbe");
        var level = server.overworld();
        var player = new ServerPlayer(server, level, profile, ClientInformation.createDefault());
        player.connection = new ServerGamePacketListenerImpl(server, new Connection(PacketFlow.SERVERBOUND), player,
                CommonListenerCookie.createInitial(profile, false));
        player.connection.handleAcceptPlayerLoad(new ServerboundPlayerLoadedPacket());
        player.setPos(8.5, level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, 8, 8), 8.5);
        server.getPlayerList().getPlayers().add(player);
        server.getPlayerList().getPlayersByUUID().put(player.getUUID(), player);
        LifeSeries.livesManager.setPlayerLives(player, 4);
    }

    private static void placeCobblestone(MinecraftServer server) {
        var player = server.getPlayerList().getPlayerByName("SponsorProbe");
        var ground = new BlockPos(10, server.overworld().getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, 10, 8) - 1, 8);
        var stack = new ItemStack(Items.COBBLESTONE);
        player.setItemInHand(InteractionHand.MAIN_HAND, stack);
        var hit = new BlockHitResult(Vec3.atCenterOf(ground).add(0, .5, 0), Direction.UP, ground, false);
        stack.useOn(new UseOnContext(player, InteractionHand.MAIN_HAND, hit));
        player.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
    }

    private static com.google.gson.JsonObject placedBlocks(MinecraftServer server) throws Exception {
        SponsorMemory.save();
        var memory = server.getWorldPath(LevelResource.ROOT).resolve("lifeseries").resolve("sponsor_memory.json");
        return JsonParser.parseString(Files.readString(memory)).getAsJsonObject()
                .getAsJsonObject(RECIPIENT.toString())
                .getAsJsonObject("placedBlocks");
    }

    private static void leaveRecipient(MinecraftServer server) {
        var player = server.getPlayerList().getPlayerByName("SponsorProbe");
        if (player == null) return;
        server.getPlayerList().getPlayers().remove(player);
        server.getPlayerList().getPlayersByUUID().remove(player.getUUID());
    }

    private static Snail snail() {
        var snails = Snails.snails.get(RECIPIENT);
        return snails == null || snails.isEmpty() ? null : snails.getFirst();
    }

    private static java.util.List<Entity> packages(MinecraftServer server) {
        var found = new ArrayList<Entity>();
        for (Entity entity : server.overworld().getAllEntities()) {
            if (SponsorGames.isPackage(entity) && !entity.isRemoved()) found.add(entity);
        }
        return found;
    }

    private static com.google.gson.JsonObject dropState() {
        return JsonParser.parseString(LifeSeries.currentSession.getTwistRuntime().checkpoint().state()
                .get("sponsor_games")).getAsJsonObject();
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
                System.out.println("CUSTOM_LIFE_SPONSORS_FAILED");
                failure.printStackTrace();
                leaveRecipient(server);
                server.halt(false);
            }
        });
    }

    private interface Checked {
        void run() throws Exception;
    }
}
