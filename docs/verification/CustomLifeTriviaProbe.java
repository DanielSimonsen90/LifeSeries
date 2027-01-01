package net.mat0u5.lifeseries.events;

import com.mojang.authlib.GameProfile;
import net.mat0u5.lifeseries.LifeSeries;
import net.mat0u5.lifeseries.config.CustomLifeProfileConfig;
import net.mat0u5.lifeseries.seasons.season.finallife.FinalLifeConfig;
import net.mat0u5.lifeseries.entity.triviabot.TriviaBot;
import net.mat0u5.lifeseries.entity.triviabot.server.trivia.NiceLifeTriviaHandler;
import net.mat0u5.lifeseries.entity.triviabot.server.trivia.TriviaEncounter;
import net.mat0u5.lifeseries.entity.triviabot.server.trivia.WildLifeTriviaHandler;
import net.mat0u5.lifeseries.seasons.season.customlife.CustomLife;
import net.mat0u5.lifeseries.seasons.season.customlife.CustomLifeTriviaBots;
import net.mat0u5.lifeseries.seasons.season.customlife.CustomLifeVisits;
import net.mat0u5.lifeseries.seasons.season.finallife.inbetween.ability.Abilities;
import net.mat0u5.lifeseries.seasons.season.finallife.inbetween.ability.AbilityManager;
import net.mat0u5.lifeseries.seasons.season.nicelife.NiceLifeTriviaManager;
import net.mat0u5.lifeseries.seasons.season.secretlife.SecretKeeper;
import net.mat0u5.lifeseries.seasons.season.secretlife.TaskManager;
import net.mat0u5.lifeseries.seasons.season.secretlife.TaskTypes;
import net.mat0u5.lifeseries.seasons.season.wildlife.wildcards.wildcard.trivia.TriviaQuestion;
import net.mat0u5.lifeseries.seasons.twist.CustomLifeProfile;
import net.mat0u5.lifeseries.seasons.twist.CustomLifeProfileStore;
import net.mat0u5.lifeseries.seasons.twist.EncounterQueue;
import net.mat0u5.lifeseries.seasons.twist.PendingRewards;
import net.mat0u5.lifeseries.seasons.twist.TrialSource;
import net.mat0u5.lifeseries.seasons.twist.TwistOwnership;
import net.mat0u5.lifeseries.seasons.twist.TwistSelection;
import net.mat0u5.lifeseries.seasons.twist.VisitReward;
import net.mat0u5.lifeseries.utils.other.TaskScheduler;
import net.mat0u5.lifeseries.utils.player.PlayerUtils;
import net.mat0u5.matlib.utils.other.Time;
import net.minecraft.core.BlockPos;
import net.minecraft.network.Connection;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.network.protocol.game.ServerboundPlayerLoadedPacket;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ClientInformation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.CommonListenerCookie;
import net.minecraft.server.network.ServerGamePacketListenerImpl;
import net.minecraft.server.players.SleepStatus;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.storage.LevelResource;
import net.minecraft.world.phys.AABB;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Queue;
import java.util.UUID;

/** Run twice against one fresh Custom Life world: the second run checks restart recovery. */
final class CustomLifeTriviaProbe {
    private static final String ID = "trivia_bot";
    private static final String ABILITIES = "earned_abilities";
    private static final String SECRET_TASKS = "secret_tasks";
    private static final Queue<Step> STEPS = new ArrayDeque<>();

    static void start(MinecraftServer server) {
        var marker = server.getWorldPath(LevelResource.ROOT).resolve("trivia-probe.marker");

        then(40, () -> prepare(server));
        if (Files.exists(marker)) planRecovery(server);
        else planEncounters(server, marker);
        runNext(server);
    }

    private static void prepare(MinecraftServer server) {
        command(server, "forceload add -48 -48 48 48");
        SecretKeeper.successButtonPos = new BlockPos(0, 70, 0);
        SecretKeeper.rerollButtonPos = new BlockPos(1, 70, 0);
        SecretKeeper.failButtonPos = new BlockPos(2, 70, 0);
        SecretKeeper.itemSpawnerPos = new BlockPos(3, 70, 0);
        LifeSeries.seasonConfig.SESSION_START_COUNTDOWN.set(false);
    }

