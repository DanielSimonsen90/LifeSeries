package net.mat0u5.lifeseries.events;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.mojang.authlib.GameProfile;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import net.mat0u5.lifeseries.LifeSeries;
import net.mat0u5.lifeseries.command.GivelifeCommand;
import net.mat0u5.lifeseries.config.modifiable.ModifiableText;
import net.mat0u5.lifeseries.entity.triviabot.TriviaBot;
import net.mat0u5.lifeseries.entity.triviabot.server.trivia.NiceLifeTriviaHandler;
import net.mat0u5.lifeseries.entity.triviabot.server.trivia.WildLifeTriviaHandler;
import net.mat0u5.lifeseries.garden.GardenEventService;
import net.mat0u5.lifeseries.registries.MobRegistry;
import net.mat0u5.lifeseries.seasons.season.Seasons;
import net.mat0u5.lifeseries.seasons.season.aprilfools.simplelife.SimpleLife;
import net.mat0u5.lifeseries.seasons.season.doublelife.DoubleLife;
import net.mat0u5.lifeseries.seasons.season.finallife.FinalLifeConfig;
import net.mat0u5.lifeseries.seasons.season.finallife.inbetween.InBetweenManager;
import net.mat0u5.lifeseries.seasons.season.finallife.inbetween.ability.Abilities;
import net.mat0u5.lifeseries.seasons.season.finallife.inbetween.ability.AbilityManager;
import net.mat0u5.lifeseries.seasons.season.finallife.inbetween.ability.InBetweenChoice;
import net.mat0u5.lifeseries.seasons.season.finallife.inbetween.ability.abilities.SummonAbility;
import net.mat0u5.lifeseries.seasons.season.finallife.inbetween.trivia.InBetweenTriviaHandler;
import net.mat0u5.lifeseries.seasons.season.finallife.inbetween.trivia.InBetweenTriviaManager;
import net.mat0u5.lifeseries.seasons.season.limitedlife.LimitedLife;
import net.mat0u5.lifeseries.seasons.season.limitedlife.LimitedLifeLivesManager;
import net.mat0u5.lifeseries.seasons.season.nicelife.NiceLifeTriviaManager;
import net.mat0u5.lifeseries.seasons.season.nicelife.NiceLifeVotingManager;
import net.mat0u5.lifeseries.seasons.season.nicelife.NiceLife;
import net.mat0u5.lifeseries.seasons.season.secretlife.SecretKeeper;
import net.mat0u5.lifeseries.seasons.season.secretlife.TaskManager;
import net.mat0u5.lifeseries.seasons.season.secretlife.TaskTypes;
import net.mat0u5.lifeseries.seasons.season.wildlife.WildLifeConfig;
import net.mat0u5.lifeseries.seasons.season.wildlife.wildcards.WildcardManager;
import net.mat0u5.lifeseries.seasons.season.wildlife.wildcards.Wildcards;
import net.mat0u5.lifeseries.seasons.season.wildlife.wildcards.wildcard.Callback;
import net.mat0u5.lifeseries.seasons.season.wildlife.wildcards.wildcard.Hunger;
import net.mat0u5.lifeseries.seasons.season.wildlife.wildcards.wildcard.MobSwap;
import net.mat0u5.lifeseries.seasons.season.wildlife.wildcards.wildcard.TimeDilation;
import net.mat0u5.lifeseries.seasons.season.wildlife.wildcards.wildcard.sponsors.SponsorGames;
import net.mat0u5.lifeseries.seasons.season.wildlife.wildcards.wildcard.sponsors.SponsorMemory;
import net.mat0u5.lifeseries.seasons.season.wildlife.wildcards.wildcard.trivia.TriviaQuestionPacks;
import net.mat0u5.lifeseries.seasons.season.wildlife.wildcards.wildcard.trivia.TriviaWildcard;
import net.mat0u5.lifeseries.seasons.subin.SubInManager;
import net.mat0u5.lifeseries.seasons.util.SeasonChanger;
import net.mat0u5.lifeseries.utils.other.OtherUtils;
import net.mat0u5.lifeseries.utils.other.TaskScheduler;
import net.mat0u5.lifeseries.utils.world.WorldTickRate;
import net.mat0u5.matlib.utils.other.Time;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.npc.wanderingtrader.WanderingTrader;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.storage.LevelResource;

final class LegacyPresetProbe {
    static void start(MinecraftServer server) {
        TaskScheduler.schedulePriorityTask(2, () -> {
            OtherUtils.executeCommand("player LegacyOne spawn in survival");
            OtherUtils.executeCommand("player LegacyTwo spawn in survival");
            awaitPlayers(server, 180);
        });
    }

