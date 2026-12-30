package net.mat0u5.lifeseries.events;

import net.mat0u5.lifeseries.LifeSeries;
import net.mat0u5.lifeseries.config.CustomLifeProfileConfig;
import net.mat0u5.lifeseries.command.GivelifeCommand;
import net.mat0u5.lifeseries.seasons.season.customlife.CustomLife;
import net.mat0u5.lifeseries.seasons.season.nicelife.NiceLife;
import net.mat0u5.lifeseries.seasons.season.nicelife.NiceLifeConfig;
import net.mat0u5.lifeseries.seasons.season.wildlife.WildLifeConfig;
import net.mat0u5.lifeseries.seasons.season.Season;
import net.mat0u5.lifeseries.seasons.season.Seasons;
import net.mat0u5.lifeseries.seasons.season.finallife.FinalLifeLivesManager;
import net.mat0u5.lifeseries.seasons.season.limitedlife.LimitedLife;
import net.mat0u5.lifeseries.seasons.season.limitedlife.LimitedLifeLivesManager;
import net.mat0u5.lifeseries.seasons.season.nicelife.NiceLifeVotingManager;
import net.mat0u5.lifeseries.seasons.season.wildlife.wildcards.WildcardManager;
import net.mat0u5.lifeseries.seasons.season.wildlife.wildcards.Wildcards;
import net.mat0u5.lifeseries.seasons.season.wildlife.wildcards.wildcard.Hunger;
import net.mat0u5.lifeseries.seasons.season.wildlife.wildcards.wildcard.MobSwap;
import net.mat0u5.lifeseries.seasons.util.SeasonChanger;
import net.mat0u5.matlib.utils.world.LevelUtils;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.mat0u5.lifeseries.seasons.twist.CustomLifeProfile;
import net.mat0u5.lifeseries.seasons.twist.CustomLifeProfileStore;
import net.mat0u5.lifeseries.seasons.twist.TwistOwnership;
import net.mat0u5.lifeseries.seasons.twist.TwistSelection;
import net.mat0u5.lifeseries.utils.other.TaskScheduler;
import net.minecraft.network.Connection;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.ServerConnectionDetails;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.network.protocol.common.ClientboundKeepAlivePacket;
import net.minecraft.network.protocol.common.ServerboundClientInformationPacket;
import net.minecraft.network.protocol.common.ServerboundKeepAlivePacket;
import net.minecraft.network.protocol.configuration.ClientConfigurationPacketListener;
import net.minecraft.network.protocol.configuration.ConfigurationProtocols;
import net.minecraft.network.protocol.configuration.ServerboundFinishConfigurationPacket;
import net.minecraft.network.protocol.configuration.ServerboundSelectKnownPacks;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundPlayerPositionPacket;
import net.minecraft.network.protocol.game.GameProtocols;
import net.minecraft.network.protocol.game.ServerboundAcceptTeleportationPacket;
import net.minecraft.network.protocol.game.ServerboundPlayerLoadedPacket;
import net.minecraft.network.protocol.login.ClientLoginPacketListener;
import net.minecraft.network.protocol.login.ClientboundCustomQueryPacket;
import net.minecraft.network.protocol.login.ServerboundCustomQueryAnswerPacket;
import net.minecraft.network.protocol.login.ServerboundOptionsAppliedPacket;
import net.minecraft.network.protocol.login.ServerboundHelloPacket;
import net.minecraft.network.protocol.login.ServerboundLoginAcknowledgedPacket;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ClientInformation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.EventLoopGroupHolder;

import java.lang.reflect.InvocationHandler;
import java.lang.reflect.Proxy;
import java.net.InetSocketAddress;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;

final class CustomLifeOnlineObjectivesProbe {
    private final MinecraftServer server;
    private final List<Connection> clients = new ArrayList<>();
    private InetSocketAddress address;

    private CustomLifeOnlineObjectivesProbe(MinecraftServer server) {
        this.server = server;
    }

    static void start(MinecraftServer server) {
        var probe = new CustomLifeOnlineObjectivesProbe(server);
        probe.after(2, probe::countStarts);
    }