    private static void planEncounters(MinecraftServer server, Path marker) {
        then(5, () -> {
            apply(server, new Setup());
            command(server, "time set 1000");
            check(LifeSeries.currentSession.sessionStart(), "session starts");
            join(server, "TrivOne");
        });
        then(20, () -> {
            var times = visits().get(id("TrivOne"));
            check(times != null && !times.isEmpty(), "scheduled visits are planned");
            int next = times.peek() - LifeSeries.currentSession.getPassedTime().getTicks();
            LifeSeries.currentSession.passTime(Time.ticks(Math.max(0, next)));
        });
        then(20, () -> {
            check(bots(server, "TrivOne") == 1, "scheduled visit spawns a bot");
            command(server, "time set 18500");
            queue().add(id("TrivOne"), TriviaEncounter.NIGHTTIME);
            visits().values().forEach(Queue::clear);
        });
        then(20, () -> {
            check(entries("TrivOne").equals(List.of(TriviaEncounter.SCHEDULED, TriviaEncounter.NIGHTTIME)),
                    "second encounter queues behind the first and keeps its strategy");
            check(bots(server, "TrivOne") == 1, "one bot per player");
            answerCorrectly(server, "TrivOne");
            check(!saved().contains("SCHEDULED") && saved().contains("NIGHTTIME"),
                    "answered encounter is left out of the save");
        });
        then(240, () -> {
            check(held("TrivOne") == 1, "correct answer rolls a trial");
            command(server, "time set 1000");
            queue().remove(id("TrivOne"));
            queue().add(id("TrivOne"), TriviaEncounter.SCHEDULED);
            despawn("TrivOne");
        });
        then(20, () -> queue().add(id("TrivOne"), TriviaEncounter.SCHEDULED));
        then(40, () -> {
            if (bots(server, "TrivOne") == 0) queue().add(id("TrivOne"), TriviaEncounter.SCHEDULED);
        });
        then(20, () -> {
            check(bots(server, "TrivOne") == 1, "next encounter spawns");
            check(held("TrivOne") == 0, "new encounter ends the previous Trivia trial");
        });
        then(5, () -> {
            var player = player(server, "TrivOne");
            TaskManager.chooseTasks(List.of(player), TaskTypes.EASY);
            SecretKeeper.succeedTask(player, TaskTypes.EASY);
            check(held("TrivOne") == 1, "task success rolls a trial");
            AbilityManager.clearAbilities(player);
            apply(server, new Setup().trialPercent(0));
            custom().rollSecretTaskTrial(player);
            check(held("TrivOne") == 0, "zero chance gives nothing");
            apply(server, new Setup().abilities(false));
            custom().rollSecretTaskTrial(player);
            check(held("TrivOne") == 0, "no trial without Earned Abilities");
        });
        then(20, () -> answerCorrectly(server, "TrivOne"));
        then(240, () -> {
            check(held("TrivOne") == 0, "correct answer gives no trial without Earned Abilities");
            apply(server, new Setup());
        });
        then(20, () -> {
            var id = id("TrivOne");
            command(server, "time set 18500");
            queue().remove(id);
            despawn("TrivOne");
            queue().add(id, TriviaEncounter.NIGHTTIME);
            queue().add(id, TriviaEncounter.SCHEDULED);
            queue().add(id, TriviaEncounter.NIGHTTIME);
            queue().add(id, TriviaEncounter.SCHEDULED);
            apply(server, new Setup().nighttime(false));
        });
        then(20, () -> {
            check(entries("TrivOne").equals(List.of(TriviaEncounter.SCHEDULED, TriviaEncounter.SCHEDULED)),
                    "other strategy keeps its queue");
            check(bots(server, "TrivOne") == 1, "next enabled encounter starts");
        });
        then(5, () -> remove(server, "TrivOne"));
        then(30, () -> {
            check(entries("TrivOne").size() == 2, "offline player's encounters wait");
            check(bots(server, "TrivOne") == 0, "offline player has no bot");
            join(server, "TrivOne");
        });
        then(30, () -> {
            check(bots(server, "TrivOne") == 1, "returning player gets the bot back");
            join(server, "TrivDead");
            queue().add(id("TrivDead"), TriviaEncounter.SCHEDULED);
        });
        then(30, () -> {
            check(bots(server, "TrivDead") == 1, "bot for the player about to die");
            LifeSeries.livesManager.setPlayerLives(player(server, "TrivDead"), 0);
        });
        then(30, () -> {
            check(entries("TrivDead").isEmpty() && bots(server, "TrivDead") == 0,
                    "dead player's encounter is cancelled");
            remove(server, "TrivDead");
        });
        then(5, () -> {
            var player = player(server, "TrivOne");
            AbilityManager.clearAbilities(player);
            check(AbilityManager.grantTrial(player, Abilities.SPEED, TrialSource.TRIVIA_BOT), "trivia trial");
            check(AbilityManager.grantTrial(player, Abilities.HASTE, TrialSource.SECRET_TASK), "task trial");
            apply(server, new Setup().trivia(false));
        });
        then(30, () -> {
            var player = player(server, "TrivOne");
            check(bots(server, "TrivOne") == 0, "live disable removes the bot");
            check(!AbilityManager.hasStoredAbility(player, Abilities.SPEED), "disabled source loses its trials");
            check(AbilityManager.hasStoredAbility(player, Abilities.HASTE), "other source keeps its trial");
            check(held("TrivOne") == 1, "live disable gives no reward");
            AbilityManager.clearAbilities(player);
            apply(server, new Setup());
        });
        then(30, () -> check(entries("TrivOne").isEmpty() && bots(server, "TrivOne") == 0,
                "queue was cleared by the full disable"));

        planVisitCap(server);
        planNight(server);
        planNightReveal(server);
        planSessionEnd(server);
        planLatePenalty(server);
        planInterruptedRewards(server);
        then(10, () -> {
            command(server, "time set 1000");
            check(LifeSeries.currentSession.sessionStart(), "session restarts");
            join(server, "TrivTwo");
        });
        then(30, () -> {
            visits().values().forEach(Queue::clear);
            queue().add(id("TrivOne"), TriviaEncounter.SCHEDULED);
            queue().add(id("TrivTwo"), TriviaEncounter.SCHEDULED);
        });
        then(30, () -> {
            check(bots(server, "TrivOne") == 1 && bots(server, "TrivTwo") == 1, "both bots before restart");
            answerCorrectly(server, "TrivTwo");
            command(server, "time set 18500");
            queue().add(id("TrivOne"), TriviaEncounter.NIGHTTIME);
            setNightRunning(true);
        });
        then(5, () -> {
            Files.writeString(marker, "saved", StandardCharsets.UTF_8);
            finish(server, "CUSTOM_LIFE_TRIVIA_STARTED");
        });
    }