    private static void awaitPlayers(MinecraftServer server, int retries) {
        var one = server.getPlayerList().getPlayerByName("LegacyOne");
        var two = server.getPlayerList().getPlayerByName("LegacyTwo");
        if ((one == null || two == null) && retries > 0) {
            TaskScheduler.schedulePriorityTask(2, () -> awaitPlayers(server, retries - 1));
            return;
        }
        try {
            check(one != null && two != null, "fake players spawned");
            verifyPresetRoutingAndLinkedDeaths(server, one, two);
            // CLARIFICATION: the linked death respawns LegacyTwo as a new player object
            two = server.getPlayerList().getPlayerByName("LegacyTwo");
            verifySoulmateRecovery(one, two);
            verifyGardenSessions(server);
            verifyObjectiveActions();
            verifyLifeDeltas(one, two);
            verifyInheritedCountPresets(server, one, two);
            verifySociety(one, two);
            verifySecretTasks(one, two);
            verifyTrivia(server, one, two);
            verifyNiceLifeWeather(server);
            verifyAbilityGrants(one, two);
            verifySponsorDelivery(server, one, two);
            verifyWildcardCleanup(server);
        } catch (Throwable failure) {
            LifeSeries.LOGGER.error("LEGACY_PRESET_PROBE_FAILED", failure);
            server.halt(false);
        }
    }

    private static void verifyPresetRoutingAndLinkedDeaths(MinecraftServer server, ServerPlayer one, ServerPlayer two) {
        for (Seasons preset : Seasons.getSeasons()) {
            SeasonChanger.initializeSeason(preset);
            LifeSeries.seasonConfig.LIVES_SYSTEM_DISABLED.set(false);
            var lives = LifeSeries.livesManager;
            lives.createScoreboards();
            int score = preset == Seasons.LIMITED_LIFE ? 7201 : 3;
            lives.setScore("LegacyOffline", score);
            check(lives.getScoreLives("LegacyOffline") == score, "existing scoreboard read/write for " + preset);
            if (lives instanceof LimitedLifeLivesManager time) {
                check(time.chargeSecond(), "Limited Life charges at the first active tick");
                check(!time.chargeSecond(), "Limited Life waits before charging again");
                time.chargeOfflinePlayers();
                check(time.getScoreLives("LegacyOffline") == 7200, "offline timer deducts a second");
            }
            lives.resetAllPlayerLivesInner();
            check(lives.getScoreLives("LegacyOffline") == null, "score reset for " + preset);
            var bot = new TriviaBot(MobRegistry.TRIVIA_BOT, server.overworld());
            Class<?> expected = switch (preset) {
                case NICE_LIFE -> NiceLifeTriviaHandler.class;
                case FINAL_LIFE -> InBetweenTriviaHandler.class;
                default -> WildLifeTriviaHandler.class;
            };
            check(bot.triviaHandler.getClass() == expected, "Trivia Bot handler for " + preset);
            LifeSeries.LOGGER.info("LEGACY_PRESET_TESTED {}", preset);
        }

        SeasonChanger.initializeSeason(Seasons.DOUBLE_LIFE);
        LifeSeries.seasonConfig.LIVES_SYSTEM_DISABLED.set(false);
        LifeSeries.seasonConfig.ONLY_CHANGE_LIVES_IN_SESSION.set(false);
        LifeSeries.currentSeason.createScoreboards();
        LifeSeries.livesManager.setPlayerLives(one, 3, true);
        LifeSeries.livesManager.setPlayerLives(two, 3, true);
        var observer = new RecordingDoubleLife();
        LifeSeries.currentSeason = observer;
        var linkedDamage = new DamageSource(server.overworld().registryAccess()
                .lookupOrThrow(Registries.DAMAGE_TYPE).getOrThrow(DoubleLife.SOULMATE_DAMAGE));
        two.setLastHurtByPlayer(one, 100);
        observer.onPlayerDeath(two, linkedDamage);
        check(observer.creditedKills == 0, "linked damage does not credit a recent attacker");
        observer.onPlayerDeath(two, one.damageSources().playerAttack(one));
        check(observer.creditedKills == 1, "direct player damage gets one credited kill");
        DoubleLife.killSoulmate(one, two);
        check(LifeSeries.livesManager.getPlayerLives(one) == 3, "linked damage does not award a life");
        LifeSeries.LOGGER.info("LEGACY_LINKED_DEATH_TESTED");
    }

    private static void verifySoulmateRecovery(ServerPlayer one, ServerPlayer two) {
        SeasonChanger.initializeSeason(Seasons.DOUBLE_LIFE);
        var season = (DoubleLife) LifeSeries.currentSeason;
        season.initialize();
        var offline = new GameProfile(UUID.randomUUID(), "FormerPartner");
        season.setOfflineSoulmate(one.getUUID(), offline.id());
        season.saveSoulmates();
        var reloaded = new DoubleLife();
        LifeSeries.currentSeason = reloaded;
        reloaded.initialize();
        reloaded.loadSoulmates();
        check(offline.id().equals(reloaded.getSoulmateUUID(one.getUUID())), "saved pair retains offline partner");
        check(one.getUUID().equals(reloaded.getSoulmateUUID(offline.id())), "saved pair remains symmetric");
        var substitutes = SubInManager.subIns;
        var substitute = new SubInManager.SubIn(two.getGameProfile(), offline, 3);
        substitutes.add(substitute);
        try {
            check(reloaded.getSoulmate(one) == two, "online substitute resolves as partner");
            check(reloaded.getSoulmate(two) == one, "substitute resolves original partner");
        } finally {
            substitutes.remove(substitute);
        }
        check(reloaded.getSoulmate(one) == null, "original partner remains offline after substitution");
        LifeSeries.LOGGER.info("LEGACY_SOULMATE_RECOVERY_TESTED");
    }

