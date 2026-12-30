package net.mat0u5.lifeseries.events;

import net.mat0u5.lifeseries.LifeSeries;
import net.mat0u5.lifeseries.config.CustomLifeProfileConfig;
import net.mat0u5.lifeseries.entity.triviabot.TriviaBot;
import net.mat0u5.lifeseries.seasons.season.Seasons;
import net.mat0u5.lifeseries.seasons.season.customlife.CustomLife;
import net.mat0u5.lifeseries.seasons.season.finallife.inbetween.InBetweenFinalDeath;
import net.mat0u5.lifeseries.seasons.season.finallife.inbetween.InBetweenInstance;
import net.mat0u5.lifeseries.seasons.season.finallife.inbetween.InBetweenManager;
import net.mat0u5.lifeseries.seasons.season.finallife.inbetween.ability.Abilities;
import net.mat0u5.lifeseries.seasons.season.finallife.inbetween.ability.AbilityManager;
import net.mat0u5.lifeseries.seasons.season.finallife.inbetween.ability.InBetweenChoice;
import net.mat0u5.lifeseries.seasons.season.finallife.inbetween.ability.abilities.SummonAbility;
import net.mat0u5.lifeseries.seasons.season.finallife.inbetween.trivia.InBetweenTriviaManager;
import net.mat0u5.lifeseries.seasons.twist.CustomLifeProfile;
import net.mat0u5.lifeseries.seasons.twist.CustomLifeProfileStore;
import net.mat0u5.lifeseries.seasons.twist.TwistOwnership;
import net.mat0u5.lifeseries.seasons.twist.TwistSelection;
import net.mat0u5.lifeseries.seasons.util.SeasonChanger;
import net.mat0u5.lifeseries.utils.other.TaskScheduler;
import net.mat0u5.matlib.network.MatLibNetworkHandlerCommon;
import net.mat0u5.matlib.utils.world.LevelUtils;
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
import net.minecraft.network.protocol.game.ServerboundClientCommandPacket;
import net.minecraft.network.protocol.game.ServerboundPlayerLoadedPacket;
import net.minecraft.network.protocol.login.ClientLoginPacketListener;
import net.minecraft.network.protocol.login.ClientboundCustomQueryPacket;
import net.minecraft.network.protocol.login.ClientboundSetupCompressionPacket;
import net.minecraft.network.protocol.login.ServerboundCustomQueryAnswerPacket;
import net.minecraft.network.protocol.login.ServerboundHelloPacket;
import net.minecraft.network.protocol.login.ServerboundLoginAcknowledgedPacket;
import net.minecraft.network.protocol.login.ServerboundOptionsAppliedPacket;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ClientInformation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.EventLoopGroupHolder;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.storage.LevelResource;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import java.lang.reflect.InvocationHandler;
import java.lang.reflect.Proxy;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;

/** Run twice against one fresh Custom Life world: the second run checks an open shared visit after a restart. */
final class CustomLifeInBetweenProbe {
    private static final String ABILITIES = "earned_abilities";
    private static final String IN_BETWEEN = "in_between";
    private static final String SOULMATES = "soulmate_bond";
    private static final String TRIVIA = "trivia_bot";
    /** The third death is the one with a Trivia Bot, so it is dying with two behind you. */
    private static final int BEFORE_TRIVIA_DEATH = 2;
    /** A summoned player cannot be hurt until they have arrived. */
    private static final int SUMMON_ARRIVAL = 440;

    private final MinecraftServer server;
    private final Map<String, Connection> clients = new HashMap<>();
    private final Deque<Step> steps = new ArrayDeque<>();
    private final Path marker;
    private Abilities picked;
    private float healthBefore;
    private String question;
    private boolean seasonSwitched;

    private CustomLifeInBetweenProbe(MinecraftServer server) {
        this.server = server;
        marker = server.getWorldPath(LevelResource.ROOT).resolve("in-between-probe.marker");
    }

    static void start(MinecraftServer server) {
        var probe = new CustomLifeInBetweenProbe(server);

        probe.then(40, () -> {
            LifeSeries.seasonConfig.SESSION_START_COUNTDOWN.set(false);
            server.getCommands().performPrefixedCommand(server.createCommandSourceStack(), "difficulty peaceful");
        });
        if (Files.exists(probe.marker)) probe.planRecovery();
        else probe.planVisits();
        probe.runNext();
    }

    private void planVisits() {
        planSolo();
        planFinalDeaths();
        planSharedChoice();
        planSharedTrivia();
        planSharedCooldown();
        planSummon();
        planSessionEnd();
        planEliminatedSoulmate();
        planRestart();
    }