    private static void planNight(MinecraftServer server) {
        then(5, () -> {
            var player = player(server, "TrivOne");
            command(server, "setblock 8 99 8 minecraft:stone");
            command(server, "setblock 8 99 7 minecraft:stone");
            command(server, "setblock 8 100 7 minecraft:red_bed[facing=north,part=head]");
            command(server, "setblock 8 100 8 minecraft:red_bed[facing=north,part=foot]");
            visits().values().forEach(Queue::clear);
            player.startSleeping(new BlockPos(8, 100, 7));
            var counter = Player.class.getDeclaredField("sleepCounter");
            counter.setAccessible(true);
            counter.setInt(player, 100);

            check(custom().triviaOwnsNight(), "running session owns the night");
            check(!new SleepStatus().areEnoughDeepSleeping(0, List.of(player)), "sleepers cannot skip the night");
            LifeSeries.currentSession.sessionPause();
            check(!custom().triviaOwnsNight(), "paused session leaves the night alone");
            check(new SleepStatus().areEnoughDeepSleeping(0, List.of(player)), "sleepers can skip while paused");
            LifeSeries.currentSession.sessionPause();
            command(server, "time set 18500");
        });
        then(150, () -> {
            check(entries("TrivOne").equals(List.of(TriviaEncounter.NIGHTTIME)), "nighttime visit is queued");
            check(bots(server, "TrivOne") == 1, "nighttime bot arrives");
            check(CustomLifeTriviaBots.current().get(id("TrivOne")).santaBot(), "nighttime bot is the Santa bot");
            answerCorrectly(server, "TrivOne");
        });
        then(5, () -> despawn("TrivOne"));
        then(30, () -> {
            check(entries("TrivOne").isEmpty(), "visit is over");
            long time = server.overworld().getOverworldClockTime() % 24000L;
            check(time < 12000, "answering the visit ends the night, time " + time);
            player(server, "TrivOne").stopSleeping();
        });
        then(220, () -> {
            check(held("TrivOne") == 1, "correct nighttime answer rolls a trial");
            AbilityManager.clearAbilities(player(server, "TrivOne"));
        });
    }