    private static void verifyGardenSessions(MinecraftServer server) throws Exception {
        // A fresh server has the bundled questions but no custom Garden question pack.
        var questions = TriviaQuestionPacks.WILDLIFE_FOLDER;
        var gardenPack = questions.resolveSibling("trivia").resolve("packs").resolve("General Trivia");
        Files.createDirectories(gardenPack);
        for (String difficulty : List.of("easy", "normal", "hard")) {
            String name = difficulty + "-trivia.json";
            Files.copy(questions.resolve(name), gardenPack.resolve(name), StandardCopyOption.REPLACE_EXISTING);
        }

        for (String id : List.of("doublelife", "lastlife", "wildlife")) {
            SeasonChanger.initializeSeason(Seasons.getSeasonFromStringName(id));
            LifeSeries.currentSeason.initialize();
            LifeSeries.seasonConfig.SESSION_START_COUNTDOWN.set(false);
            GardenEventService.start(server.createCommandSourceStack(), id);
            check(LifeSeries.currentSession.statusStarted(), "Garden session started for " + id);
            check(GardenEventService.active(), "Garden lifecycle owns " + id);
            var one = server.getPlayerList().getPlayerByName("LegacyOne");
            var two = server.getPlayerList().getPlayerByName("LegacyTwo");
            var garden = GardenEventService.config();
            if (id.equals("lastlife")) {
                int lives = LifeSeries.livesManager.getPlayerLives(one);
                var preset = garden.sessions.get(id);
                check(lives == 10, "Garden Last Life starts with suspense lives");
                var rolled = LifeSeries.livesManager.getFinalRandomLives(List.of(one, two));
                check(rolled.size() == 2 && rolled.values().stream().allMatch(
                        value -> value >= preset.minimumLives && value <= preset.maximumLives),
                        "Garden Last Life rolls the configured range");
            }
            if (LifeSeries.currentSeason instanceof DoubleLife doubleLife) doubleLife.resetAllSoulmates();
            LifeSeries.livesManager.setPlayerLives(one, 3, true);
            LifeSeries.livesManager.setPlayerLives(two, 3, true);
            GardenEventService.rememberLocation(one);
            GardenEventService.rememberLocation(two);
            double originalBorder = server.overworld().getWorldBorder().getSize();
            GardenEventService.beginFinale();
            check(GardenEventService.finale(), "Garden finale begins for " + id);
            LifeSeries.currentSession.passTime(Time.ticks(20));
            GardenEventService.tick();
            check(server.overworld().getWorldBorder().getSize() < originalBorder, "Garden finale shrinks the border for " + id);
            int shrinkTicks = garden.sessions.get(id).finale.shrinkDurationMinutes * 1200 + 1;
            LifeSeries.currentSession.passTime(Time.ticks(shrinkTicks));
            GardenEventService.tick();
            check(server.overworld().getWorldBorder().getSize() <= garden.sessions.get(id).finale.minimumSize,
                    "Garden finale reaches the configured minimum border for " + id);
            if (LifeSeries.currentSeason instanceof DoubleLife doubleLife) {
                doubleLife.setOfflineSoulmate(one.getUUID(), two.getUUID());
            } else {
                LifeSeries.livesManager.setPlayerLives(two, 0, true);
            }
            GardenEventService.tick();
            check(!GardenEventService.active(), "winner or soulmate pair ends the Garden finale for " + id);
            LifeSeries.LOGGER.info("LEGACY_GARDEN_FINALE_TESTED {}", id);
            LifeSeries.currentSession.sessionEnd();
            check(!GardenEventService.active(), "Garden session ended for " + id);
            LifeSeries.LOGGER.info("LEGACY_GARDEN_TESTED {}", id);
        }
    }

    private static void verifyObjectiveActions() {
        SeasonChanger.initializeSeason(Seasons.THIRD_LIFE);
        LifeSeries.seasonConfig.BOOGEYMAN.set(true);
        LifeSeries.seasonConfig.SECRET_SOCIETY.set(true);
        LifeSeries.currentSeason.addSessionActions();
        check(LifeSeries.currentSession.getSessionActions().stream().anyMatch(a -> a.sessionMessage.equals(
                ModifiableText.SESSION_ACTION_BOOGEYMAN.getString())),
                "Boogeyman scheduled action exists");
        check(LifeSeries.currentSession.getSessionActions().stream().anyMatch(a -> a.sessionMessage.equals(
                ModifiableText.SESSION_ACTION_SOCIETY.getString())),
                "Secret Society scheduled action exists");

        SeasonChanger.initializeSeason(Seasons.PAST_LIFE);
        LifeSeries.seasonConfig.BOOGEYMAN.set(true);
        LifeSeries.seasonConfig.SECRET_SOCIETY.set(true);
        LifeSeries.currentSeason.addSessionActions();
        check(LifeSeries.currentSession.getSessionActions().isEmpty(), "Past Life waits for the executor choice");

        SeasonChanger.initializeSeason(Seasons.SECRET_LIFE);
        LifeSeries.currentSeason.addSessionActions();
        check(LifeSeries.currentSession.getSessionActions().stream().anyMatch(a -> a.sessionMessage.equals(
                ModifiableText.SESSION_ACTION_TASKS.getString())),
                "Secret Life schedules task assignment");
        LifeSeries.LOGGER.info("LEGACY_OBJECTIVES_TESTED");
    }