    private void planSolo() {
        then(1, () -> {
            apply(new Setup().abilities(false), false);
            apply(new Setup(), true);
            check(LifeSeries.currentSession.sessionStart(), "session starts");
        });
        join("SoloOne");

        die("SoloOne", 0, "SoloOne");
        then(1, () -> {
            check(inside("SoloOne"), "a death with lives left enters the In-Between");
            standInRing("SoloOne", 0);
        });
        then(120, () -> {
            check(!inside("SoloOne"), "a held ring ends the visit");
            check(owned("SoloOne") == 1, "the picked ring grants one owned ability");
            check(player("SoloOne").gameMode.getGameModeForPlayer() == GameType.SURVIVAL, "the player returns in survival");
        });

        die("SoloOne", 1, "SoloOne");
        then(1, () -> {
            int held = owned("SoloOne");
            custom().cancelVisit(player("SoloOne"));
            check(!inside("SoloOne") && owned("SoloOne") == held, "an executor cancel releases the visit without reward");
        });

        die("SoloOne", BEFORE_TRIVIA_DEATH, "SoloOne");
        spawnTriviaBot("SoloOne");
        then(1, () -> {
            check(InBetweenTriviaManager.blocksExit(instance("SoloOne")), "an unanswered question blocks the exit");
            apply(new Setup().trivia(false), true);
        });
        then(20, () -> {
            check(!InBetweenTriviaManager.blocksExit(instance("SoloOne")), "disabling the In-Between Trivia opens the exit");
            apply(new Setup(), true);
            custom().cancelVisit(player("SoloOne"));
        });

        die("SoloOne", 0, "SoloOne");
        then(1, () -> {
            int held = owned("SoloOne");
            apply(new Setup().inBetween(false), true);
            check(!inside("SoloOne") && owned("SoloOne") == held, "disabling the In-Between releases without reward");
            apply(new Setup(), true);
        });
    }

    private void planFinalDeaths() {
        eliminate("SoloOne", "SoloOne");
        then(5, () -> {
            check(!inside("SoloOne") && !InBetweenFinalDeath.hasFinalDied(player("SoloOne")),
                    "without the credits switch an elimination is a normal final death");
            apply(new Setup().credits(true), true);
        });
        eliminate("SoloOne", "SoloOne");
        then(1, () -> {
            check(inside("SoloOne") && instance("SoloOne").isFinalDeath(), "with credits on the eliminated player sees them");
            instance("SoloOne").age = InBetweenFinalDeath.EXIT - 2;
        });
        then(40, () -> {
            check(!inside("SoloOne"), "the credits end");
            check(player("SoloOne").isSpectator(), "the eliminated player returns to spectating");
            apply(new Setup(), true);
            disconnect("SoloOne");
        });
    }

    private void planSharedChoice() {
        then(20, () -> apply(new Setup().bond(true), true));
        join("PairOne");
        join("PairTwo");
        then(60, () -> check(custom().isBonded(id("PairOne")), "the pair is bonded"));

        die("PairOne", 0, "PairOne", "PairTwo");
        then(1, () -> {
            checkShared("a death puts both soulmates in one visit");
            standInRing("PairOne", 0);
            standInRing("PairTwo", 1);
        });
        then(120, () -> {
            check(inside("PairOne") && inside("PairTwo"), "different rings keep both inside");
            check(owned("PairOne") == 0 && owned("PairTwo") == 0, "different rings grant nothing");
            picked = ringAbility("PairOne", 0);
            healthBefore = player("PairOne").getMaxHealth();
            standInRing("PairOne", 0);
            standInRing("PairTwo", 0);
        });
        then(140, () -> {
            check(!inside("PairOne") && !inside("PairTwo"), "an agreed ring takes both out");
            check(has("PairOne", picked) && has("PairTwo", picked), "both soulmates get the picked ability");
            check(owned("PairOne") == 1 && owned("PairTwo") == 1, "it is granted once");
            check(player("PairOne").getMaxHealth() == player("PairTwo").getMaxHealth(), "each pays the same heart cost");
            System.out.println("Heart cost " + (player("PairOne").getMaxHealth() - healthBefore));
        });

        die("PairOne", 0, "PairOne", "PairTwo");
        then(1, () -> {
            checkShared("second shared visit");
            custom().onSharedCommit(List.of(), id("PairOne"), InBetweenChoice.empty());
        });
        then(40, () -> {
            check(!inside("PairOne") && !inside("PairTwo"), "a visit left closed by a failed exit is retried");
            check(owned("PairOne") == 0 && owned("PairTwo") == 0, "the retry grants nothing");
            check(!custom().sharesVisit(id("PairOne")), "the visit is gone");
        });
    }