    /** Stands in for a restart in the middle of a nighttime visit. */
    private static void setNightRunning(boolean value) throws Exception {
        var field = trivia().getClass().getDeclaredField("nightRunning");
        field.setAccessible(true);
        field.setBoolean(trivia(), value);
        LifeSeries.currentSession.saveTwistsNow();
    }

    private static void planVisitCap(MinecraftServer server) {
        then(10, () -> {
            visits().values().forEach(Queue::clear);
            var spent = visited();
            spent.put(id("TrivOne"), 1000);
            visits().put(id("TrivOne"), new ArrayDeque<>(List.of(0)));
        });
        then(20, () -> {
            check(entries("TrivOne").isEmpty(), "a player over the visit cap gets no more visits");
            check(saved().contains("\"visited\""), "visit counts are saved");
            visited().clear();
        });
    }

    /** Lets a nighttime visit run its whole reveal, finishing after the arrival window has closed. */
    private static void planNightReveal(MinecraftServer server) {
        then(5, () -> {
            command(server, "time set 1000");
            visits().values().forEach(Queue::clear);
            queue().add(id("TrivOne"), TriviaEncounter.NIGHTTIME);
        });
        then(20, () -> {
            check(entries("TrivOne").isEmpty(), "a waiting nighttime visit is dropped by morning");
            sleep(server, "TrivOne");
            join(server, "TrivAway");
            command(server, "time set 18500");
        });
        then(20, () -> {
            queue().add(id("TrivAway"), TriviaEncounter.NIGHTTIME);
            remove(server, "TrivAway");
        });
        then(130, () -> {
            answerCorrectly(server, "TrivOne");
            command(server, "time set 20500");
        });
        then(340, () -> check(
                CustomLifeTriviaBots.current().get(id("TrivOne")).triviaHandler instanceof NiceLifeTriviaHandler handler
                        && handler.currentState != NiceLifeTriviaHandler.BotState.VOTING,
                "a correct nighttime answer opens no vote"));
        then(600, () -> {
            check(bots(server, "TrivOne") == 0, "the bot leaves");
            long time = server.overworld().getOverworldClockTime() % 24000L;
            check(time < 12000, "a late visit still ends the night without the offline player, time " + time);
        });
        then(20, () -> {
            check(entries("TrivAway").isEmpty(), "the offline player's nighttime visit is dropped");
            player(server, "TrivOne").stopSleeping();
            AbilityManager.clearAbilities(player(server, "TrivOne"));
        });
    }