    private static void verifyAbilityGrants(ServerPlayer player, ServerPlayer partner) {
        SeasonChanger.initializeSeason(Seasons.FINAL_LIFE);
        var config = FinalLifeConfig.get();
        config.ABILITY_INVISIBILITY_ENABLED.set(true);
        config.ABILITY_SMOKE_SCREEN_ENABLED.set(true);
        config.ABILITY_SUMMON_ENABLED.set(true);
        var invisible = Abilities.INVISIBILITY;
        var smoke = Abilities.SMOKE_SCREEN;
        AbilityManager.clearAbilities(player);
        AbilityManager.addAbility(player, invisible, false);
        AbilityManager.addAbility(player, invisible, false);
        AbilityManager.addAbility(player, smoke, false);
        var granted = AbilityManager.getPlayerAbilities(player);
        check(granted.size() == 2, "duplicate grant was suppressed");
        check(granted.get(0).getTriggerSlot() == 0 && granted.get(1).getTriggerSlot() == 1, "grants receive unique keybinds");
        AbilityManager.saveStoredAbilities();
        AbilityManager.loadStoredAbilities();
        var loaded = AbilityManager.getPlayerAbilities(player);
        check(loaded.size() == 2 && loaded.get(0).getTriggerSlot() == 0 && loaded.get(1).getTriggerSlot() == 1,
                "grant order and keybinds survive a reload");
        AbilityManager.clearAbilities(player);
        LifeSeries.LOGGER.info("LEGACY_ABILITY_GRANTS_TESTED");
        LifeSeries.seasonConfig.ONLY_CHANGE_LIVES_IN_SESSION.set(false);
        LifeSeries.livesManager.setPlayerLives(player, 3, true);
        LifeSeries.livesManager.setPlayerLives(partner, 3, true);
        player.setGameMode(GameType.SURVIVAL);
        AbilityManager.addAbility(player, Abilities.SUMMON, false);
        var summon = (SummonAbility) AbilityManager.getAbility(player, Abilities.SUMMON);
        check(summon != null, "Summon grant is active");
        var savedSummon = new JsonObject();
        savedSummon.addProperty("summon_type", "CHERRY");
        savedSummon.addProperty("soulmate", partner.getUUID().toString());
        savedSummon.addProperty("summoned", true);
        summon.loadExtraData(savedSummon);
        check(SummonAbility.shouldShareLives(player, partner), "Summon resolves both players to one bond");
        var before = player.level().dimension();
        InBetweenManager.onPlayerDeath(player);
        LifeSeries.currentSeason.onPlayerRespawn(player);
        check(InBetweenManager.hasInBetweenInstance(player),
                "visit is registered");
        check(InBetweenManager.isInInBetween(player),
                "visit teleports the player to the dimension");
        check(InBetweenManager.getInstance(player) == InBetweenManager.getInstance(partner),
                "Summoned partner resolves to the same In-Between visit");
        TriviaBot visitor = InBetweenTriviaManager.spawnBotFor(player, player.blockPosition(), 0);
        check(visitor != null, "In-Between spawns the encounter bot");
        visitor.triviaHandler.startTrivia(player);
        InBetweenTriviaManager.handleAnswer(player, visitor.triviaHandler.question.getCorrectAnswers().getFirst());
        check(visitor.answeredRight(), "In-Between routes the answer to its encounter");
        InBetweenManager.exitInBetween(player,
                InBetweenChoice.of(invisible));
        check(AbilityManager.hasStoredAbility(player, invisible),
                "chosen ability is recorded on exit");
        check(!InBetweenManager.hasInBetweenInstance(player),
                "visit ownership is cleared after exit");
        check(!InBetweenManager.hasInBetweenInstance(partner), "exit also clears the shared visit lookup");
        check(player.level().dimension().equals(before), "exit restores the previous dimension");
        LifeSeries.LOGGER.info("LEGACY_IN_BETWEEN_TESTED");
    }