    private void countStarts() throws Exception {
        address = new InetSocketAddress("127.0.0.1", server.getPort());
        stage(new CustomLifeProfile(1, "online-count",
                new TwistSelection(Map.of("count_based_lives", TwistOwnership.PERSISTENT,
                        "nice_naughty_voting", TwistOwnership.PERSISTENT,
                        "hunger", TwistOwnership.PERSISTENT, "mob_swap", TwistOwnership.PERSISTENT)),
                new CustomLifeProfile.Rotation(false, 0), Map.of("count_based_lives", Map.of(
                        "random_min_lives", new CustomLifeProfile.WholeNumber(3),
                        "random_max_lives", new CustomLifeProfile.WholeNumber(5)))));
        connect("CountOne");
        connect("CountTwo");
        connect("CountThree");
        awaitPlayers(List.of("CountOne", "CountTwo", "CountThree"), 300, () -> {
            for (String name : List.of("CountOne", "CountTwo", "CountThree")) {
                Integer score = LifeSeries.livesManager.getScoreLives(name);
                check(score != null && score >= 3 && score <= 5, "real join assigned randomized score for " + name);
            }
            LifeSeries.seasonConfig.SESSION_START_COUNTDOWN.set(false);
            NiceLifeConfig.get().VOTING_TIME.set(1);
            NiceLifeConfig.get().NICE_LIST_PLAYERS.set(1);
            WildLifeConfig.get().WILDCARD_MOBSWAP_START_SPAWN_DELAY.set(1);
            check(LifeSeries.currentSession.sessionStart(), "count session starts with joined players");
            verifyVotingAndWildcards();
        });
    }

    private void verifyVotingAndWildcards() throws Exception {
        var session = LifeSeries.currentSession;
        var custom = (CustomLife) LifeSeries.currentSeason;
        var one = server.getPlayerList().getPlayerByName("CountOne");
        var two = server.getPlayerList().getPlayerByName("CountTwo");
        var three = server.getPlayerList().getPlayerByName("CountThree");
        var dirt = new ItemStack(Items.DIRT);
        check(dirt.getComponents().has(DataComponents.CONSUMABLE), "Hunger makes non-food consumable");
        check(!new ItemStack(Items.ENDER_PEARL).getComponents().has(DataComponents.CONSUMABLE), "Hunger respects native exclusions");
        server.getCommands().performPrefixedCommand(server.createCommandSourceStack(), "vote start nicelist");
        check(!custom.submitVote(one, one), "Nice List excludes self-votes");
        check(custom.submitVote(one, two) && !custom.submitVote(one, three), "Nice List accepts one initial vote");
        check(custom.submitVote(three, two), "a second voter can support the same player");
        session.sessionPause();
        long pausedAt = session.getTwistRuntime().clock().elapsedTicks();
        session.getTwistRuntime().tick();
        check(session.getTwistRuntime().clock().elapsedTicks() == pausedAt && !custom.submitVote(two, one), "vote freezes on pause");
        check(!dirt.getComponents().has(DataComponents.CONSUMABLE), "pause removes Hunger food override");
        session.sessionPause();
        advance(20);
        check(two.getTeam().getName().equals("cl_nice_list"), "tally awards Nice List membership");
        check(!custom.isAllowedToAttack(three, two), "Nice List prevents justified attacks");
        session.getTwistRuntime().reload();
        check(two.getTeam().getName().equals("cl_nice_list"), "vote and membership survive reload");
        check(custom.submitVote(two, three), "a Nice List member can cast the reward ballot");
        int before = LifeSeries.livesManager.getPlayerLives(three);
        advance(20);
        check(LifeSeries.livesManager.getPlayerLives(three) == before + 1, "majority gives exactly one life");
        check(custom.mobSwapAnimalCapacity() == 0, "Mob Swap begins with a closed spawn cap");
        session.sessionPause();
        check(custom.mobSwapAnimalCapacity() == -1, "pause releases the spawn override");
        session.sessionPause();
        advance(110);
        check(custom.mobSwapFastSpawning(), "Mob Swap enters the accelerated spawn phase");
        var cow = LevelUtils.spawnEntity(EntityTypes.COW, server.overworld(), one.blockPosition());
        check(cow != null, "spawn fixture for Mob Swap");
        for (int i = 0; i < 300 && cow.isAlive(); i++) advance(1);
        check(!cow.isAlive(), "Mob Swap transforms the fixture");
        check(custom.mobSwapAnimalCapacity() == -1, "completed wave releases the spawn cap");
        check(customMobs() > 0, "transformed mobs are owned by this activation");
        session.sessionEnd();
        check(!dirt.getComponents().has(DataComponents.CONSUMABLE), "ending restores original item components");
        check(!two.getTeam().getName().startsWith("cl_"), "ending restores life team ownership");
        after(3, () -> {
            check(customMobs() == 0, "ending removes owned Mob Swap entities");
            switchProfile(this::finalProgression);
        });
    }