    /** A wrong answer given after the session has ended must not curse. */
    private static void planLatePenalty(MinecraftServer server) {
        then(10, () -> {
            command(server, "time set 1000");
            check(LifeSeries.currentSession.sessionStart(), "session starts for the late penalty");
        });
        then(20, () -> {
            visits().values().forEach(Queue::clear);
            queue().add(id("TrivOne"), TriviaEncounter.SCHEDULED);
        });
        then(30, () -> {
            var bot = open(server, "TrivOne");
            WildLifeTriviaHandler.cursedSliding.add(id("TrivOne"));
            LifeSeries.currentSession.sessionEnd();
            check(!WildLifeTriviaHandler.cursedSliding.contains(id("TrivOne")), "session end removes curses");
            check(!CustomLifeTriviaBots.current().allowsPenalty(bot), "a leftover bot gives no penalty");
            bot.triviaHandler.handleAnswer(wrongAnswer(bot));
        });
        then(260, () -> {
            checkNotCursed("TrivOne");
            despawn("TrivOne");
        });
    }

    /**
     * A trial queued before a disable is dropped, a reward that cannot be granted stays pending,
     * and replaying it closes only the visit that produced it.
     */
    private static void planInterruptedRewards(MinecraftServer server) {
        then(10, () -> {
            command(server, "time set 1000");
            AbilityManager.clearAbilities(player(server, "TrivOne"));
            check(LifeSeries.currentSession.sessionStart(), "session starts for the interrupted rewards");
        });
        then(20, () -> {
            visits().values().forEach(Queue::clear);
            queue().add(id("TrivOne"), TriviaEncounter.SCHEDULED);
        });
        then(30, () -> answerCorrectly(server, "TrivOne"));
        then(5, () -> apply(server, new Setup().trivia(false)));
        then(20, () -> apply(server, new Setup()));
        then(240, () -> {
            check(held("TrivOne") == 0, "trial queued before a disable is dropped");
            var player = player(server, "TrivOne");
            var rewards = (PendingRewards) read(read(custom(), "visits"), "rewards");
            check(rewards.add(List.of(player.getUUID()), Abilities.SPEED.name()), "reward is recorded");
            var enabled = FinalLifeConfig.get().ABILITY_SPEED_ENABLED;
            enabled.set(false);
            custom().deliverPendingReward(player);
            check(rewards.has(player.getUUID()), "reward for a disabled ability stays pending");
            enabled.set(true);
            custom().deliverPendingReward(player);
            check(!rewards.has(player.getUUID()) && AbilityManager.ownsAbility(player, Abilities.SPEED),
                    "pending reward is granted once the ability is back");
            AbilityManager.clearAbilities(player);
            checkReplayClosesOnlyItsVisit(player);
            despawn("TrivOne");
        });
        then(20, () -> {
            visits().values().forEach(Queue::clear);
            queue().add(id("TrivOne"), TriviaEncounter.SCHEDULED);
        });
        then(30, () -> answerCorrectly(server, "TrivOne"));
        then(5, () -> {
            apply(server, new Setup().trivia(false));
            apply(server, new Setup());
        });
        then(240, () -> {
            check(held("TrivOne") == 0, "trial queued before a disable in the same tick is dropped");
            despawn("TrivOne");
            LifeSeries.currentSession.sessionEnd();
        });
    }

    private static void checkReplayClosesOnlyItsVisit(ServerPlayer player) throws Exception {
        var visits = (CustomLifeVisits) read(custom(), "visits");
        var rewards = (PendingRewards) read(visits, "rewards");
        UUID id = player.getUUID();
        String earlier = new VisitReward(openVisit(visits, id), Abilities.SPEED.name()).encode();
        check(rewards.add(List.of(id), earlier), "reward of the earlier visit is recorded");
        custom().deliverPendingReward(player);
        check(visits.find(id).visit().closed(), "replaying a reward closes its own visit");

        AbilityManager.clearAbilities(player);
        check(rewards.add(List.of(id), earlier), "earlier reward is recorded again");
        openVisit(visits, id);
        custom().deliverPendingReward(player);
        check(!visits.find(id).visit().closed(), "replaying an earlier reward leaves a later visit open");
        check(AbilityManager.ownsAbility(player, Abilities.SPEED), "earlier reward is still granted");

        AbilityManager.clearAbilities(player);
        custom().onVisitLeft(id);
        custom().onVisitLeft(id("TrivTwo"));
    }