    private static void verifyLifeDeltas(ServerPlayer one, ServerPlayer two) {
        for (Seasons preset : List.of(Seasons.LAST_LIFE, Seasons.LIMITED_LIFE)) {
            SeasonChanger.initializeSeason(preset);
            LifeSeries.currentSeason.initialize();
            LifeSeries.seasonConfig.LIVES_SYSTEM_DISABLED.set(false);
            LifeSeries.seasonConfig.LIVES_LOSE_KILLS_ONLY.set(false);
            LifeSeries.seasonConfig.ONLY_CHANGE_LIVES_IN_SESSION.set(false);
            LifeSeries.seasonConfig.GIVELIFE_LIVES_MAX.set(100_000);
            LifeSeries.seasonConfig.GIVELIFE_COMMAND_ENABLED.set(true);
            int loss = preset == Seasons.LIMITED_LIFE
                    ? -LimitedLife.NEW_DEATH_NORMAL.getSeconds()
                    : 1;
            var lives = LifeSeries.livesManager;
            lives.setPlayerLives(one, loss * 3, true);
            lives.setPlayerLives(two, loss * 2, true);
            int result = new GivelifeCommand().giftLife(one.createCommandSourceStack(), two);
            check(result == 1, "gifting succeeds in " + preset);
            check(lives.getPlayerLives(one) == loss * 2, "gift is deducted from the donor");
            check(lives.getPlayerLives(two) == loss * 3, "gift is credited to the recipient");
            two.setLastHurtByPlayer((ServerPlayer) null, 0);
            LifeSeries.currentSeason.onPlayerDeath(two, two.damageSources().fall());
            check(lives.getPlayerLives(two) == loss * 2, "natural death deducts the configured amount in " + preset);
            LifeSeries.currentSeason.onPlayerDeath(two, one.damageSources().playerAttack(one));
            check(lives.getPlayerLives(two) == loss, "PvP death deducts the configured amount in " + preset);
            LifeSeries.LOGGER.info("LEGACY_LIFE_DELTAS_TESTED {}", preset);
        }
        SeasonChanger.initializeSeason(Seasons.LAST_LIFE);
        LifeSeries.currentSeason.initialize();
        LifeSeries.seasonConfig.BOOGEYMAN.set(true);
        LifeSeries.seasonConfig.BOOGEYMAN_KILLS_NEEDED.set(1);
        LifeSeries.seasonConfig.ONLY_CHANGE_LIVES_IN_SESSION.set(false);
        LifeSeries.livesManager.setPlayerLives(one, 3, true);
        LifeSeries.livesManager.setPlayerLives(two, 3, true);
        var objective = LifeSeries.currentSeason.boogeymanManager.addBoogeyman(one);
        check(objective != null && !objective.cured, "Boogeyman assignment starts uncured");
        LifeSeries.currentSeason.onPlayerKilledByPlayer(two, one);
        check(objective.cured, "credited eligible player kill cures the Boogeyman");
        var failed = LifeSeries.currentSeason.boogeymanManager.addBoogeyman(two);
        check(failed != null && !failed.failed, "second Boogeyman begins without a failure");
        check(LifeSeries.currentSeason.boogeymanManager.playerFailBoogeyman(two, false) && failed.failed,
                "Boogeyman failure is recorded");
        check(!LifeSeries.currentSeason.boogeymanManager.playerFailBoogeyman(two, false),
                "Boogeyman failure is applied only once");
        LifeSeries.LOGGER.info("LEGACY_BOOGEYMAN_RESULTS_TESTED");
    }

    private static void verifyInheritedCountPresets(MinecraftServer server, ServerPlayer one, ServerPlayer two) {
        for (Seasons preset : List.of(Seasons.THIRD_LIFE, Seasons.REAL_LIFE, Seasons.SIMPLE_LIFE)) {
            SeasonChanger.initializeSeason(preset);
            LifeSeries.currentSeason.initialize();
            LifeSeries.seasonConfig.ONLY_CHANGE_LIVES_IN_SESSION.set(false);
            LifeSeries.seasonConfig.LIVES_LOSE_KILLS_ONLY.set(false);
            LifeSeries.livesManager.setPlayerLives(one, 3, true);
            LifeSeries.livesManager.setPlayerLives(two, 1, true);
            one.setLastHurtByPlayer((ServerPlayer) null, 0);
            LifeSeries.currentSeason.onPlayerDeath(one, one.damageSources().fall());
            check(LifeSeries.livesManager.getPlayerLives(one) == 2, "natural death deducts one life in " + preset);
            LifeSeries.currentSeason.onPlayerDeath(one, two.damageSources().playerAttack(two));
            check(LifeSeries.livesManager.getPlayerLives(one) == 1, "PvP death deducts one life in " + preset);
        }
        var level = server.overworld();
        var simple = (SimpleLife) LifeSeries.currentSeason;
        level.getWorldBorder().setSize(1_000);
        var center = one.chunkPosition();
        for (int dx = -5; dx <= 5; dx++) {
            for (int dz = -5; dz <= 5; dz++) level.getChunk(center.x + dx, center.z + dz);
        }
        simple.tickSessionOn(server);
        for (int attempt = 0; attempt < 8; attempt++) {
            if (simple.trySpawnTrader(level)) break;
        }
        for (var entity : level.getAllEntities()) {
            if (entity instanceof WanderingTrader trader
                    && trader.getTags().contains("SimpleLifeTrader")) {
                var offers = trader.getOffers();
                check(offers.size() == 8, "Simple Life trader has eight custom offers");
                var items = Items.DIRT;
                check(offers.stream().allMatch(offer -> offer.getBaseCostA().is(items)), "all Simple Life offers accept dirt");
                LifeSeries.LOGGER.info("LEGACY_SIMPLE_TRADER_TESTED");
                return;
            }
        }
        throw new AssertionError("Simple Life spawns a custom trader");
    }