    private void planSharedTrivia() {
        die("PairOne", BEFORE_TRIVIA_DEATH, "PairOne", "PairTwo");
        spawnTriviaBot("PairOne");
        then(1, () -> {
            checkShared("shared trivia visit");
            check(triviaBots() == 1, "one bot for the pair");
            openQuestion("PairOne", "PairOne");
            openQuestion("PairOne", "PairTwo");
            answer("PairOne", correct("PairOne"));
            answer("PairTwo", wrong("PairOne"));
            check(!bot("PairOne").submittedAnswer(), "mismatched answers resolve nothing");
            answer("PairTwo", correct("PairOne"));
            check(bot("PairOne").submittedAnswer(), "a revised matching answer resolves");
        });
        then(5, () -> {
            custom().cancelVisit(player("PairOne"));
            check(!inside("PairOne") && !inside("PairTwo"), "cancelling a visit releases both");
        });

        die("PairOne", BEFORE_TRIVIA_DEATH, "PairOne", "PairTwo");
        spawnTriviaBot("PairOne");
        then(1, () -> {
            openQuestion("PairOne", "PairOne");
            openQuestion("PairOne", "PairTwo");
            answer("PairTwo", correct("PairOne"));
            disconnect("PairTwo");
        });
        then(40, () -> {
            check(inside("PairOne") && custom().sharesVisit(id("PairOne")), "the visit waits for a disconnected soulmate");
            answer("PairOne", correct("PairOne"));
            check(!bot("PairOne").submittedAnswer(), "nothing commits while a soulmate is away");
            standInRing("PairOne", 0);
        });
        then(120, () -> check(inside("PairOne") && owned("PairOne") == 0, "a lone soulmate cannot commit a ring"));
        join("PairTwo");
        then(40, () -> {
            checkShared("the returning soulmate rejoins the visit");
            answer("PairOne", correct("PairOne"));
            check(bot("PairOne").submittedAnswer(), "the answer given before the disconnect still counts");
        });
        then(20, () -> custom().cancelVisit(player("PairOne")));

        die("PairOne", BEFORE_TRIVIA_DEATH, "PairOne", "PairTwo");
        spawnTriviaBot("PairOne");
        then(1, () -> {
            custom().cancelVisitTrivia(player("PairOne"));
            check(!InBetweenTriviaManager.blocksExit(instance("PairOne")), "cancelling the bot opens the exit");
            check(!custom().sharedTriviaPending(id("PairOne")), "no bot comes back");
            check(inside("PairOne") && owned("PairOne") == 0, "cancelling the bot gives no reward");
        });
        then(40, () -> {
            check(triviaBots() == 0, "the cancelled bot stays away");
            custom().cancelVisit(player("PairOne"));
        });
    }

    private void planSharedCooldown() {
        then(20, () -> {
            fresh("PairOne");
            fresh("PairTwo");
            AbilityManager.addAbility(player("PairOne"), Abilities.SECOND_WIND, false);
            AbilityManager.addAbility(player("PairTwo"), Abilities.SECOND_WIND, false);
        });
        then(20, () -> {
            var source = player("PairOne").damageSources().generic();
            check(AbilityManager.preventHealthLoss(player("PairOne"), source, 1), "one soulmate uses Second Wind");
            check(!AbilityManager.preventHealthLoss(player("PairTwo"), source, 1), "the other soulmate's cooldown is spent");
        });
    }