    private long customMobs() {
        long count = 0;
        for (var entity : server.overworld().getAllEntities()) {
            if (entity.entityTags().stream().anyMatch(tag -> tag.startsWith("lifeseries.custom_mob_swap."))) count++;
        }
        return count;
    }

    private void advance(int ticks) {
        var runtime = LifeSeries.currentSession.getTwistRuntime();
        for (int i = 0; i < ticks; i++) runtime.tick();
    }

    private void finalProgression() throws Exception {
        stage(new CustomLifeProfile(1, "online-final",
                new TwistSelection(Map.of("count_based_lives", TwistOwnership.PERSISTENT,
                        "final_life_progression", TwistOwnership.PERSISTENT,
                        "winter_progression", TwistOwnership.PERSISTENT,
                        "red_winter", TwistOwnership.PERSISTENT)),
                new CustomLifeProfile.Rotation(false, 0),
                Map.of("count_based_lives", Map.of("default_lives", new CustomLifeProfile.WholeNumber(6)))));
        connect("FinalOne");
        awaitPlayers(List.of("FinalOne"), 300, () -> {
            var player = server.getPlayerList().getPlayerByName("FinalOne");
            check(LifeSeries.livesManager.getPlayerLives(player) == 6, "starts on six lives");
            server.setWeatherParameters(12000, 0, false, false);
            check(LifeSeries.currentSession.sessionStart(), "Final Life progression session starts");
            check(player.getTeam().getName().equals("cl_final_6"), "initial Final Life tier");
            var custom = (CustomLife) LifeSeries.currentSeason;
            check(custom.winterActive() && server.getWeatherData().isRaining(), "winter owns world weather");
            LifeSeries.currentSession.sessionPause();
            check(!custom.winterActive() && !server.getWeatherData().isRaining(), "pause releases winter weather");
            LifeSeries.currentSession.sessionPause();
            check(custom.winterActive() && server.getWeatherData().isRaining(), "resume restores winter weather");
            LifeSeries.livesManager.setPlayerLives(player, 1);
            advance(1);
            check(NiceLife.RED_WINTER_SKY.equals(Season.skyColor), "Red Winter applies with every player red");
            LifeSeries.currentSession.sessionPause();
            check(Season.skyColor == null, "pause releases Red Winter visuals");
            LifeSeries.currentSession.sessionPause();
            LifeSeries.livesManager.setPlayerLives(player, 6);
            advance(1);
            check(Season.skyColor == null, "Red Winter releases once a player is no longer red");
            player.kill(server.overworld());
            check(LifeSeries.livesManager.getPlayerLives(player) == 5, "Final Life uses normal count deduction once");
            after(3, () -> {
                check(player.getTeam().getName().equals("cl_final_5"), "Final Life tier changes after death");
                LifeSeries.currentSession.sessionEnd();
                after(3, () -> {
                    check(player.getTeam() != null && !player.getTeam().getName().startsWith("cl_final_"), "Final Life tier releases on end");
                    check(LifeSeries.livesManager.getPlayerLives(player) == 5, "ending preserves count score");
                    check(!custom.winterActive() && !server.getWeatherData().isRaining(), "end releases winter weather");
                    switchProfile(this::timedObjectives);
                });
            });
        });
    }

    private void switchProfile(Checked next) {
        clients.forEach(connection -> connection.disconnect(Component.literal("Switch probe profile")));
        clients.clear();
        after(8, next);
    }