    private static void verifySociety(ServerPlayer one, ServerPlayer two) {
        SeasonChanger.initializeSeason(Seasons.PAST_LIFE);
        LifeSeries.currentSeason.initialize();
        LifeSeries.seasonConfig.SECRET_SOCIETY.set(true);
        LifeSeries.livesManager.setPlayerLives(one, 3, true);
        LifeSeries.livesManager.setPlayerLives(two, 3, true);
        var society = LifeSeries.currentSeason.secretSociety;
        society.startSociety("test");
        check(society.societyStarted && !society.societyEnded, "Society starts");
        if (!society.isMember(one)) society.addMemberManually(one);
        check(society.isMember(one), "Society assigns a member");
        society.endSuccess();
        check(society.societyEnded && !society.societyStarted, "Society completion closes objective");
        society.startSociety("test");
        society.endFail();
        check(society.societyEnded && !society.societyStarted, "Society failure closes objective");
        LifeSeries.LOGGER.info("LEGACY_SOCIETY_RESULTS_TESTED");
    }

    private static void verifySecretTasks(ServerPlayer one, ServerPlayer two) {
        SeasonChanger.initializeSeason(Seasons.SECRET_LIFE);
        LifeSeries.currentSeason.initialize();
        SecretKeeper.successButtonPos = one.blockPosition().east();
        SecretKeeper.rerollButtonPos = one.blockPosition().west();
        SecretKeeper.failButtonPos = one.blockPosition().north();
        SecretKeeper.itemSpawnerPos = one.blockPosition().south();
        check(SecretKeeper.checkSecretLifePositions(), "Secret Keeper positions are configured");
        TaskManager.assignRandomTaskToPlayer(one, TaskTypes.EASY);
        TaskManager.assignRandomTaskToPlayer(two, TaskTypes.HARD);
        check(!TaskManager.getPlayersTaskBook(one).isEmpty(), "task assignment gives a book");
        check(TaskManager.getPlayersTaskType(two) == TaskTypes.HARD, "hard task assigned");
        SecretKeeper.clickSucceed(one, true);
        SecretKeeper.clickFail(two, true);
        check(TaskManager.submittedOrFailed.containsAll(List.of(one.getUUID(), two.getUUID())),
                "completion and failure are recorded");
        check(TaskManager.getPlayersTaskBook(one) == null && TaskManager.getPlayersTaskBook(two) == null,
                "completion and failure consume task books");
        LifeSeries.LOGGER.info("LEGACY_SECRET_TASK_RESULTS_TESTED");
    }

    private static void verifyTrivia(MinecraftServer server, ServerPlayer one, ServerPlayer two) {
        SeasonChanger.initializeSeason(Seasons.WILD_LIFE);
        LifeSeries.currentSeason.initialize();
        LifeSeries.livesManager.setPlayerLives(one, 3, true);
        LifeSeries.livesManager.setPlayerLives(two, 3, true);
        WildLifeTriviaHandler.initializeItemSpawner();
        LifeSeries.seasonConfig.SESSION_START_COUNTDOWN.set(false);
        LifeSeries.currentSession.sessionStart();
        var wildcard = new TriviaWildcard();
        wildcard.activate();
        wildcard.trySpawnBots();
        check(TriviaWildcard.bots.isEmpty(), "scheduled trivia waits for the first spawn tick");
        LifeSeries.currentSession.passTime(Time.ticks(100));
        wildcard.trySpawnBots();
        check(TriviaWildcard.bots.size() == 1, "scheduled trivia spawns the first bot");
        TriviaBot wild = TriviaWildcard.bots.values().iterator().next();
        ServerPlayer recipient = wild.serverData.getBoundPlayer();
        wild.setPos(recipient.getX(), recipient.getY(), recipient.getZ());
        wild.triviaHandler.startTrivia(recipient);
        check(wild.triviaHandler.getRemainingTicks() > 0, "Wild Life starts a timed question");
        check(wild.triviaHandler.handleAnswer(wild.triviaHandler.question.getCorrectAnswers().getFirst()),
                "Wild Life accepts correct answer");
        check(wild.answeredRight(), "Wild Life records correct result");
        var area = recipient.getBoundingBox().inflate(4);
        var itemClass = ItemEntity.class;
        int previous = server.overworld().getEntitiesOfClass(itemClass, area).size();
        wild.triviaHandler.difficulty = 1;
        ((WildLifeTriviaHandler) wild.triviaHandler).spawnItemForPlayer();
        check(server.overworld().getEntitiesOfClass(itemClass, area).size() > previous,
                "Wild Life reward drops an item");

        wildcard.deactivate();
        LifeSeries.currentSession.sessionEnd();
        SeasonChanger.initializeSeason(Seasons.NICE_LIFE);
        LifeSeries.currentSeason.initialize();
        LifeSeries.livesManager.setPlayerLives(one, 3, true);
        LifeSeries.livesManager.setPlayerLives(two, 3, true);
        var night = new TriviaBot(MobRegistry.TRIVIA_BOT, server.overworld());
        night.serverData.setBoundPlayerUUID(one.getUUID());
        var handler = (NiceLifeTriviaHandler) night.triviaHandler;
        NiceLifeTriviaManager.bots.put(one.getUUID(), night);
        NiceLifeTriviaManager.triviaInProgress = true;
        NiceLifeVotingManager.reset();
        NiceLifeVotingManager.forcedTriviaVote = Optional.of(NiceLifeVotingManager.VoteType.NICE_LIST);
        NiceLifeVotingManager.chooseVote();
        check(handler.startVoting(), "Nice Life opens a vote for eligible player");
        handler.changeStateTo(NiceLifeTriviaHandler.BotState.VOTING);
        one.startSleeping(one.blockPosition());
        try {
            NiceLifeVotingManager.handleTriviaVote(one, two.getScoreboardName());
            NiceLifeVotingManager.handleTriviaVote(one, two.getScoreboardName());
            check(NiceLifeVotingManager.votesByCount.getOrDefault(two.getUUID(), 0) == 1,
                    "Nice Life registers exactly one vote");
        } finally {
            one.stopSleeping();
            NiceLifeTriviaManager.bots.remove(one.getUUID());
            NiceLifeTriviaManager.triviaInProgress = false;
        }
        LifeSeries.LOGGER.info("LEGACY_TRIVIA_REWARD_VOTE_TESTED");
    }