    private static UUID openVisit(CustomLifeVisits visits, UUID owner) throws Exception {
        var open = CustomLifeVisits.class.getDeclaredMethod("open", UUID.class, UUID.class);
        open.setAccessible(true);
        open.invoke(visits, owner, id("TrivTwo"));
        return visits.find(owner).visit().id();
    }

    private static int wrongAnswer(TriviaBot bot) {
        var question = bot.triviaHandler.question;
        for (int i = 0; i < question.getAnswers().size(); i++) {
            if (!question.isCorrectAnswer(i)) return i;
        }
        throw new AssertionError("question has no wrong answer");
    }

    private static void checkNotCursed(String name) {
        var cursed = List.of(
                WildLifeTriviaHandler.cursedSliding,
                WildLifeTriviaHandler.cursedRoboticVoicePlayers,
                WildLifeTriviaHandler.cursedGigantificationPlayers,
                WildLifeTriviaHandler.cursedHeartPlayers,
                WildLifeTriviaHandler.cursedMoonJumpPlayers);
        check(cursed.stream().noneMatch(players -> players.contains(id(name))), "no curse after session end");
    }

    private static void sleep(MinecraftServer server, String name) throws Exception {
        var player = player(server, name);
        player.startSleeping(new BlockPos(8, 100, 7));
        var counter = Player.class.getDeclaredField("sleepCounter");
        counter.setAccessible(true);
        counter.setInt(player, 100);
    }

    private static void planSessionEnd(MinecraftServer server) {
        then(10, () -> {
            join(server, "TrivTwo");
        });
        then(20, () -> {
            visits().values().forEach(Queue::clear);
            queue().add(id("TrivOne"), TriviaEncounter.SCHEDULED);
            queue().add(id("TrivOne"), TriviaEncounter.SCHEDULED);
            queue().add(id("TrivTwo"), TriviaEncounter.SCHEDULED);
        });
        then(30, () -> open(server, "TrivOne"));
        then(5, () -> {
            LifeSeries.currentSession.sessionEnd();
            check(bots(server, "TrivOne") == 1, "opened question survives the session end");
            check(bots(server, "TrivTwo") == 0, "unopened question is dropped");
        });
        then(30, () -> {
            check(bots(server, "TrivOne") == 1, "opened question is still there");
            answerCorrectly(server, "TrivOne");
        });
        then(240, () -> {
            check(held("TrivOne") == 1, "late answer is still rewarded");
            AbilityManager.clearAbilities(player(server, "TrivOne"));
            despawn("TrivOne");
        });
        then(30, () -> {
            check(bots(server, "TrivOne") == 0, "queued encounter was dropped");
            check(LifeSeries.currentSession.sessionStart(), "next session starts");
        });
        then(20, () -> {
            visits().values().forEach(Queue::clear);
            queue().add(id("TrivOne"), TriviaEncounter.SCHEDULED);
        });
        then(30, () -> {
            check(bots(server, "TrivOne") == 1, "first encounter of the next session spawns");
            open(server, "TrivOne");
            LifeSeries.currentSession.sessionEnd();
            check(LifeSeries.currentSession.sessionStart(), "session starts over an open question");
        });
        then(20, () -> {
            visits().values().forEach(Queue::clear);
            queue().add(id("TrivOne"), TriviaEncounter.SCHEDULED);
        });
        then(20, () -> answerCorrectly(server, "TrivOne"));
        then(240, () -> {
            AbilityManager.clearAbilities(player(server, "TrivOne"));
            despawn("TrivOne");
        });
        then(30, () -> {
            check(entries("TrivOne").size() == 1, "old question does not take the next encounter");
            check(bots(server, "TrivOne") == 1, "waiting encounter spawns after the old question");
            LifeSeries.currentSession.sessionEnd();
            remove(server, "TrivTwo");
        });
    }