    private void planSummon() {
        then(20, () -> {
            fresh("PairOne");
            fresh("PairTwo");
            SummonAbility.addWaitingPlayer(id("PairTwo"), SummonAbility.SummonType.CHERRY);
            check(SummonAbility.getFirstWaitingPlayer() == null, "a bonded player cannot be summoned");
            SummonAbility.removeWaitingPlayer(id("PairTwo"));
            SummonAbility.addWaitingPlayer(id("PairThird"), SummonAbility.SummonType.CHERRY);
        });
        join("PairThird");
        then(20, () -> {
            AbilityManager.addAbility(player("PairOne"), Abilities.SUMMON, false);
            AbilityManager.addAbility(player("PairTwo"), Abilities.SUMMON, false);
        });
        then(20, () -> summon("PairOne"));
        then(20, () -> {
            check(SummonAbility.getUUIDOrSummonerUUID(id("PairThird")).equals(id("PairOne")), "the third player is linked");
            SummonAbility.addWaitingPlayer(id("PairFour"), SummonAbility.SummonType.CHERRY);
        });
        join("PairFour");
        then(20, () -> {
            summon("PairTwo");
            check(!SummonAbility.isSummoned(id("PairFour")), "the pair has one Summon between them");
            AbilityManager.addAbility(player("PairThird"), Abilities.SUMMON, false);
        });
        then(20, () -> {
            summon("PairThird");
            check(!SummonAbility.isSummoned(id("PairFour")), "the summoned player cannot summon");
            SummonAbility.removeWaitingPlayer(id("PairFour"));
            disconnect("PairFour");
        });

        then(SUMMON_ARRIVAL, () -> {});
        kill("PairOne", "PairOne", "PairTwo", "PairThird");
        then(40, () -> {
            check(inside("PairThird") && instance("PairThird") == instance("PairOne"), "the group of three shares the visit");
            custom().cancelVisit(player("PairOne"));
            check(!inside("PairThird"), "the third player leaves with the pair");
        });
        then(20, () -> LifeSeries.currentSession.sessionEnd());
        then(20, () -> {
            check(!SummonAbility.isSummoned(id("PairThird")), "session end releases the summon");
            check(player("PairThird").isSpectator(), "the released player waits as a spectator");
            check(LifeSeries.currentSession.sessionStart(), "next session starts");
        });
        // The summoner keeps their Summon and the same player waits for it
        then(40, () -> reset(player("PairOne"), 4));
        then(20, () -> summon("PairOne"));
        then(20, () -> check(SummonAbility.isSummoned(id("PairThird")), "Summon works again next session"));

        then(SUMMON_ARRIVAL, () -> {});
        kill("PairOne", "PairOne", "PairTwo", "PairThird");
        then(40, () -> {
            apply(new Setup().bond(true).inBetween(false).abilities(false), true);
            check(!inside("PairOne") && !inside("PairTwo") && !inside("PairThird"),
                    "disabling Earned Abilities and the In-Between releases every visitor");
        });
        then(20, () -> {
            check(!SummonAbility.isSummoned(id("PairThird")) && player("PairThird").isSpectator(),
                    "disabling releases the summon");
            SummonAbility.removeWaitingPlayer(id("PairThird"));
            disconnect("PairThird");
            apply(new Setup().bond(true), true);
        });
    }

    private void planSessionEnd() {
        then(60, () -> {
            fresh("PairOne");
            fresh("PairTwo");
        });
        die("PairOne", 0, "PairOne", "PairTwo");
        then(1, () -> LifeSeries.currentSession.sessionEnd());
        then(20, () -> {
            checkShared("the visit stays open past session end");
            picked = ringAbility("PairOne", 0);
            standInRing("PairOne", 0);
            standInRing("PairTwo", 0);
        });
        then(140, () -> {
            check(!inside("PairOne") && !inside("PairTwo"), "the visit can be finished after the session");
            check(has("PairOne", picked) && has("PairTwo", picked), "and still grants both");
            check(LifeSeries.currentSession.sessionStart(), "session starts again");
        });
    }

    private void planEliminatedSoulmate() {
        then(40, () -> {
            apply(new Setup().bond(true).credits(true), true);
        });
        eliminate("PairOne", "PairOne", "PairTwo");
        then(10, () -> {
            check(inside("PairOne") && inside("PairTwo"), "both eliminated soulmates see credits");
            check(instance("PairOne") != instance("PairTwo") && !custom().sharesVisit(id("PairOne")),
                    "each gets their own credits, not a shared visit");
            instance("PairOne").age = InBetweenFinalDeath.EXIT - 2;
            instance("PairTwo").age = InBetweenFinalDeath.EXIT - 2;
        });
        then(60, () -> {
            apply(new Setup().bond(true), true);
            fresh("PairOne");
            LifeSeries.livesManager.setPlayerLives(player("PairTwo"), 0);
        });

        die("PairOne", 0, "PairOne");
        then(20, () -> {
            check(inside("PairOne") && !custom().sharesVisit(id("PairOne")), "an eliminated soulmate leaves a solo visit");
            standInRing("PairOne", 0);
        });
        then(120, () -> {
            check(!inside("PairOne") && owned("PairOne") == 1, "the survivor picks alone");
            disconnect("PairTwo");
        });

        die("PairOne", 1, "PairOne");
        then(20, () -> {
            check(inside("PairOne") && !custom().sharesVisit(id("PairOne")), "also when the eliminated soulmate is offline");
            custom().cancelVisit(player("PairOne"));
        });
        join("PairTwo");
        then(20, () -> fresh("PairTwo"));
    }