    private static void verifyNiceLifeWeather(MinecraftServer server) {
        SeasonChanger.initializeSeason(Seasons.NICE_LIFE);
        LifeSeries.currentSeason.initialize();
        server.overworld().setDayTime(6000);
        NiceLife.DISABLE_SNOW = false;
        LifeSeries.currentSeason.tick(server);
        check(server.overworld().getLevelData().isRaining(), "Nice Life weather enables snowfall");
        LifeSeries.currentSeason.switchOutOfSeason(Seasons.THIRD_LIFE);
        check(!server.overworld().getLevelData().isRaining(), "leaving Nice Life clears its weather");
        LifeSeries.LOGGER.info("LEGACY_NICE_LIFE_WEATHER_TESTED");
    }

    private static void verifySponsorDelivery(MinecraftServer server, ServerPlayer one, ServerPlayer two) throws Exception {
        SeasonChanger.initializeSeason(Seasons.WILD_LIFE);
        LifeSeries.currentSeason.initialize();
        var config = WildLifeConfig.get();
        config.SPONSOR_MIN_INTERVAL.set(1);
        config.SPONSOR_MAX_INTERVAL.set(1);
        for (var player : List.of(one, two)) {
            player.setGameMode(GameType.SURVIVAL);
            LifeSeries.livesManager.setPlayerLives(player, 3, true);
        }
        var memory = server.getWorldPath(LevelResource.ROOT).resolve("lifeseries").resolve("sponsor_memory.json");
        SponsorMemory.reset();

        var games = new SponsorGames();
        games.activate();
        tickSponsors(games, 200);
        check(sponsorPackages(server).size() == 2, "each player gets one package until their cooldown ends");
        check(totalBelief(memory, one) == 1 && totalBelief(memory, two) == 1, "delivery is remembered on disk");

        var parcel = sponsorPackages(server).getFirst();
        var recipient = parcel.getCustomName().getString().contains(one.getScoreboardName()) ? one : two;
        check(SponsorGames.interact(recipient, parcel) == InteractionResult.FAIL, "package is closed while falling");
        for (int tick = 0; tick < 400; tick++) SponsorGames.serverTick(server);
        check(SponsorGames.interact(recipient, parcel) == InteractionResult.SUCCESS, "recipient opens a landed package");
        recipient.closeContainer();
        games.deactivate();
        check(sponsorPackages(server).isEmpty(), "deactivation removes packages");

        SponsorMemory.unload();
        games.activate();
        tickSponsors(games, 200);
        check(totalBelief(memory, one) == 2 && totalBelief(memory, two) == 2, "memory survives a reload");
        games.deactivate();
        SponsorMemory.reset();
        check(totalBelief(memory, one) == 0, "lives reset clears sponsor memory");
        LifeSeries.LOGGER.info("LEGACY_SPONSOR_GAMES_TESTED");
    }

    private static void tickSponsors(SponsorGames games, int ticks) {
        for (int tick = 0; tick < ticks; tick++) games.tickSessionOn();
    }

    private static List<Entity> sponsorPackages(MinecraftServer server) {
        var found = new ArrayList<Entity>();
        for (Entity entity : server.overworld().getAllEntities()) {
            if (SponsorGames.isPackage(entity) && !entity.isRemoved()) found.add(entity);
        }
        return found;
    }

    private static int totalBelief(Path memory, ServerPlayer player) throws Exception {
        var players = JsonParser.parseString(Files.readString(memory)).getAsJsonObject();
        var remembered = players.getAsJsonObject(player.getUUID().toString());
        if (remembered == null) return 0;
        return remembered.getAsJsonObject("beliefs")
                .entrySet()
                .stream()
                .mapToInt(belief -> belief.getValue().getAsInt())
                .sum();
    }