    private void timedObjectives() throws Exception {
        stage(new CustomLifeProfile(1, "online-time",
                new TwistSelection(Map.of("time_based_lives", TwistOwnership.PERSISTENT,
                        "boogeyman", TwistOwnership.PERSISTENT, "secret_society", TwistOwnership.PERSISTENT)),
                new CustomLifeProfile.Rotation(false, 0), Map.of(
                        "boogeyman", Map.of("activation_mode", new CustomLifeProfile.Text("combined")),
                        "time_based_lives", Map.of(
                                "time_default", new CustomLifeProfile.WholeNumber(86400),
                                "time_death", new CustomLifeProfile.WholeNumber(-11),
                                "time_death_boogeyman", new CustomLifeProfile.WholeNumber(-9),
                                "time_kill_boogeyman", new CustomLifeProfile.WholeNumber(6)))));
        connect("TimerOne");
        connect("TimerTwo");
        connect("TimerThree");
        awaitPlayers(List.of("TimerOne", "TimerTwo", "TimerThree"), 300, () -> {
            for (String name : List.of("TimerOne", "TimerTwo", "TimerThree")) {
                check(LifeSeries.livesManager.getScoreLives(name) == 86400, "real join assigned a time balance");
            }
            var settings = LifeSeries.seasonConfig;
            settings.GIVELIFE_COMMAND_ENABLED.set(true);
            settings.GIVELIFE_LIVES_MAX.set(100000);
            settings.BOOGEYMAN_CHOOSE_MINUTE.set(0.0);
            settings.BOOGEYMAN_MIN_AMOUNT.set(1);
            settings.BOOGEYMAN_MAX_AMOUNT.set(1);
            settings.SECRET_SOCIETY_START_TIME.set(0.0);
            check(LifeSeries.currentSession.sessionStart(), "combined time objective session starts");
            after(5, this::checkTimedConsequences);
        });
    }

    private void checkTimedConsequences() throws Exception {
        var season = LifeSeries.currentSeason;
        check(season.boogeymanManager.boogeymen.size() == 1, "exactly one online Boogeyman assigned");
        check(season.secretSociety.societyStarted && !season.secretSociety.members.isEmpty(), "online society members assigned");
        var curse = season.boogeymanManager.boogeymen.getFirst();
        ServerPlayer killer = server.getPlayerList().getPlayer(curse.uuid);
        var others = server.getPlayerList().getPlayers().stream().filter(p -> p != killer).toList();
        check(killer != null && others.size() == 2, "three connected time players available");
        var victim = others.getFirst();
        var donor = others.getLast();
        int donorBefore = LifeSeries.livesManager.getPlayerLives(donor);
        int giftBefore = LifeSeries.livesManager.getPlayerLives(killer);
        check(new GivelifeCommand().giftLife(donor.createCommandSourceStack(), killer) == 1, "time gift succeeds");
        check(LifeSeries.livesManager.getPlayerLives(donor) == donorBefore - 11
                && LifeSeries.livesManager.getPlayerLives(killer) == giftBefore + 11, "gift transfers configured time exactly once");
        int killerBefore = LifeSeries.livesManager.getPlayerLives(killer);
        int victimBefore = LifeSeries.livesManager.getPlayerLives(victim);
        var level = server.overworld();
        victim.hurtServer(level, victim.damageSources().playerAttack(killer), 1000);
        check(!victim.isAlive() && curse.cured, "online objective kill was credited");
        check(LifeSeries.livesManager.getPlayerLives(killer) == killerBefore + 6, "Boogeyman time reward applied once");
        check(LifeSeries.livesManager.getPlayerLives(victim) == victimBefore - 9, "Boogeyman victim time penalty applied");
        var natural = others.getLast();
        int naturalBefore = LifeSeries.livesManager.getPlayerLives(natural);
        natural.kill(level);
        check(!natural.isAlive() && LifeSeries.livesManager.getPlayerLives(natural) == naturalBefore - 11,
                "ordinary death deducts configured time");
        LifeSeries.currentSession.sessionEnd();
        System.out.println("CUSTOM_LIFE_ONLINE_OBJECTIVES_PASS");
        verifyPresets(killer, victim);
    }