    private void planRestart() {
        then(40, () -> fresh("PairOne"));
        die("PairOne", BEFORE_TRIVIA_DEATH, "PairOne", "PairTwo");
        spawnTriviaBot("PairOne");
        then(1, () -> {
            checkShared("visit before the restart");
            openQuestion("PairOne", "PairOne");
            openQuestion("PairOne", "PairTwo");
            int correct = correct("PairOne");
            answer("PairOne", correct);
            Files.writeString(marker, correct + "\n" + custom().sharedQuestion(id("PairOne")).getQuestion(),
                    StandardCharsets.UTF_8);
        });
        then(5, () -> finish("CUSTOM_LIFE_IN_BETWEEN_STARTED"));
    }

    private void planRecovery() {
        join("PairOne");
        join("PairTwo");
        then(20, () -> {
            var saved = Files.readAllLines(marker, StandardCharsets.UTF_8);
            question = saved.get(1);
            check(LifeSeries.currentSession.statusPaused(), "session recovers paused");
            LifeSeries.currentSession.sessionPause();
        });
        then(80, () -> {
            checkShared("the visit survives a restart");
            check(question.equals(custom().sharedQuestion(id("PairOne")).getQuestion()), "with the same question");
            check(bot("PairOne") != null && triviaBots() == 1, "the bot comes back once");
            openQuestion("PairOne", "PairTwo");
            answer("PairTwo", Integer.parseInt(Files.readAllLines(marker, StandardCharsets.UTF_8).get(0)));
            check(bot("PairOne").submittedAnswer(), "the answer given before the restart was kept");
        });
        then(20, () -> {
            custom().cancelVisit(player("PairOne"));
            LifeSeries.currentSession.sessionEnd();
        });
        planFinalLife();
        then(5, () -> finish("CUSTOM_LIFE_IN_BETWEEN_RECOVERED"));
    }

    private void planFinalLife() {
        then(20, () -> {
            check(SeasonChanger.changeSeasonTo(Seasons.FINAL_LIFE), "switch to Final Life");
            seasonSwitched = true;
            LifeSeries.seasonConfig.SESSION_START_COUNTDOWN.set(false);
            check(LifeSeries.currentSession.sessionStart(), "Final Life session starts");
        });
        then(40, () -> {
            freshFinalLife("PairOne");
            freshFinalLife("PairTwo");
            SummonAbility.addWaitingPlayer(id("PairTwo"), SummonAbility.SummonType.CHERRY);
            AbilityManager.addAbility(player("PairOne"), Abilities.SUMMON, false);
        });
        then(20, () -> summon("PairOne"));
        then(460, () -> check(SummonAbility.isSummoned(id("PairTwo")), "Final Life Summon links the waiting player"));
        kill("PairOne", "PairOne", "PairTwo");
        then(40, () -> {
            check(inside("PairOne") && instance("PairTwo") == instance("PairOne"), "the Final Life pair shares the visit");
            picked = ringAbility("PairOne", 0);
            standInRing("PairOne", 0);
        });
        then(140, () -> {
            check(!inside("PairOne") && !inside("PairTwo"), "the Final Life summoner picks alone and both leave");
            check(has("PairOne", picked) && !has("PairTwo", picked), "only the summoner gets the Final Life ability");
        });
    }

    private void join(String name) {
        then(1, () -> {
            connect(name);
            awaitLoaded(name, 15);
        });
    }

    /** Runs ahead of the planned steps until the client has finished joining. */
    private void awaitLoaded(String name, int attempts) {
        steps.addFirst(new Step(20, () -> {
            var player = player(name);
            if (player == null || !player.connection.hasClientLoaded()) {
                check(attempts > 0, "client joins: " + name);
                awaitLoaded(name, attempts - 1);
                return;
            }
            if (LifeSeries.livesManager.getPlayerLives(player) == null) LifeSeries.livesManager.setPlayerLives(player, 4);
        }));
    }

    /** Kills one player, then respawns everyone the death took with them. */
    private void die(String name, int deathsBefore, String... dead) {
        then(20, () -> {
            for (String each : dead) {
                fresh(each);
                custom().setDeaths(player(each), deathsBefore);
            }
        });
        kill(name, dead);
    }