    private static void planRecovery(MinecraftServer server) {
        then(5, () -> {
            join(server, "TrivOne");
            join(server, "TrivTwo");
            check(LifeSeries.currentSession.statusPaused(), "session recovers paused");
            LifeSeries.currentSession.sessionPause();
        });
        then(60, () -> {
            check(bots(server, "TrivOne") == 1, "unfinished encounter comes back with one bot");
            check(bots(server, "TrivTwo") == 0, "answered encounter is not replayed");
            check(entries("TrivTwo").isEmpty(), "answered encounter left the queue");
            check(!NiceLifeTriviaManager.currentQuestion.getQuestion().equals(TriviaQuestion.getDefault().getQuestion()),
                    "a running night has a real question after restart");
            LifeSeries.currentSession.getTwistRuntime().reload();
        });
        then(30, () -> {
            check(bots(server, "TrivOne") == 1, "reload keeps one bot");
            LifeSeries.currentSession.sessionEnd();
            finish(server, "CUSTOM_LIFE_TRIVIA_RECOVERED");
        });
    }

    private static void finish(MinecraftServer server, String marker) {
        removeAll(server);
        System.out.println(marker);
        server.halt(false);
    }

    private static void answerCorrectly(MinecraftServer server, String name) throws Exception {
        var bot = open(server, name);
        var question = bot.triviaHandler.question;
        CustomLifeTriviaBots.current().handleAnswer(player(server, name), question.getCorrectAnswers().get(0));
        check(bot.submittedAnswer(), "answer is accepted");
    }

    private static TriviaBot open(MinecraftServer server, String name) {
        var bot = CustomLifeTriviaBots.current().get(id(name));
        check(bot != null, "bot to open for " + name);
        bot.triviaHandler.startTrivia(player(server, name));
        check(CustomLifeTriviaBots.current().isAnswering(id(name)), "question is open");
        return bot;
    }

    private static void despawn(String name) {
        var bot = CustomLifeTriviaBots.current().get(id(name));
        if (bot != null) bot.serverData.despawn();
    }

    private static long bots(MinecraftServer server, String name) {
        var area = new AABB(-200, -64, -200, 200, 400, 200);
        return server
                .overworld()
                .getEntitiesOfClass(TriviaBot.class, area)
                .stream()
                .filter(bot -> !bot.isRemoved() && id(name).equals(bot.serverData.getBoundPlayerUUID()))
                .count();
    }

    private static long held(String name) {
        var player = PlayerUtils.getPlayer(id(name));
        return Arrays
                .stream(Abilities.values())
                .filter(ability -> ability != Abilities.EMPTY && AbilityManager.hasStoredAbility(player, ability))
                .count();
    }

    private static CustomLife custom() {
        return (CustomLife) LifeSeries.currentSeason;
    }

    private static Object trivia() throws Exception {
        return read(custom(), "trivia");
    }

    @SuppressWarnings("unchecked")
    private static Map<UUID, Integer> visited() throws Exception {
        return (Map<UUID, Integer>) read(trivia(), "visited");
    }

    @SuppressWarnings("unchecked")
    private static EncounterQueue<TriviaEncounter> queue() throws Exception {
        return (EncounterQueue<TriviaEncounter>) read(trivia(), "queue");
    }

    @SuppressWarnings("unchecked")
    private static Map<UUID, Queue<Integer>> visits() throws Exception {
        return (Map<UUID, Queue<Integer>>) read(trivia(), "visits");
    }

    private static List<TriviaEncounter> entries(String name) throws Exception {
        return queue().snapshot().getOrDefault(id(name), List.of());
    }

    private static String saved() {
        return LifeSeries.currentSession.getTwistRuntime().checkpoint().state().get(ID);
    }

    private static Object read(Object owner, String name) throws Exception {
        var field = owner.getClass().getDeclaredField(name);
        field.setAccessible(true);
        return field.get(owner);
    }

    private static void apply(MinecraftServer server, Setup setup) throws Exception {
        var profiles = CustomLifeProfileConfig.profiles(server);
        var profile = setup.profile();
        long revision = profiles.read().map(CustomLifeProfileStore.SavedProfile::revision).orElse(0L);
        CustomLifeProfileConfig.stagedProfile(server).save(new CustomLifeProfileStore.SavedProfile(1, profile));
        command(server, "custom-life profile apply " + revision);
        check(profiles.read().orElseThrow().profile().equals(profile), "profile applied");
    }