    private static void verifyWildcardCleanup(MinecraftServer server) {
        SeasonChanger.initializeSeason(Seasons.WILD_LIFE);
        LifeSeries.currentSeason.initialize();
        LifeSeries.seasonConfig.TICK_FREEZE_NOT_IN_SESSION.set(false);
        OtherUtils.setFreezeGame(false);
        WildLifeConfig.get().ACTIVATE_WILDCARD_MINUTE.set(10.0);
        WildLifeConfig.get().INSTANTLY_ACTIVATE_WILDCARDS.set(false);
        WorldTickRate.set(30);
        boolean[] late = {false};
        WorldTickRate.temporarilySet(4, 2, 45, () -> late[0] = true);
        WorldTickRate.set(36);
        TaskScheduler.schedulePriorityTask(8, () -> {
            try {
                check(WorldTickRate.current() == 4,
                        "temporary rate overrides a live wildcard baseline update (actual rate "
                                + WorldTickRate.current() + ")");
                var callback = new Callback();
                var wildcards = WildcardManager.activeWildcards;
                wildcards.put(Wildcards.CALLBACK, callback);
                callback.activate();
                var hunger = new Hunger();
                var mobSwap = new MobSwap();
                var dilation = new TimeDilation();
                wildcards.put(hunger.getType(), hunger);
                wildcards.put(mobSwap.getType(), mobSwap);
                wildcards.put(dilation.getType(), dilation);
                hunger.activate();
                mobSwap.activate();
                mobSwap.mobSwap();
                dilation.activate();
                callback.activateAllWildcards();
                WildcardManager.playActivation(
                        () -> late[0] = true, () -> true);
                LifeSeries.currentSession.sessionEnd();
                check(WorldTickRate.current() == 20,
                        "session stop restores vanilla rate");
                TaskScheduler.schedulePriorityTask(125, () -> {
                    try {
                        check(!late[0], "stopped session left no queued activation or temporary-rate callback");
                        check(wildcards.isEmpty(), "stopped finale does not reactivate wildcards");
                        check(!hunger.active && !dilation.active, "delayed Hunger and Time Dilation cannot restart");
                        check(MobSwap.mobcapAnimal == -1
                                        && !MobSwap.fastAnimalSpawn,
                                "stopped Mob Swap does not resume spawn changes");
                        check(WorldTickRate.current() == 20,
                                "no stale ramp wrote after session stop");
                        LifeSeries.LOGGER.info("LEGACY_WILDCARD_SCOPE_TESTED");
                        verifyCallbackFinale(server);
                        return;
                    } catch (Throwable failure) {
                        LifeSeries.LOGGER.error("LEGACY_PRESET_PROBE_FAILED", failure);
                        server.halt(false);
                    }
                });
            } catch (Throwable failure) {
                LifeSeries.LOGGER.error("LEGACY_PRESET_PROBE_FAILED", failure);
                server.halt(false);
            }
        });
    }

    private static void verifyCallbackFinale(MinecraftServer server) {
        LifeSeries.seasonConfig.SESSION_START_COUNTDOWN.set(false);
        var config = WildLifeConfig.get();
        config.WILDCARD_CALLBACK_TURN_OFF.set(0.75);
        Callback.setBlacklist(
                Arrays.stream(Wildcards.values())
                        .map(wildcard -> wildcard.getStringName())
                        .filter(name -> !Set.of("size_shifting", "hunger", "sponsor_games").contains(name))
                        .toList());
        check(LifeSeries.currentSession.sessionStartFinale(), "legacy Callback finale starts");
        var callback = new Callback();
        var wildcards = WildcardManager.activeWildcards;
        wildcards.put(callback.getType(), callback);
        callback.activate();
        callback.tick();
        int delay = Callback.INITIAL_ACTIVATION_INTERVAL;
        LifeSeries.currentSession.passTime(Time.ticks(delay + 1));
        callback.tick();
        check(wildcards.size() == 3, "Callback rotation schedules another wildcard");
        int progress = LifeSeries.currentSession.getPassedTime().getTicks();
        LifeSeries.currentSession.passTime(Time.ticks(103_000 - progress));
        callback.tick();
        check(Callback.allWildcardsPhaseReached,
                "Callback reaches its all-wildcard phase");
        check(wildcards.size() == 4, "all allowed wildcards take part in the finale");
        TaskScheduler.schedulePriorityTask(215, () -> {
            try {
                check(wildcards.values().stream().allMatch(wildcard -> wildcard.active),
                        "all configured finale wildcards activate");
                LifeSeries.currentSession.passTime(Time.ticks(7000));
                callback.tick();
                check(wildcards.isEmpty(), "Callback cutoff clears all wildcards");
                LifeSeries.currentSession.sessionEnd();
                LifeSeries.LOGGER.info("LEGACY_CALLBACK_FINALE_TESTED");
                LifeSeries.LOGGER.info("LEGACY_PRESET_PROBE_PASS");
            } catch (Throwable failure) {
                LifeSeries.LOGGER.error("LEGACY_PRESET_PROBE_FAILED", failure);
            } finally {
                server.halt(false);
            }
        });
    }

    private static final class RecordingDoubleLife extends DoubleLife {
        int creditedKills;
        @Override public void onPlayerKilledByPlayer(ServerPlayer victim, ServerPlayer killer) {
            creditedKills++;
        }
    }

    private static void check(boolean condition, String detail) {
        if (!condition) throw new IllegalStateException(detail);
    }
}