    /** Kills a player while they and everyone going with them are on their last life. */
    private void eliminate(String name, String... dead) {
        then(20, () -> {
            for (String each : dead) {
                fresh(each);
                custom().setDeaths(player(each), 0);
                LifeSeries.livesManager.setPlayerLives(player(each), 1);
            }
        });
        kill(name, dead);
    }

    private void kill(String name, String... dead) {
        then(20, () -> {
            var player = player(name);
            player.hurtServer(player.level(), player.damageSources().genericKill(), 1000);
        });
        then(5, () -> respawn(dead));
        then(5, () -> respawn(dead));
        then(30, () -> {});
    }

    private void respawn(String... names) {
        for (String name : names) {
            var player = player(name);
            if (player == null || player.isAlive()) continue;
            player.connection.handleClientCommand(
                    new ServerboundClientCommandPacket(ServerboundClientCommandPacket.Action.PERFORM_RESPAWN));
        }
    }

    private void fresh(String name) {
        var player = player(name);
        if (InBetweenManager.isInInBetween(player)) custom().cancelVisit(player);
        if (SummonAbility.isSummoned(player.getUUID())) {
            reset(player(name), 4);
            return;
        }
        AbilityManager.clearAbilities(player(name));
        reset(player(name), 4);
    }

    private void freshFinalLife(String name) {
        AbilityManager.clearAbilities(player(name));
        reset(player(name), 4);
        InBetweenManager.setDeaths(player(name), 0);
    }

    private void reset(ServerPlayer player, int lives) {
        player.setGameMode(GameType.SURVIVAL);
        LifeSeries.livesManager.setPlayerLives(player, lives);
        player.setHealth(player.getMaxHealth());
    }

    private void spawnTriviaBot(String name) {
        then(5, () -> {
            var instance = instance(name);
            instance.loadedTicks = InBetweenTriviaManager.INTRO_DELAY;
            instance.triviaTicks = InBetweenTriviaManager.LIGHTS_ON - 1;
        });
        then(5, () -> instance(name).triviaTicks = InBetweenTriviaManager.BOT_SPAWN - 1);
        then(10, () -> {
            var instance = instance(name);
            check(bot(name) != null, "Trivia Bot arrives for " + name);
        });
    }

    private void openQuestion(String owner, String answerer) {
        bot(owner).triviaHandler.startTrivia(player(answerer));
    }

    private void answer(String name, int answer) {
        InBetweenTriviaManager.handleAnswer(player(name), answer);
    }

    private TriviaBot bot(String owner) {
        return InBetweenTriviaManager.bots.get(instance(owner).playerUUID);
    }

    private int correct(String owner) {
        return bot(owner).triviaHandler.question.getCorrectAnswers().get(0);
    }

    private int wrong(String owner) {
        var asked = bot(owner).triviaHandler.question;
        for (int i = 0; i < asked.getAnswers().size(); i++) {
            if (!asked.isCorrectAnswer(i)) return i;
        }
        throw new AssertionError("question has no wrong answer");
    }

    private long triviaBots() {
        var level = InBetweenManager.getLevel();
        var area = new AABB(-100000, -64, -100000, 100000, 400, 100000);
        return level
                .getEntitiesOfClass(TriviaBot.class, area)
                .stream()
                .filter(bot -> !bot.isRemoved())
                .count();
    }

    private void standInRing(String name, int ring) {
        var instance = instance(name);
        Vec3 center = instance.choiceManager.getChoiceCenters().get(ringIndex(instance, ring));
        LevelUtils.teleport(player(name), instance.level, center, 0, 0);
    }

    private Abilities ringAbility(String name, int ring) {
        var instance = instance(name);
        return instance.choiceManager.choices.get(ringIndex(instance, ring)).ability().ability();
    }

    /** The position of the nth ring that offers an ability. */
    private static int ringIndex(InBetweenInstance instance, int ring) {
        var choices = instance.choiceManager.choices;
        int found = 0;
        for (int i = 0; i < choices.size(); i++) {
            if (choices.get(i).isEmpty()) continue;
            if (found++ == ring) return i;
        }
        throw new AssertionError("no ring " + ring + " among " + choices.size());
    }

    private void summon(String name) {
        var ability = (SummonAbility) AbilityManager.getAbility(player(name), Abilities.SUMMON);
        check(ability != null, name + " holds Summon");
        ability.trigger(player(name));
    }