    private void verifyPresets(ServerPlayer one, ServerPlayer two) throws Exception {
        switchPreset(Seasons.LIMITED_LIFE);
        var time = (LimitedLifeLivesManager) LifeSeries.livesManager;
        LifeSeries.seasonConfig.GIVELIFE_COMMAND_ENABLED.set(true);
        LifeSeries.seasonConfig.GIVELIFE_LIVES_MAX.set(100000);
        int loss = -LimitedLife.NEW_DEATH_NORMAL.getSeconds();
        time.setPlayerLives(one, loss * 3, true);
        time.setPlayerLives(two, loss * 3, true);
        check(new GivelifeCommand().giftLife(one.createCommandSourceStack(), two) == 1, "Limited Life can still give time");
        check(time.getPlayerLives(one) == loss * 2 && time.getPlayerLives(two) == loss * 4, "Limited Life preset gift uses its own penalty unit");

        switchPreset(Seasons.FINAL_LIFE);
        var finale = (FinalLifeLivesManager) LifeSeries.livesManager;
        check(finale.getTeamForLives(6).equals("lives_6"), "Final Life uses its original tiers");

        switchPreset(Seasons.NICE_LIFE);
        var nice = (NiceLife) LifeSeries.currentSeason;
        var niceLives = LifeSeries.livesManager;
        for (var player : server.getPlayerList().getPlayers()) niceLives.setPlayerLives(player, 1, true);
        LifeSeries.seasonConfig.SESSION_START_COUNTDOWN.set(false);
        check(LifeSeries.currentSession.sessionStart(), "Nice Life preset starts");
        NiceLifeVotingManager.manuallyAddNaughtyListMember(two);
        check(nice.getTeamForPlayer(two).equals(NiceLifeVotingManager.NAUGHTY_LIST_TEAM), "Nice Life keeps its native Naughty List adapter");
        check(nice.shouldRedWinter(), "Nice Life still treats all-red teams as Red Winter");
        LifeSeries.currentSession.sessionEnd();
        switchPreset(Seasons.WILD_LIFE);
        LifeSeries.seasonConfig.TICK_FREEZE_NOT_IN_SESSION.set(false);
        var hunger = new Hunger();
        var swap = new MobSwap();
        WildcardManager.activeWildcards.put(Wildcards.HUNGER, hunger);
        WildcardManager.activeWildcards.put(Wildcards.MOB_SWAP, swap);
        hunger.activate();
        swap.activate();
        after(115, () -> {
            check(hunger.active && swap.active, "Wild Life still activates its native wildcards");
            check(new ItemStack(Items.DIRT).getComponents().has(DataComponents.CONSUMABLE), "Wild Life Hunger still exposes the food override");
            MobSwap.mobcapAnimal = 0;
            check(MobCategory.CREATURE.getMaxInstancesPerChunk() == 0, "Wild Life Mob Swap still uses the native spawn cap");
            LifeSeries.currentSession.sessionEnd();
            check(!hunger.active && !swap.active && MobSwap.mobcapAnimal == -1, "Wild Life session end releases native wildcard state");
            System.out.println("CUSTOM_LIFE_RUNTIME_PRESETS_PASS");
            stop();
        });
    }

    private void switchPreset(Seasons preset) {
        SeasonChanger.initializeSeason(preset);
        LifeSeries.currentSeason.initialize();
    }

    private void stage(CustomLifeProfile profile) throws Exception {
        var profiles = CustomLifeProfileConfig.profiles(server);
        long revision = profiles.read().map(CustomLifeProfileStore.SavedProfile::revision).orElse(0L);
        CustomLifeProfileConfig.stagedProfile(server).save(new CustomLifeProfileStore.SavedProfile(1, profile));
        server.getCommands().performPrefixedCommand(server.createCommandSourceStack(), "custom-life profile apply " + revision);
        check(profiles.read().orElseThrow().profile().equals(profile), "profile applied");
    }