    private static void command(MinecraftServer server, String command) {
        server.getCommands().performPrefixedCommand(server.createCommandSourceStack(), command);
    }

    private static UUID id(String name) {
        return UUID.nameUUIDFromBytes(name.getBytes(StandardCharsets.UTF_8));
    }

    private static ServerPlayer player(MinecraftServer server, String name) {
        return server.getPlayerList().getPlayer(id(name));
    }

    private static void join(MinecraftServer server, String name) {
        if (player(server, name) != null) return;
        var profile = new GameProfile(id(name), name);
        var player = new ServerPlayer(server, server.overworld(), profile, ClientInformation.createDefault());
        player.connection = new ServerGamePacketListenerImpl(server, new Connection(PacketFlow.SERVERBOUND), player,
                CommonListenerCookie.createInitial(profile, false));
        player.connection.handleAcceptPlayerLoad(new ServerboundPlayerLoadedPacket());
        player.setPos(8.5, 100, 8.5);
        server.getPlayerList().getPlayers().add(player);
        server.getPlayerList().getPlayersByUUID().put(player.getUUID(), player);
        LifeSeries.livesManager.setPlayerLives(player, 4);
    }

    private static void remove(MinecraftServer server, String name) {
        var player = player(server, name);
        if (player == null) return;
        server.getPlayerList().getPlayers().remove(player);
        server.getPlayerList().getPlayersByUUID().remove(player.getUUID());
    }

    private static void removeAll(MinecraftServer server) {
        for (var player : new ArrayList<>(server.getPlayerList().getPlayers())) {
            if (player.getScoreboardName().startsWith("Triv")) remove(server, player.getScoreboardName());
        }
    }

    private static void check(boolean passed, String label) {
        if (!passed) throw new AssertionError(label);
        System.out.println("CHECK " + label);
    }

    private static void then(int ticks, Checked task) {
        STEPS.add(new Step(ticks, task));
    }

    private static void runNext(MinecraftServer server) {
        var step = STEPS.poll();
        if (step == null) return;
        TaskScheduler.schedulePriorityTask(step.ticks(), () -> {
            try {
                step.task().run();
                runNext(server);
            } catch (Throwable failure) {
                System.out.println("CUSTOM_LIFE_TRIVIA_FAILED");
                failure.printStackTrace();
                removeAll(server);
                server.halt(false);
            }
        });
    }

    /** The profile a step applies. Everything is on unless a step turns it off. */
    private static final class Setup {
        private boolean trivia = true;
        private boolean abilities = true;
        private boolean nighttime = true;
        private int trialPercent = 100;

        Setup trivia(boolean value) {
            trivia = value;
            return this;
        }

        Setup abilities(boolean value) {
            abilities = value;
            return this;
        }

        Setup nighttime(boolean value) {
            nighttime = value;
            return this;
        }

        Setup trialPercent(int value) {
            trialPercent = value;
            return this;
        }

        CustomLifeProfile profile() {
            var selection = new HashMap<String, TwistOwnership>();
            selection.put("count_based_lives", TwistOwnership.PERSISTENT);
            selection.put(SECRET_TASKS, TwistOwnership.PERSISTENT);
            selection.put(ABILITIES, abilities ? TwistOwnership.PERSISTENT : TwistOwnership.DISABLED);
            selection.put(ID, trivia ? TwistOwnership.PERSISTENT : TwistOwnership.DISABLED);
            var percent = new CustomLifeProfile.WholeNumber(trialPercent);
            return new CustomLifeProfile(1, "trivia-probe", new TwistSelection(selection),
                    new CustomLifeProfile.Rotation(false, 0),
                    Map.of(ID, Map.of("nighttime", new CustomLifeProfile.Flag(nighttime), "trial_percent", percent),
                            SECRET_TASKS, Map.of("trial_percent", percent)));
        }
    }

    private record Step(int ticks, Checked task) {}

    private interface Checked {
        void run() throws Exception;
    }
}