    private void checkShared(String label) {
        check(inside("PairOne") && inside("PairTwo")
                && custom().sharesVisit(id("PairOne"))
                && instance("PairOne") == instance("PairTwo"), label);
    }

    private InBetweenInstance instance(String name) {
        return InBetweenManager.getInstance(player(name));
    }

    private boolean inside(String name) {
        return InBetweenManager.isInInBetween(player(name));
    }

    private int owned(String name) {
        return AbilityManager.getPlayerAbilities(player(name)).size();
    }

    private boolean has(String name, Abilities ability) {
        return AbilityManager.hasStoredAbility(player(name), ability);
    }

    private ServerPlayer player(String name) {
        return server.getPlayerList().getPlayerByName(name);
    }

    private static UUID id(String name) {
        return UUID.nameUUIDFromBytes(("OfflinePlayer:" + name).getBytes(StandardCharsets.UTF_8));
    }

    private static CustomLife custom() {
        return (CustomLife) LifeSeries.currentSeason;
    }

    private void apply(Setup setup, boolean accepted) throws Exception {
        var profiles = CustomLifeProfileConfig.profiles(server);
        var profile = setup.profile();
        long revision = profiles.read().map(CustomLifeProfileStore.SavedProfile::revision).orElse(0L);
        try {
            CustomLifeProfileConfig.stagedProfile(server).save(new CustomLifeProfileStore.SavedProfile(1, profile));
            server.getCommands().performPrefixedCommand(server.createCommandSourceStack(),
                    "custom-life profile apply " + revision);
        } catch (Exception failure) {
            if (accepted) throw failure;
        }
        boolean applied = profiles.read().map(saved -> saved.profile().equals(profile)).orElse(false);
        check(applied == accepted, accepted ? "profile applied" : "the In-Between requires Earned Abilities");
    }

    private void disconnect(String name) {
        clients.remove(name).disconnect(Component.literal("Probe"));
    }

    /** A client with the mod answers MatLib's login query with its installed mods. Without the mod it answers nothing. */
    private static ServerboundCustomQueryAnswerPacket loginAnswer(ClientboundCustomQueryPacket query, boolean modded) {
        if (!modded || !query.payload().id().toString().equals("matlib:preloginpacket")) {
            return new ServerboundCustomQueryAnswerPacket(query.transactionId(), null);
        }

        var installed = MatLibNetworkHandlerCommon.getHandshakePayload();
        return new ServerboundCustomQueryAnswerPacket(query.transactionId(), buffer -> {
            buffer.writeBoolean(true);
            for (var values : List.of(installed.modIds(), installed.modVersions(), installed.modReadableNames())) {
                buffer.writeInt(values.size());
                values.forEach(buffer::writeUtf);
            }
        });
    }

    private void connect(String name) {
        var address = new InetSocketAddress("127.0.0.1", server.getPort());
        Connection connection = Connection.connectToServer(address, EventLoopGroupHolder.remote(false), null);
        clients.put(name, connection);
        connection.initiateServerboundPlayConnection(ServerConnectionDetails.plain(address),
                listener(ClientLoginPacketListener.class, (method, packet) -> {
                    if (method.equals("handleCustomQuery")) {
                        var query = (ClientboundCustomQueryPacket) packet;
                        connection.send(loginAnswer(query, true));
                    }
                    if (method.equals("handleEnableOptions")) {
                        connection.send(ServerboundOptionsAppliedPacket.INSTANCE);
                    }
                    if (method.equals("handleCompression")) {
                        int threshold = ((ClientboundSetupCompressionPacket) packet).compressionThreshold();
                        connection.setupCompression(threshold, false);
                    }
                    if (method.equals("handleLoginFinished")) {
                        connection.setupInboundProtocol(ConfigurationProtocols.CLIENTBOUND,
                                listener(ClientConfigurationPacketListener.class, (configurationMethod, configurationPacket) -> {
                                    switch (configurationMethod) {
                                        case "handleSelectKnownPacks" -> connection.send(new ServerboundSelectKnownPacks(List.of()));
                                        case "handleConfigurationFinished" -> enterPlay(connection);
                                        case "handleKeepAlive" -> connection.send(new ServerboundKeepAlivePacket(
                                                ((ClientboundKeepAlivePacket) configurationPacket).getId()));
                                        default -> { }
                                    }
                                }));
                        connection.send(ServerboundLoginAcknowledgedPacket.INSTANCE);
                        connection.setupOutboundProtocol(ConfigurationProtocols.SERVERBOUND);
                        connection.send(new ServerboundClientInformationPacket(ClientInformation.createDefault()));
                    }
                }));
        connection.send(new ServerboundHelloPacket(name, id(name)));
    }