    private void connect(String name) {
        Connection connection = Connection.connectToServer(address, EventLoopGroupHolder.remote(false), null);
        clients.add(connection);
        connection.initiateServerboundPlayConnection(ServerConnectionDetails.plain(address),
                listener(ClientLoginPacketListener.class, (method, packet) -> {
                    if (method.equals("handleCustomQuery")) {
                        var query = (ClientboundCustomQueryPacket) packet;
                        connection.send(new ServerboundCustomQueryAnswerPacket(query.transactionId(), null));
                    }
                    if (method.equals("handleEnableOptions")) {
                        connection.send(ServerboundOptionsAppliedPacket.INSTANCE);
                    }
                    if (method.equals("handleCompression")) {
                        int threshold = ((net.minecraft.network.protocol.login.ClientboundSetupCompressionPacket) packet).compressionThreshold();
                        connection.setupCompression(threshold, false);
                    }
                    if (method.equals("handleLoginFinished")) {
                        connection.setupInboundProtocol(ConfigurationProtocols.CLIENTBOUND,
                                listener(ClientConfigurationPacketListener.class, (configurationMethod, configurationPacket) -> {
                                    switch (configurationMethod) {
                                        case "handleSelectKnownPacks" -> connection.send(new ServerboundSelectKnownPacks(List.of()));
                                        case "handleConfigurationFinished" -> enterPlay(connection);
                                        case "handleKeepAlive" -> connection.send(new ServerboundKeepAlivePacket(((ClientboundKeepAlivePacket) configurationPacket).getId()));
                                        default -> { }
                                    }
                                }));
                        connection.send(ServerboundLoginAcknowledgedPacket.INSTANCE);
                        connection.setupOutboundProtocol(ConfigurationProtocols.SERVERBOUND);
                        connection.send(new ServerboundClientInformationPacket(ClientInformation.createDefault()));
                    }
                }));
        connection.send(new ServerboundHelloPacket(name, UUID.randomUUID()));
    }

    private void enterPlay(Connection connection) {
        var decorator = RegistryFriendlyByteBuf.decorator(server.registryAccess());
        connection.setupInboundProtocol(GameProtocols.CLIENTBOUND_TEMPLATE.bind(decorator),
                listener(ClientGamePacketListener.class, (method, packet) -> {
                    switch (method) {
                        case "handleLogin" -> connection.send(new ServerboundPlayerLoadedPacket());
                        case "handleMovePlayer" -> {
                            var teleport = (ClientboundPlayerPositionPacket) packet;
                            var pos = teleport.change().position();
                            connection.send(new ServerboundAcceptTeleportationPacket(teleport.id(),
                                    pos.x, pos.y, pos.z, teleport.change().yRot(), teleport.change().xRot()));
                        }
                        case "handleKeepAlive" -> connection.send(new ServerboundKeepAlivePacket(((ClientboundKeepAlivePacket) packet).getId()));
                        default -> { }
                    }
                }));
        connection.send(ServerboundFinishConfigurationPacket.INSTANCE);
        connection.setupOutboundProtocol(GameProtocols.SERVERBOUND_TEMPLATE.bind(decorator, new GameProtocols.Context() {
            @Override public boolean hasInfiniteMaterials() { return false; }
            @Override public boolean canUseCommandBlocks() { return false; }
        }));
    }

    @SuppressWarnings("unchecked")
    private static <T> T listener(Class<T> type, PacketHandler handler) {
        return (T) Proxy.newProxyInstance(type.getClassLoader(), new Class<?>[]{type}, (proxy, method, args) -> {
            if (method.isDefault()) return InvocationHandler.invokeDefault(proxy, method, args);
            return switch (method.getName()) {
                case "flow" -> PacketFlow.CLIENTBOUND;
                case "isAcceptingMessages" -> true;
                case "onPacketError" -> throw (Exception) args[1];
                case "toString" -> type.getSimpleName() + " probe";
                default -> {
                    handler.handle(method.getName(), args == null ? null : args[0]);
                    yield null;
                }
            };
        });
    }

    private void awaitPlayers(List<String> names, int remaining, Checked operation) throws Exception {
        boolean ready = names.stream().map(server.getPlayerList()::getPlayerByName)
                .allMatch(p -> p != null && p.connection.hasClientLoaded());
        if (ready) {
            operation.run();
        } else if (remaining > 0) {
            after(2, () -> awaitPlayers(names, remaining - 2, operation));
        } else {
            throw new AssertionError("Local protocol clients did not complete join: " + server.getPlayerList().getPlayers());
        }
    }

    private void after(int ticks, Checked task) {
        TaskScheduler.schedulePriorityTask(ticks, () -> {
            try {
                task.run();
            } catch (Throwable failure) {
                System.out.println("CUSTOM_LIFE_ONLINE_OBJECTIVES_FAILED");
                failure.printStackTrace();
                stop();
            }
        });
    }

    private void stop() {
        clients.forEach(connection -> connection.disconnect(Component.literal("Probe finished")));
        server.halt(false);
    }

    private static void check(boolean passed, String label) {
        if (!passed) throw new AssertionError(label);
    }

    private interface Checked {
        void run() throws Exception;
    }

    private interface PacketHandler {
        void handle(String method, Object packet);
    }
}