    private void enterPlay(Connection connection) {
        var decorator = RegistryFriendlyByteBuf.decorator(server.registryAccess());
        connection.setupInboundProtocol(GameProtocols.CLIENTBOUND_TEMPLATE.bind(decorator),
                listener(ClientGamePacketListener.class, (method, packet) -> {
                    switch (method) {
                        case "handleLogin", "handleRespawn" -> connection.send(new ServerboundPlayerLoadedPacket());
                        case "handleMovePlayer" -> {
                            var teleport = (ClientboundPlayerPositionPacket) packet;
                            var pos = teleport.change().position();
                            connection.send(new ServerboundAcceptTeleportationPacket(teleport.id(),
                                    pos.x, pos.y, pos.z, teleport.change().yRot(), teleport.change().xRot()));
                        }
                        case "handleKeepAlive" -> connection.send(
                                new ServerboundKeepAlivePacket(((ClientboundKeepAlivePacket) packet).getId()));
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

    private void finish(String result) {
        System.out.println(result);
        stop();
    }

    private void stop() {
        clients.values().forEach(connection -> connection.disconnect(Component.literal("Probe finished")));
        server.halt(false);
    }

    private static void check(boolean passed, String label) {
        if (!passed) throw new AssertionError(label);
        System.out.println("CHECK " + label);
    }

    private void then(int ticks, Checked task) {
        steps.add(new Step(ticks, task));
    }

    private void runNext() {
        var step = steps.poll();
        if (step == null) return;
        TaskScheduler.schedulePriorityTask(step.ticks(), () -> {
            try {
                step.task().run();
                if (seasonSwitched) resumeAfterSeasonSwitch();
                else runNext();
            } catch (Throwable failure) {
                System.out.println("CUSTOM_LIFE_IN_BETWEEN_FAILED");
                failure.printStackTrace();
                stop();
            }
        });
    }

    /** A season switch clears the scheduler while this step is still in it, so the next one is queued from outside. */
    private void resumeAfterSeasonSwitch() {
        seasonSwitched = false;
        CompletableFuture
                .delayedExecutor(3, TimeUnit.SECONDS)
                .execute(() -> server.execute(this::runNext));
    }

    /** The profile a step applies. */
    private static final class Setup {
        private boolean abilities = true;
        private boolean inBetween = true;
        private boolean trivia = true;
        private boolean credits;
        private boolean bond;

        Setup abilities(boolean value) {
            abilities = value;
            return this;
        }

        Setup inBetween(boolean value) {
            inBetween = value;
            return this;
        }

        Setup trivia(boolean value) {
            trivia = value;
            return this;
        }

        Setup credits(boolean value) {
            credits = value;
            return this;
        }

        Setup bond(boolean value) {
            bond = value;
            return this;
        }

        CustomLifeProfile profile() {
            var selection = new HashMap<String, TwistOwnership>();
            var settings = new HashMap<String, Map<String, CustomLifeProfile.SettingValue>>();
            selection.put("count_based_lives", TwistOwnership.PERSISTENT);
            selection.put(TRIVIA, TwistOwnership.PERSISTENT);
            selection.put(ABILITIES, abilities ? TwistOwnership.PERSISTENT : TwistOwnership.DISABLED);
            selection.put(IN_BETWEEN, inBetween ? TwistOwnership.PERSISTENT : TwistOwnership.DISABLED);
            selection.put(SOULMATES, bond ? TwistOwnership.PERSISTENT : TwistOwnership.DISABLED);
            settings.put(TRIVIA, Map.of(
                    "scheduled", new CustomLifeProfile.Flag(false),
                    "nighttime", new CustomLifeProfile.Flag(false),
                    IN_BETWEEN, new CustomLifeProfile.Flag(trivia)));
            settings.put(IN_BETWEEN, Map.of("end_credits", new CustomLifeProfile.Flag(credits)));
            settings.put(SOULMATES, Map.of(
                    "assign_seconds", new CustomLifeProfile.WholeNumber(0),
                    "share_lives", new CustomLifeProfile.Flag(false)));
            return new CustomLifeProfile(1, "in-between-probe", new TwistSelection(selection),
                    new CustomLifeProfile.Rotation(false, 0), settings);
        }
    }

    private record Step(int ticks, Checked task) {}

    private interface Checked {
        void run() throws Exception;
    }

    private interface PacketHandler {
        void handle(String method, Object packet);
    }
}
