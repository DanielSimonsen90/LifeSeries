package net.mat0u5.lifeseries.seasons.season.customlife;

import net.mat0u5.lifeseries.seasons.season.nicelife.NiceLife;
import net.mat0u5.lifeseries.seasons.twist.AbilityTierPlanner;
import net.mat0u5.lifeseries.seasons.twist.TwistIds;
import net.mat0u5.lifeseries.seasons.season.SoulmateControl;
import net.mat0u5.lifeseries.seasons.season.VoteListControl;
import net.mat0u5.lifeseries.seasons.season.wildlife.wildcards.Wildcards;
import net.mat0u5.lifeseries.LifeSeries;
import net.mat0u5.lifeseries.config.modifiable.ModifiableText;
import net.mat0u5.lifeseries.network.LifeSeriesNetworkHandlerServer;
import net.mat0u5.lifeseries.seasons.season.wildlife.wildcards.WildcardManager;
import net.mat0u5.lifeseries.entity.snail.Snail;
import net.minecraft.core.BlockPos;
import net.mat0u5.lifeseries.seasons.season.finallife.FinalLife;
import net.mat0u5.lifeseries.seasons.season.finallife.inbetween.InBetweenFinalDeath;
import net.mat0u5.lifeseries.seasons.season.finallife.inbetween.InBetweenManager;
import net.mat0u5.lifeseries.seasons.season.finallife.inbetween.InBetweenSeason;
import net.mat0u5.lifeseries.seasons.season.finallife.inbetween.ability.Abilities;
import net.mat0u5.lifeseries.seasons.season.finallife.inbetween.ability.abilities.SummonAbility;
import net.mat0u5.lifeseries.seasons.season.finallife.inbetween.trivia.InBetweenTriviaHandler;
import net.mat0u5.lifeseries.seasons.season.finallife.inbetween.trivia.InBetweenTriviaManager;
import net.mat0u5.lifeseries.seasons.season.finallife.inbetween.window.InBetweenFileSync;
import net.mat0u5.lifeseries.seasons.season.wildlife.wildcards.wildcard.trivia.TriviaQuestion;
import net.mat0u5.lifeseries.utils.player.PlayerUtils;
import net.mat0u5.matlib.utils.player.ScoreboardUtils;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.level.GameType;
import net.mat0u5.lifeseries.config.CustomLifeProfileConfig;
import net.mat0u5.lifeseries.config.SeasonConfig;
import net.mat0u5.lifeseries.entity.triviabot.server.trivia.WildLifeTriviaHandler;
import net.mat0u5.lifeseries.seasons.boogeyman.BoogeymanManager;
import net.mat0u5.lifeseries.seasons.secretsociety.SecretSociety;
import net.mat0u5.lifeseries.seasons.season.secretlife.CustomSecretTasks;
import net.mat0u5.lifeseries.seasons.season.secretlife.SecretKeeper;
import net.mat0u5.lifeseries.seasons.season.secretlife.TaskManager;
import net.mat0u5.lifeseries.seasons.season.Season;
import net.mat0u5.lifeseries.seasons.season.finallife.inbetween.ability.AbilityManager;
import net.mat0u5.lifeseries.seasons.season.finallife.inbetween.ability.abilities.SnailProtectAbility;
import net.mat0u5.lifeseries.seasons.season.finallife.inbetween.ability.abilities.weapons.ThrownWeapon;
import net.mat0u5.lifeseries.seasons.season.finallife.inbetween.ability.abilities.weapons.ThrownWeaponManager;
import net.mat0u5.lifeseries.seasons.season.Seasons;
import net.mat0u5.lifeseries.seasons.season.limitedlife.LimitedLifeConfig;
import net.mat0u5.lifeseries.seasons.season.limitedlife.LimitedLifeBoogeymanManager;
import net.mat0u5.lifeseries.seasons.season.limitedlife.LimitedLifeSecretSociety;
import net.mat0u5.lifeseries.seasons.season.nicelife.NiceLifeTriviaManager;
import net.mat0u5.lifeseries.seasons.util.LivesManager;
import net.mat0u5.matlib.events.EventResult;
import net.mat0u5.lifeseries.seasons.season.wildlife.WildLifeConfig;
import net.mat0u5.lifeseries.seasons.season.wildlife.wildcards.wildcard.superpowers.SuperpowerEvents;
import net.mat0u5.lifeseries.seasons.season.wildlife.wildcards.wildcard.superpowers.SuperpowersWildcard;
import net.mat0u5.lifeseries.seasons.season.wildlife.wildcards.wildcard.superpowers.superpower.DungeonMaster;
import net.mat0u5.lifeseries.seasons.season.wildlife.wildcards.wildcard.superpowers.superpower.Necromancy;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.EntityHitResult;
//? if >= 1.21.2
import net.mat0u5.lifeseries.seasons.season.wildlife.wildcards.wildcard.superpowers.superpower.CreakingPower;
import net.minecraft.world.damagesource.DamageSource;
import net.mat0u5.lifeseries.seasons.season.wildlife.wildcards.wildcard.sponsors.SponsorGames;
import net.mat0u5.lifeseries.seasons.session.Session;
import net.mat0u5.lifeseries.seasons.twist.CallbackRotation;
import net.mat0u5.lifeseries.seasons.twist.CustomLifeProfile;
import net.mat0u5.lifeseries.seasons.twist.CustomLifeRotationController;
import net.mat0u5.lifeseries.seasons.twist.TwistOwnership;
import net.mat0u5.lifeseries.seasons.twist.VisitReward;
import net.mat0u5.lifeseries.seasons.twist.TwistActivationContext;
import net.mat0u5.lifeseries.seasons.twist.TrialSource;
import net.mat0u5.lifeseries.seasons.season.finallife.inbetween.ability.InBetweenChoice;
import net.mat0u5.lifeseries.seasons.twist.CustomLifeProfiles;
import net.mat0u5.lifeseries.utils.interfaces.IPlayer;
import net.mat0u5.lifeseries.seasons.twist.SnowfallRules;
import net.mat0u5.lifeseries.utils.other.OtherUtils;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.gamerules.GameRules;
import net.minecraft.world.item.Item;

import java.io.IOException;
import java.util.Collections;
import java.util.EnumSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.OptionalInt;
import java.util.Random;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Stream;

import static net.mat0u5.lifeseries.LifeSeries.currentSession;
import static net.mat0u5.matlib.MatLib.server;

public final class CustomLife extends Season implements InBetweenSeason {
    private static final Set<Abilities> SHARED_COOLDOWNS = EnumSet.of(
            Abilities.SECOND_WIND,
            Abilities.SHIELD_BASH,
            Abilities.SNAIL_PROTECT,
            Abilities.GROUND_POUND,
            Abilities.INVISIBILITY,
            Abilities.PARRY,
            Abilities.RIDE_RAVAGER,
            Abilities.SMOKE_SCREEN,
            Abilities.SUMMON_VEXES,
            Abilities.THROW_END_CRYSTALS);
    public static final String COUNT_LIVES = "count_based_lives";
    public static final String TIME_LIVES = "time_based_lives";
    private static final int FINAL_LIFE_PICKS = 5;
    static final int DEFAULT_DARK_RED_REPEAT_PERCENT = 10;
    public static final String TIME_DILATION = TwistIds.TIME_DILATION;
    private static final Set<String> PERSISTENT_ONLY = Set.of(
            CustomLifeObjectives.BOOGEYMAN,
            CustomLifeObjectives.SOCIETY,
            CustomSecretTasks.ID,
            CustomLifeSoulmates.ID,
            CustomLifeExtendedColors.ID,
            CustomLifeWinter.ID,
            CustomLifeRedWinter.ID,
            CustomLifeVoting.ID,
            CustomLifeAbilities.ID,
            CustomLifeInBetween.ID,
            CustomLifeRandomEvents.ID);
    private static final Set<String> ROTATABLE = Set.of(
            TIME_DILATION,
            CustomLifeTraders.ID,
            CustomLifeSizeShifting.ID,
            SponsorGames.CUSTOM_ID,
            CustomLifeSnails.ID,
            CustomLifeHunger.ID,
            CustomLifeMobSwap.ID,
            CustomLifeTrivia.ID,
            CustomLifeSuperpowers.ID);
    private static final Set<String> FIXED = Set.of(
            COUNT_LIVES,
            TIME_LIVES,
            CallbackRotation.ID);
    private static final Set<String> CLIENT_TWISTS = Set.of(
            CustomLifeAbilities.ID,
            CustomLifeSuperpowers.ID,
            CustomLifeTrivia.ID,
            CustomLifeSnails.ID);
    private static final long DEFAULT_ROTATION_TICKS = 5 * 60 * 20L;
    static final int DEFAULT_TRIAL_PERCENT = 10;
    static final int DEFAULT_ASSIGN_SECONDS = 60;
    static final int DEFAULT_TURN_OFF_PERCENT = 75;

    private final LivesManager countLives = livesManager;
    private final CustomTimeLivesManager timeLives = new CustomTimeLivesManager();
    private Session owner;
    private CustomLifeRotationController rotation;
    private CustomLifeProfile profile;
    private TwistActivationContext societyContext;
    String traderTag;
    CustomLifeSizeShifting sizeShifting;
    CustomLifeSnails snailBinding;
    CustomLifeCallback callback;
    CustomLifeRandomEvents randomEvents;
    CustomLifeSoulmates soulmateBinding;
    CustomLifeExtendedColors extendedColors;
    CustomLifeHunger hunger;
    CustomLifeVoting voting;
    CustomLifeMobSwap mobSwap;
    CustomLifeWinter winter;
    CustomLifeRedWinter redWinter;
    private CustomSecretTasks secretTasks;
    CustomLifeAbilities abilities;
    CustomLifeTrivia trivia;
    private boolean midnightHeld;
    final CustomLifeTriviaBots triviaBots = new CustomLifeTriviaBots();
    CustomLifeInBetween inBetween;
    CustomLifeSuperpowers superpowers;
    private final CustomLifeVisits visits = new CustomLifeVisits();

    @Override public Seasons getSeason() { return Seasons.CUSTOM_LIFE; }

    /** Keys, question screens and custom mobs have no fallback for a player without the mod. */
    @Override public boolean requiresClient() {
        CustomLifeProfile desired = currentProfile();
        if (desired == null) return false;

        var selection = desired.selection();
        return !Collections.disjoint(selection.persistent(), CLIENT_TWISTS)
                || desired.rotation().enabled() && !Collections.disjoint(selection.rotating(), CLIENT_TWISTS)
                || selection.persistent().contains(CustomLifeRandomEvents.ID)
                && !Collections.disjoint(CustomLifeRandomEvents.pool(desired), CLIENT_TWISTS);
    }

    @Override public SeasonConfig createConfig() {
        return new CustomLifeConfig();
    }

    @Override public LivesManager createLivesManager() {
        return new LivesManager() {
            @Override public void onPlayerLivesChanged(ServerPlayer player) {
                super.onPlayerLivesChanged(player);
                SuperpowerEvents.onPlayerLivesChanged(player);
            }

            @Override public String getTeamForLives(Integer lives) {
                return extendedColors == null ? super.getTeamForLives(lives) : extendedColors.teamForLives(lives, maxStartingLives());
            }
        };
    }

    private CustomLifeProfile readProfile(MinecraftServer server) throws IOException {
        var saved = CustomLifeProfileConfig.profiles(server).read().orElseThrow(
                () -> new IllegalStateException("Save a Custom Life profile before starting the session"));
        validateBindings(saved.profile());
        return saved.profile();
    }

    /** The ownership values this Minecraft version can bind for a twist. */
    static List<TwistOwnership> allowedModes(String id) {
        if (unsupportedReason(id) != null) return List.of(TwistOwnership.DISABLED);
        else if (ROTATABLE.contains(id)) return List.of(TwistOwnership.DISABLED, TwistOwnership.PERSISTENT, TwistOwnership.ROTATING);
        return List.of(TwistOwnership.DISABLED, TwistOwnership.PERSISTENT);
    }

    private static String unsupportedReason(String id) {
        if (CustomLifeSizeShifting.ID.equals(id) && !CustomLifeSizeShifting.supported()) {
            return "Size Shifting requires Minecraft 1.21.2 or newer";
        } else if (SponsorGames.CUSTOM_ID.equals(id) && !SponsorGames.supportsCustomBinding()) {
            return "Sponsor Games requires Minecraft 1.20.5 or newer";
        }
        return null;
    }

    static void validateBindings(CustomLifeProfile candidate) {
        if (candidate.rotation().enabled() && candidate.selection().rotating().isEmpty()) {
            throw new IllegalArgumentException("Enabled rotation requires an eligible rotating twist");
        }
        var modes = candidate.selection().ownership();
        var callbackMode = modes.getOrDefault(CallbackRotation.ID, TwistOwnership.DISABLED);
        if (callbackMode == TwistOwnership.ROTATING || callbackMode == TwistOwnership.PERSISTENT
                && !candidate.rotation().enabled()) {
            throw new IllegalArgumentException("Callback must be persistent and requires enabled rotation");
        }
        boolean count = modes.get(COUNT_LIVES) == TwistOwnership.PERSISTENT;
        boolean time = modes.get(TIME_LIVES) == TwistOwnership.PERSISTENT;
        if (count == time || modes.get(COUNT_LIVES) == TwistOwnership.ROTATING
                || modes.get(TIME_LIVES) == TwistOwnership.ROTATING) {
            throw new IllegalArgumentException("Choose exactly one persistent lives system");
        }
        candidate.selection().ownership().forEach((id, mode) -> {
            if (PERSISTENT_ONLY.contains(id) && mode != TwistOwnership.DISABLED && mode != TwistOwnership.PERSISTENT) {
                throw new IllegalArgumentException(id + " requires persistent ownership");
            } else if (mode == TwistOwnership.DISABLED) return;

            String unsupported = unsupportedReason(id);
            if (unsupported != null) throw new IllegalArgumentException(unsupported);
            else if (!PERSISTENT_ONLY.contains(id) && !ROTATABLE.contains(id) && !FIXED.contains(id)) {
                throw new IllegalArgumentException("No Custom Life runtime binding for " + id);
            }
        });
        var starts = candidate.settings().getOrDefault(COUNT_LIVES, Map.of());
        if (starts.containsKey("random_min_lives") || starts.containsKey("random_max_lives")) {
            int min = number(candidate, COUNT_LIVES, "random_min_lives", 0);
            int max = number(candidate, COUNT_LIVES, "random_max_lives", 0);
            if (min == 0 || max < min) {
                throw new IllegalArgumentException("Starting life randomization requires a valid minimum and maximum");
            }
        }
        CustomLifeObjectives.effectiveProfile(candidate);
    }

    public void prepareRuntime(Session session) {
        if (owner == session) return;
        var runtime = session.getTwistRuntime();
        runtime.register(CustomLifeProfileConfig.definition(COUNT_LIVES), countLives::newCountLivesBinding);
        runtime.register(CustomLifeProfileConfig.definition(TIME_LIVES), () -> timeLives.binding(() ->
                profile != null && profile.settings().getOrDefault(TIME_LIVES, Map.of())
                        .get("tick_offline_players") instanceof CustomLifeProfile.Flag flag && flag.value()));
        runtime.register(CustomLifeProfileConfig.definition(TIME_DILATION), CustomLifeTimeDilation::new);
        runtime.register(CustomLifeProfileConfig.definition(CustomLifeTraders.ID), () -> new CustomLifeTraders(this));
        runtime.register(CustomLifeProfileConfig.definition(CustomLifeSizeShifting.ID), () -> new CustomLifeSizeShifting(this));
        runtime.register(CustomLifeProfileConfig.definition(SponsorGames.CUSTOM_ID), SponsorGames::customBinding);
        runtime.register(CustomLifeProfileConfig.definition(CustomLifeSnails.ID), () -> new CustomLifeSnails(this));
        runtime.register(CustomLifeProfileConfig.definition(CallbackRotation.ID), () -> new CustomLifeCallback(this));
        runtime.register(CustomLifeProfileConfig.definition(CustomLifeSoulmates.ID), () -> new CustomLifeSoulmates(this));
        runtime.register(CustomLifeProfileConfig.definition(CustomLifeExtendedColors.ID), () -> new CustomLifeExtendedColors(this));
        runtime.register(CustomLifeProfileConfig.definition(CustomLifeVoting.ID), () -> new CustomLifeVoting(this));
        runtime.register(CustomLifeProfileConfig.definition(CustomLifeMobSwap.ID), () -> new CustomLifeMobSwap(this));
        runtime.register(CustomLifeProfileConfig.definition(CustomLifeHunger.ID), () -> new CustomLifeHunger(this));
        runtime.register(CustomLifeProfileConfig.definition(CustomLifeWinter.ID), () -> new CustomLifeWinter(this));
        runtime.register(CustomLifeProfileConfig.definition(CustomLifeRedWinter.ID), () -> new CustomLifeRedWinter(this));
        runtime.register(CustomLifeProfileConfig.definition(CustomLifeAbilities.ID), () -> new CustomLifeAbilities(this));
        runtime.register(CustomLifeProfileConfig.definition(CustomLifeTrivia.ID), () -> new CustomLifeTrivia(this));
        runtime.register(CustomLifeProfileConfig.definition(CustomLifeInBetween.ID), () -> new CustomLifeInBetween(this));
        runtime.register(CustomLifeProfileConfig.definition(CustomLifeSuperpowers.ID), () -> new CustomLifeSuperpowers(this));
        runtime.register(CustomLifeProfileConfig.definition(CustomLifeObjectives.BOOGEYMAN),
                () -> CustomLifeObjectives.boogeyman(this));
        runtime.register(CustomLifeProfileConfig.definition(CustomLifeObjectives.SOCIETY),
                () -> CustomLifeObjectives.society(this));
        runtime.register(CustomLifeProfileConfig.definition(CustomSecretTasks.ID), () -> new CustomSecretTasks(this));
        runtime.register(CustomLifeProfileConfig.definition(CustomLifeRandomEvents.ID),
                () -> new CustomLifeRandomEvents(this));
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
            requireTaskLocations(profile);
            selectLives(profile);
            prepareRuntime(LifeSeries.currentSession);
            boolean started = super.sessionStart();
            if (started) {
                assignMissingLives();
                AbilityManager.onSessionStart();
            }
            return started;
        } catch (IOException | RuntimeException failure) {
            server.createCommandSourceStack().sendFailure(Component.literal("Custom Life: " + failure.getMessage()));
            return false;
        }
    }

    /** Players who joined before a profile was saved have no lives yet. */
    private void assignMissingLives() {
        PlayerUtils
                .getAllFunctioningPlayers()
                .stream()
                .filter(player -> !((IPlayer) player).ls$hasAssignedLives())
                .forEach(this::assignDefaultLives);
    }

    @Override
    public void addSessionActions() {
        // Composition-controlled mechanics own their session actions.
    }

    @Override
    public Integer getDefaultLives() {
        CustomLifeProfile desired = currentProfile();
        if (desired == null) return null;
        return usesTime(desired)
                ? number(desired, TIME_LIVES, "time_default", LimitedLifeConfig.get().TIME_DEFAULT.get())
                : number(desired, COUNT_LIVES, "default_lives", LifeSeries.seasonConfig.DEFAULT_LIVES.get());
    }

    /** The most lives a player can start with, which counts as a full set. */
    private int maxStartingLives() {
        CustomLifeProfile desired = currentProfile();
        int min = number(desired, COUNT_LIVES, "random_min_lives", 0);
        return min > 0 ? number(desired, COUNT_LIVES, "random_max_lives", min) : getDefaultLives();
    }

    @Override public void assignDefaultLives(ServerPlayer player) {
        CustomLifeProfile desired = currentProfile();
        if (desired != null && !usesTime(desired)) {
            int min = number(desired, COUNT_LIVES, "random_min_lives", 0);
            if (min > 0) {
                int max = number(desired, COUNT_LIVES, "random_max_lives", min);
                ((IPlayer) player).ls$setLives((int) rnd.nextLong(min, (long) max + 1));
                return;
            }
        }
        super.assignDefaultLives(player);
    }

    private CustomLifeProfile currentProfile() {
        if (profile != null) return profile;
        if (server == null) return null;
        try {
            // Asked every tick, so a world without a saved profile must not cost an exception
            var saved = CustomLifeProfileConfig.profiles(server).read().orElse(null);
            if (saved == null) return null;

            validateBindings(saved.profile());
            return saved.profile();
        } catch (IOException | RuntimeException unavailable) {
            return null;
        }
    }

    private static boolean usesTime(CustomLifeProfile desired) {
        return desired.selection().ownership().get(TIME_LIVES) == TwistOwnership.PERSISTENT;
    }

    static int number(CustomLifeProfile desired, String twist, String key, int fallback) {
        return desired.settings().getOrDefault(twist, Map.of()).get(key) instanceof CustomLifeProfile.WholeNumber value
                ? Math.toIntExact(value.value()) : fallback;
    }

    private void selectLives(CustomLifeProfile desired) {
        useLivesManager(usesTime(desired) ? timeLives : countLives);
    }

    private void useLivesManager(LivesManager selected) {
        if (livesManager == selected) return;
        livesManager = selected;
        LifeSeries.livesManager = selected;
        boogeymanManager = selected == timeLives ? createTimeBoogeymanManager() : createBoogeymanManager();
        secretSociety = selected == timeLives ? createTimeSecretSociety() : createSecretSociety();
        boogeymanManager.onReload();
        secretSociety.onReload();
        selected.createScoreboards();
        selected.reload();
        reloadAllPlayerTeams();
    }

    @Override public void initialize() {
        super.initialize();
        TaskManager.initializeForCustomLife();
        AbilityManager.loadStoredAbilities();
        visits.load();
        InBetweenTriviaHandler.initializeItemSpawners();
        InBetweenTriviaManager.initialize();
        NiceLifeTriviaManager.initialize();
        if (server != null) initializeProfile(server);
    }

    @Override public void createScoreboards() {
        super.createScoreboards();
        CustomLifeInBetween.createScoreboards();
    }

    @Override public void reloadStart() {
        super.reloadStart();
        TaskManager.initializeForCustomLife();
    }

    @Override public void reload() {
        if (LifeSeries.seasonConfig != null && LifeSeries.currentSession != null) {
            var manager = LifeSeries.currentSession.getTwistRuntime().manager();
            LifeSeries.seasonConfig.BOOGEYMAN.set(manager.isActive(CustomLifeObjectives.BOOGEYMAN));
            LifeSeries.seasonConfig.SECRET_SOCIETY.set(manager.isActive(CustomLifeObjectives.SOCIETY));
        }
        super.reload();
        SuperpowerEvents.reloadSettings();
        AbilityManager.onReload();
    }

    @Override public BoogeymanManager createBoogeymanManager() {
        return new BoogeymanManager() {
            @Override public void tick() {
                if (LifeSeries.currentSession.statusStarted()) super.tick();
            }

            @Override public void onPlayerFinishJoining(ServerPlayer player) {
                restoreBoogeymanTags(this, player);
            }
        };
    }

    private BoogeymanManager createTimeBoogeymanManager() {
        return new LimitedLifeBoogeymanManager() {
            @Override public void tick() {
                if (LifeSeries.currentSession.statusStarted()) super.tick();
            }

            @Override public void onPlayerFinishJoining(ServerPlayer player) {
                restoreBoogeymanTags(this, player);
            }

            @Override protected Integer offlineScore(String player) {
                return timeLives.getScoreLives(player);
            }

            @Override protected void setOfflineScore(String player, int score) {
                timeLives.setScore(player, score);
            }
        };
    }

    private static void restoreBoogeymanTags(BoogeymanManager manager, ServerPlayer player) {
        var curse = manager.getBoogeyman(player);
        player.removeTag("boogeyman");
        player.removeTag("boogeyman_failed");
        player.removeTag("boogeyman_cured");
        if (curse != null) {
            player.addTag("boogeyman");
            if (curse.failed) player.addTag("boogeyman_failed");
            if (curse.cured) player.addTag("boogeyman_cured");
        }
    }

    private SecretSociety createTimeSecretSociety() {
        return new LimitedLifeSecretSociety() {
            @Override protected void scheduleIntroduction(int ticks, Runnable action) {
                scheduleSocietyIntroduction(ticks, action);
            }

            @Override public void tick() {
                if (LifeSeries.currentSession.statusStarted()) super.tick();
            }
        };
    }

    private void scheduleSocietyIntroduction(int ticks, Runnable action) {
        if (societyContext != null && societyContext.valid()) {
            owner.getTwistRuntime().scheduler().schedule(societyContext, ticks, action);
        }
    }

    @Override public SecretSociety createSecretSociety() {
        return new SecretSociety() {
            @Override
            protected void scheduleIntroduction(int ticks, Runnable action) {
                scheduleSocietyIntroduction(ticks, action);
            }

            @Override public void tick() {
                if (LifeSeries.currentSession.statusStarted()) super.tick();
            }
        };
    }

    void setSocietyContext(TwistActivationContext context) {
        societyContext = context;
    }

    @Override public void onPlayerJoin(ServerPlayer player) {
        super.onPlayerJoin(player);
        AbilityManager.onPlayerJoin(player);
        if (usesInBetween()) InBetweenFileSync.checkPlayerMemories(player);
        if (sizeShifting != null) sizeShifting.reattach(player);
        if (secretSociety.isMember(player)) player.addTag("society_member");
        else player.removeTag("society_member");
    }

    @Override public void onPlayerRespawn(ServerPlayer player) {
        if (!InBetweenManager.isInInBetween(player)) super.onPlayerRespawn(player);
        InBetweenManager.onPlayerRespawn(player);
        if (snailBinding != null) snailBinding.onRespawn(player);
        if (sizeShifting != null) sizeShifting.reattach(player);
        if (secretTasks != null && LifeSeries.currentSession.statusStarted()) {
            secretTasks.onPlayerRespawn(player);
        }
    }

    @Override public boolean isAllowedToAttack(ServerPlayer attacker, ServerPlayer victim, boolean allowSelfDefense) {
        Boolean rule = voting == null ? null : voting.attackRule(victim);
        if (rule != null) return rule;
        else if (SuperpowerEvents.allowsAttack(attacker, victim)) return true;
        return secretTasks != null && LifeSeries.currentSession.statusStarted() && secretTasks.isInfected(attacker)
                || super.isAllowedToAttack(attacker, victim, allowSelfDefense);
    }

    @Override public void onPlayerDisconnect(ServerPlayer player) {
        if (hunger != null) hunger.release(player);
        if (voting != null) voting.releaseGlow(player);
        super.onPlayerDisconnect(player);
        ThrownWeapon.returnWeapons(player);
        InBetweenManager.onPlayerDisconnect(player);
        InBetweenFileSync.onPlayerDisconnect(player);
        AbilityManager.onPlayerDisconnect(player);
        SuperpowerEvents.onPlayerDisconnect(player);
        if (snailBinding != null) snailBinding.onDisconnect(player);
    }

    int soulmateAssignmentSeconds() {
        return number(profile, CustomLifeSoulmates.ID, "assign_seconds", DEFAULT_ASSIGN_SECONDS);
    }

    private boolean soulmateFlag(String name) {
        var settings = profile.settings().getOrDefault(CustomLifeSoulmates.ID, Map.of());
        return !(settings.get(name) instanceof CustomLifeProfile.Flag flag) || flag.value();
    }

    boolean shareSoulmateLives() {
        return soulmateFlag("share_lives");
    }

    boolean allowSoulmatePvp() {
        return soulmateFlag("allow_partner_pvp");
    }

    @Override public EventResult onPrePlayerDamage(ServerPlayer player, DamageSource source, float amount) {
        EventResult inBetweenResult = InBetweenManager.onPrePlayerDamage(player, source);
        if (!inBetweenResult.isPass()) return inBetweenResult;
        if (SummonAbility.isBeingSummoned(player) && !source.is(DamageTypeTags.BYPASSES_INVULNERABILITY)) return EventResult.DENY;
        if (soulmateBinding != null && soulmateBinding.deniesDamage(player, source)) return EventResult.DENY;
        if (AbilityManager.preventDamage(player, source, amount)) return EventResult.DENY;
        EventResult result = super.onPrePlayerDamage(player, source, amount);
        return SuperpowerEvents.deniesDamage(player, source) ? EventResult.DENY : result;
    }

    @Override public void onPlayerDamage(ServerPlayer player, DamageSource source, float amount) {
        super.onPlayerDamage(player, source, amount);
        AbilityManager.onPlayerDamage(player, source, amount);
        if (!LifeSeries.isClientOrDisabled()) SuperpowerEvents.onPlayerDamage(player, source, amount);
        if (soulmateBinding != null) soulmateBinding.damage(player, source, amount);
    }

    @Override public void onPlayerHeal(ServerPlayer player, float amount) {
        super.onPlayerHeal(player, amount);
        if (soulmateBinding != null) soulmateBinding.heal(player, amount);
    }

    @Override public void onPlayerDeath(ServerPlayer player, DamageSource source) {
        if (!isBonded(player.getUUID())) SummonAbility.onPlayerDeath(player);
        SnailProtectAbility.onPlayerDeath(player);
        InBetweenManager.onPlayerDeath(player);
        boolean wasAlive = ((IPlayer) player).ls$isAlive();
        if (SuperpowerEvents.beforePlayerDeath(player)) reloadPlayerTeam(player);
        super.onPlayerDeath(player, source);
        if (wasAlive && ((IPlayer) player).ls$isDead() && playsEndCredits()) InBetweenFinalDeath.onFinalDeath(player);
        WildLifeTriviaHandler.removeCursesOnDeath(player);
        SuperpowerEvents.afterPlayerDeath(player);
        if (soulmateBinding != null) soulmateBinding.death(player, source);
        if (voting != null) voting.death(player);
    }

    @Override public void onAttackEntity(ServerPlayer player, Level level, Entity entity) {
        super.onAttackEntity(player, level, entity);
        AbilityManager.onAttackEntity(player, entity);
        SuperpowerEvents.onAttackEntity(player, entity);
    }

    @Override public void onRightClickEntity(ServerPlayer player, Level level, InteractionHand hand, Entity entity,
                                             EntityHitResult hitResult) {
        super.onRightClickEntity(player, level, hand, entity, hitResult);
        SuperpowerEvents.onRightClickEntity(player, entity);
    }

    @Override public void onPlayerKilledByPlayer(ServerPlayer victim, ServerPlayer killer) {
        boolean wasAllowedToAttack = isAllowedToAttack(killer, victim, false);
        boolean wasBoogeyCure = boogeymanManager.isBoogeymanThatCanBeCured(killer, victim);
        super.onPlayerKilledByPlayer(victim, killer);
        SuperpowerEvents.onPlayerKill(victim, killer, wasAllowedToAttack, wasBoogeyCure, () -> broadcastLifeGain(killer, victim));
    }

    @Override public void onMobDeath(LivingEntity entity, DamageSource source) {
        super.onMobDeath(entity, source);
        SuperpowerEvents.onMobDeath(entity, source);
    }

    @Override public boolean shouldBeInSpectator(ServerPlayer player) {
        return !Necromancy.isRessurectedPlayer(player) && super.shouldBeInSpectator(player);
    }

    @Override public boolean modifyKeepInventory(ServerPlayer player, boolean originalKeepInventory) {
        if (Necromancy.isRessurectedPlayer(player)) {
            return WildLifeConfig.get().WILDCARD_SUPERPOWERS_ZOMBIES_KEEP_INVENTORY.get();
        }
        return super.modifyKeepInventory(player, originalKeepInventory);
    }

    @Override public EventResult modifyEntityDrops(LivingEntity entity, DamageSource damageSource) {
        if (DungeonMaster.isSummon(entity)) return EventResult.DENY;
        return super.modifyEntityDrops(entity, damageSource);
    }

    @Override public void preSubIn(ServerPlayer player) {
        super.preSubIn(player);
        AbilityManager.preSubIn(player);
    }

    @Override public void postSubIn(ServerPlayer player) {
        super.postSubIn(player);
        AbilityManager.postSubIn(player);
    }

    @Override public void tick(MinecraftServer server) {
        super.tick(server);
        if (NiceLife.forceSleepTicks > 0) NiceLife.forceSleepTicks--;
        updateMidnightHold();
        WildLifeTriviaHandler.tickSliding();
        SuperpowersWildcard.onTick();
        //? if >= 1.21.2 {
        if (server.getTickCount() % 200 == 0) CreakingPower.killUnassignedMobs();
        //?}

        // Outside the check below, since disabling the In-Between can leave a failed exit behind
        if (server.getTickCount() % 20 == 0) retryExits();

        if (usesInBetween()) {
            InBetweenManager.tick();
            InBetweenFileSync.tick();
        }

        if (!abilitiesBound()) return;
        ThrownWeaponManager.onTick();
        AbilityManager.tick();
    }

    /** The clock stops at midnight while the nighttime Trivia Bot owns the night, as in Nice Life. */
    private void updateMidnightHold() {
        boolean hold = triviaOwnsNight() && NiceLife.isMidnight();
        if (hold == midnightHeld) return;
        midnightHeld = hold;
        checkAdvanceTime();
    }

    @Override public void checkAdvanceTime() {
        boolean advanceTime = SnowfallRules.advanceDaylight(midnightHeld, currentSession.statusStarted(),
                ONLY_ADVANCE_TIME_IN_SESSION.get());
        OtherUtils.setBooleanGameRule(server.overworld(), GameRules.ADVANCE_TIME, advanceTime);
    }

    @Override public void switchOutOfSeason(Seasons changedTo) {
        super.switchOutOfSeason(changedTo);
        InBetweenManager.exitInBetweenAllPlayers();
        InBetweenFileSync.switchOutOfSeason();
        InBetweenTriviaManager.killAllBots();
        ScoreboardUtils.removeObjective(FinalLife.DEATHS_SCOREBOARD);
        ScoreboardUtils.removeObjective(InBetweenTriviaManager.LAST_TRIVIA_VISIT_SCOREBOARD);
        ThrownWeapon.returnAllWeapons();
        ThrownWeaponManager.removeAllThrowableWeaponNBTs();
    }

    public boolean abilitiesBound() {
        return abilities != null;
    }

    public boolean abilitiesUsable() {
        return abilities != null && abilities.usable();
    }

    public boolean superpowersActive() {
        return superpowers != null;
    }

    /** Zero means unlimited. */
    public int abilityEquipCap() {
        CustomLifeProfile desired = currentProfile();
        return desired == null ? 0 : number(desired, CustomLifeAbilities.ID, "equip_cap", 0);
    }

    /** How many abilities the player can still pick, the current visit included. Lives and the equip cap limit it. */
    public int abilityPicksLeft(ServerPlayer player, int held) {
        if (usesTimeLives()) return Math.max(1, timedPlanLength() - held);

        Integer lives = livesManager.getPlayerLives(player);
        int visits = lives == null ? FINAL_LIFE_PICKS - held : lives;
        int cap = abilityEquipCap();
        if (cap > 0) visits = Math.min(visits, cap - held);
        return Math.max(1, visits);
    }

    public int darkRedRepeatPercent() {
        CustomLifeProfile desired = currentProfile();
        return desired == null
                ? DEFAULT_DARK_RED_REPEAT_PERCENT
                : number(desired, CustomLifeAbilities.ID, "dark_red_repeat_percent", DEFAULT_DARK_RED_REPEAT_PERCENT);
    }

    /** With time-based lives, only a death after the next time milestone visits the In-Between. */
    @Override public boolean offersVisit(ServerPlayer player) {
        if (!usesTimeLives() || !abilitiesConfigured()) return true;
        else if (abilityDue(player)) return true;
        return sharesVisit(player.getUUID()) && companions(player.getUUID()).stream().anyMatch(this::abilityDue);
    }

    private boolean abilityDue(ServerPlayer player) {
        Integer timeLeft = livesManager.getPlayerLives(player);
        if (timeLeft == null) return false;

        long startingTime = getDefaultLives();
        int unlocked = AbilityTierPlanner.unlockedPicks(startingTime - timeLeft, startingTime, timedPlanLength());
        return AbilityManager.ownedAbilityCount(player) < unlocked;
    }

    private boolean usesTimeLives() {
        return profile != null && usesTime(profile);
    }

    // Time drains between deaths, so a time plan never stretches past Final Life's length
    private int timedPlanLength() {
        int cap = abilityEquipCap();
        return cap > 0 ? Math.min(cap, FINAL_LIFE_PICKS) : FINAL_LIFE_PICKS;
    }

    boolean triviaFlag(String name) {
        var desired = currentProfile();
        return desired != null && CustomLifeTrivia.strategyEnabled(desired, name);
    }

    int triviaTrialPercent() {
        var desired = currentProfile();
        return desired == null ? 0 : number(desired, CustomLifeTrivia.ID, "trial_percent", DEFAULT_TRIAL_PERCENT);
    }

    boolean abilitiesConfigured() {
        var desired = currentProfile();
        return desired != null && hasAbilities(desired);
    }

    private static boolean hasAbilities(CustomLifeProfile desired) {
        return desired.selection().ownership().get(CustomLifeAbilities.ID) == TwistOwnership.PERSISTENT;
    }

    public void rollSecretTaskTrial(ServerPlayer player) {
        if (!abilitiesConfigured()) return;
        int percent = number(currentProfile(), CustomSecretTasks.ID, "trial_percent", DEFAULT_TRIAL_PERCENT);
        AbilityManager.rollTrial(player, TrialSource.SECRET_TASK, percent);
    }

    /** True while the nighttime Trivia Bot decides when the night ends. */
    public boolean triviaOwnsNight() {
        return trivia != null && trivia.ownsNight();
    }

    public void finishTrivia() {
        triviaBots.finishSession();
    }

    private static Runnable endDisabledTrials(CustomLifeProfile desired) {
        return AbilityManager.retainTrialSources(trialSources(desired));
    }

    /** Drops the queued Trivia trials right away when the profile stops offering them, even if it soon does again. */
    private Runnable dropDisabledQueuedTrials(CustomLifeProfile desired) {
        boolean offered = hasAbilities(desired) && trialSources(desired).contains(TrialSource.TRIVIA_BOT);
        return offered ? () -> {} : triviaBots.dropQueuedTrials();
    }

    /** Whether a trial from this source may still be handed out. */
    boolean offersTrials(TrialSource source) {
        var desired = currentProfile();
        return desired != null && abilitiesConfigured() && trialSources(desired).contains(source);
    }

    private static Set<TrialSource> trialSources(CustomLifeProfile desired) {
        var sources = EnumSet.noneOf(TrialSource.class);
        var triviaMode = desired.selection().ownership().getOrDefault(CustomLifeTrivia.ID, TwistOwnership.DISABLED);
        if (triviaMode != TwistOwnership.DISABLED) sources.add(TrialSource.TRIVIA_BOT);
        if (hasSecretTasks(desired)) sources.add(TrialSource.SECRET_TASK);
        return sources;
    }

    @Override public String getTeamForPlayer(ServerPlayer player) {
        String special = voting == null ? null : voting.team(player);
        if (special != null) return special;
        String powerTeam = SuperpowerEvents.team(player);
        return powerTeam == null ? super.getTeamForPlayer(player) : powerTeam;
    }

    public void startVote(boolean nice) {
        if (voting == null) throw new IllegalStateException("Nice/Naughty voting is not active");
        voting.start(nice);
    }

    public boolean openVote(ServerPlayer player) {
        return voting != null && voting.open(player);
    }

    public boolean submitVote(ServerPlayer player, ServerPlayer target) {
        return voting != null && voting.submit(player, target);
    }

    public int mobSwapAnimalCapacity() {
        return mobSwap == null ? -1 : mobSwap.animalCapacity();
    }

    public boolean mobSwapFastSpawning() {
        return mobSwap != null && mobSwap.fastSpawning();
    }

    public boolean hungerActive() {
        return hunger != null && hunger.active();
    }

    public Integer hungerVersion(Item item) {
        return hunger != null && hunger.canChange(item) ? hunger.foodVersion() : null;
    }

    public boolean winterActive() {
        return winter != null && winter.active();
    }

    boolean redWinterActive() {
        return redWinter != null && redWinter.active();
    }

    public void tickWinterChunk(ServerLevel level, ChunkPos chunk, int randomTicks) {
        if (winter != null) winter.tickChunk(level, chunk, randomTicks);
    }

    public CustomSecretTasks secretTasks() {
        return secretTasks;
    }

    public void setSecretTasks(CustomSecretTasks binding) {
        secretTasks = binding;
    }

    public boolean hasSecretTasksConfigured() {
        var desired = currentProfile();
        return desired != null && hasSecretTasks(desired);
    }

    private static boolean hasSecretTasks(CustomLifeProfile desired) {
        return desired.selection().ownership().get(CustomSecretTasks.ID) == TwistOwnership.PERSISTENT;
    }

    private static void requireTaskLocations(CustomLifeProfile desired) {
        if (hasSecretTasks(desired) && !SecretKeeper.checkSecretLifePositions()) {
            throw new IllegalStateException("Set up the Secret Keeper buttons and reward location before enabling live tasks");
        }
    }

    public void initializeProfile(MinecraftServer server) {
        try {
            selectLives(readProfile(server));
        } catch (IOException | RuntimeException unavailable) {
            LifeSeries.LOGGER.debug("Custom Life profile unavailable: {}", unavailable.getMessage());
        }
    }

    @Override protected int deathLifeDelta() {
        return profile != null && usesTime(profile)
                ? number(profile, TIME_LIVES, "time_death", LimitedLifeConfig.get().TIME_DEATH.get()) : -1;
    }

    @Override protected int killLifeDelta() {
        return profile != null && usesTime(profile)
                ? number(profile, TIME_LIVES, "time_kill", LimitedLifeConfig.get().TIME_KILL.get()) : 1;
    }

    @Override protected int boogeymanDeathLifeDelta() {
        return profile != null && usesTime(profile)
                ? number(profile, TIME_LIVES, "time_death_boogeyman", LimitedLifeConfig.get().TIME_DEATH_BOOGEYMAN.get())
                : super.boogeymanDeathLifeDelta();
    }

    @Override protected int boogeymanKillLifeDelta() {
        return profile != null && usesTime(profile)
                ? number(profile, TIME_LIVES, "time_kill_boogeyman", LimitedLifeConfig.get().TIME_KILL_BOOGEYMAN.get())
                : super.boogeymanKillLifeDelta();
    }

    private static boolean selects(CustomLifeProfile desired, String twist) {
        return desired != null
                && desired.selection().ownership().getOrDefault(twist, TwistOwnership.DISABLED) != TwistOwnership.DISABLED;
    }

    private static boolean flag(CustomLifeProfile desired, String twist, String name) {
        var settings = desired.settings().getOrDefault(twist, Map.of());
        return !(settings.get(name) instanceof CustomLifeProfile.Flag flag) || flag.value();
    }

    private boolean playsEndCredits() {
        if (!entersInBetween()) return false;
        var settings = currentProfile().settings().getOrDefault(CustomLifeInBetween.ID, Map.of());
        return settings.get("end_credits") instanceof CustomLifeProfile.Flag flag && flag.value();
    }

    /** Lets everyone out of what the new profile no longer offers. Nothing is granted. */
    private void releaseDisabledVisits(CustomLifeProfile previous, CustomLifeProfile next) {
        if (!selects(previous, CustomLifeInBetween.ID)) return;

        if (!selects(next, CustomLifeInBetween.ID)) {
            releaseSummons();
            visits.all().forEach(entry -> entry.visit().close());
            visits.save();
            InBetweenManager.exitInBetweenAllPlayers();
            return;
        }
        boolean trivia = selects(next, CustomLifeTrivia.ID) && flag(next, CustomLifeTrivia.ID, "in_between");
        if (!trivia) InBetweenManager.openInstances().forEach(InBetweenTriviaManager::cancel);
    }

    /** Summons are temporary: the summoned player goes back to waiting. */
    private void releaseSummons() {
        for (UUID summoned : AbilityManager.releaseSummons()) {
            ServerPlayer player = PlayerUtils.getPlayer(summoned);
            if (player == null) continue;
            if (InBetweenManager.isInInBetween(player)) InBetweenManager.exitInBetween(player, null);
            player.setGameMode(GameType.SPECTATOR);
        }
    }

    /** Gets out whoever a closed visit left inside, such as after a failed teleport. */
    private void retryExits() {
        PlayerUtils
                .getAllPlayers()
                .stream()
                .filter(player -> player.isAlive() && visitClosed(player.getUUID()) && InBetweenManager.isInInBetween(player))
                .forEach(player -> InBetweenManager.exitInBetween(player, null));
    }

    /** Lets a visit's players out without a reward. */
    public void cancelVisit(ServerPlayer player) {
        if (!hasVisit(player)) throw new IllegalStateException(player.getScoreboardName() + " has no open visit");

        var entry = visits.find(SummonAbility.getUUIDOrSummonerUUID(player.getUUID()));
        if (entry != null) {
            entry.visit().close();
            visits.save();
        }
        if (InBetweenManager.isInInBetween(player)) InBetweenManager.exitInBetween(player, null);
    }

    public boolean hasVisit(ServerPlayer player) {
        return visits.find(SummonAbility.getUUIDOrSummonerUUID(player.getUUID())) != null
                || InBetweenManager.isInInBetween(player);
    }

    @Override public boolean usesInBetween() {
        return selects(currentProfile(), CustomLifeInBetween.ID);
    }

    @Override public boolean entersInBetween() {
        return inBetween != null;
    }

    @Override public int getDeaths(ServerPlayer player) {
        Integer deaths = ScoreboardUtils.getScore(player, FinalLife.DEATHS_SCOREBOARD);
        return deaths == null ? 0 : deaths;
    }

    @Override public void setDeaths(ServerPlayer player, int deaths) {
        ScoreboardUtils.setScore(player, FinalLife.DEATHS_SCOREBOARD, deaths);
    }

    /** Soulmate Bond and the In-Between together are what pairs share visits, cooldowns and Summon. */
    public boolean isBonded(UUID player) {
        return soulmateBinding != null && soulmateBinding.partnerOf(player) != null && usesInBetween();
    }

    /** The soulmate whose cooldown this ability spends too, or null. */
    public UUID sharedCooldownPartner(UUID player, Abilities ability) {
        return SHARED_COOLDOWNS.contains(ability) && isBonded(player) ? soulmateBinding.partnerOf(player) : null;
    }

    /** The pair has one Summon between them. */
    public void onSummoned(ServerPlayer summoner) {
        if (isBonded(summoner.getUUID())) AbilityManager.spendSummon(soulmateBinding.partnerOf(summoner.getUUID()));
    }

    @Override public UUID visitOwner(UUID player) {
        if (InBetweenFinalDeath.hasFinalDied(player)) return player;
        UUID summoner = SummonAbility.getUUIDOrSummonerUUID(player);
        var entry = visits.find(summoner);
        return entry == null ? summoner : entry.visit().owner();
    }

    @Override public List<ServerPlayer> companions(UUID player) {
        if (InBetweenFinalDeath.hasFinalDied(player)) return List.of();
        var entry = visits.find(player);
        if (entry == null) return InBetweenSeason.super.companions(player);
        return entry
                .visit()
                .participants()
                .stream()
                .flatMap(participant -> Stream.of(
                        participant.equals(player) ? null : PlayerUtils.getPlayer(participant),
                        SummonAbility.getSoulmate(participant)))
                .filter(Objects::nonNull)
                .distinct()
                .toList();
    }

    @Override public boolean sharesVisit(UUID player) {
        if (InBetweenFinalDeath.hasFinalDied(player)) return false;
        return visits.find(SummonAbility.getUUIDOrSummonerUUID(player)) != null;
    }

    @Override public boolean awaitsVisit(UUID player) {
        var entry = visits.find(player);
        return entry != null && !entry.visit().closed();
    }

    @Override public boolean visitClosed(UUID player) {
        var entry = visits.find(player);
        return entry != null && entry.visit().closed();
    }

    @Override public void onVisitStarted(ServerPlayer player) {
        UUID id = player.getUUID();
        if (InBetweenFinalDeath.hasFinalDied(id) || visits.find(id) != null || !isBonded(id)) return;
        UUID partner = soulmateBinding.partnerOf(id);
        if (!isEliminated(partner)) visits.open(id, partner);
    }

    /** Whether the player has run out of lives, online or not. Players without assigned lives have not. */
    private boolean isEliminated(UUID player) {
        ServerPlayer online = PlayerUtils.getPlayer(player);
        Integer lives = online == null
                ? livesManager.getScoreLives(PlayerUtils.getNameFromUUIDOrRaw(player))
                : livesManager.getPlayerLives(online);
        return lives != null && lives <= 0;
    }

    @Override public void onVisitLeft(UUID player) {
        visits.depart(player);
    }

    @Override public boolean onSharedCommit(List<ServerPlayer> soulmates, UUID driver, InBetweenChoice choice) {
        if (choice.ability() != null) {
            var participants = soulmates
                    .stream()
                    .map(ServerPlayer::getUUID)
                    .toList();
            var entry = visits.find(driver);
            var reward = new VisitReward(
                    entry == null ? null : entry.visit().id(),
                    choice.ability().ability().name());
            if (!visits.rewards().add(participants, reward.encode())) {
                LifeSeries.LOGGER.error("Could not save the shared visit reward, so the visit stays open");
                return false;
            }
        }
        closeVisit(driver);
        soulmates.forEach(this::deliverPendingReward);
        return true;
    }

    @Override public void deliverPendingReward(ServerPlayer player) {
        visits.rewards().deliver(player.getUUID(), encoded -> {
            var pending = VisitReward.decode(encoded);
            visits.close(pending.visit());
            Abilities ability = Abilities.valueOf(pending.reward());
            AbilityManager.addAbility(player, ability, true);
            return AbilityManager.ownsAbility(player, ability) && AbilityManager.saveStoredAbilities();
        });
    }

    private void closeVisit(UUID player) {
        var entry = visits.find(player);
        if (entry == null || entry.visit().closed()) return;
        entry.visit().close();
        visits.save();
    }

    @Override public List<ServerPlayer> agreeingSoulmates(UUID player) {
        var entry = visits.find(player);
        if (entry == null || entry.visit().closed()) return null;
        var soulmates = entry
                .visit()
                .participants()
                .stream()
                .map(PlayerUtils::getPlayer)
                .filter(InBetweenManager::isInInBetween)
                .toList();
        return soulmates.size() == entry.visit().participants().size() ? soulmates : null;
    }

    @Override public boolean usesInBetweenTrivia() {
        var desired = currentProfile();
        if (desired == null) return false;
        boolean available = trivia != null || desired.selection().persistent().contains(CustomLifeTrivia.ID);
        return available && triviaFlag("in_between");
    }

    /** A shared visit keeps its abilities while either soulmate still has room for one. */
    @Override public boolean replacesChoicesWithTrivia(ServerPlayer player) {
        if (!usesInBetweenTrivia()) return false;
        var entry = visits.find(player.getUUID());
        if (entry == null) return AbilityManager.equipCapReached(player);
        return entry
                .visit()
                .participants()
                .stream()
                .map(PlayerUtils::getPlayer)
                .filter(Objects::nonNull)
                .allMatch(AbilityManager::equipCapReached);
    }

    @Override public boolean usesWildLifeTrivia() {
        return true;
    }

    @Override public OptionalInt agreeOnAnswer(UUID player, int answer) {
        var entry = visits.find(player);
        if (entry == null) return OptionalInt.of(answer);
        var agreed = entry.visit().answer(player, answer,
                participant -> InBetweenManager.isInInBetween(PlayerUtils.getPlayer(participant)));
        visits.save();
        return agreed;
    }

    @Override public boolean sharedTriviaPending(UUID player) {
        var entry = visits.find(player);
        return entry != null && !entry.visit().closed() && !entry.visit().triviaResolved();
    }

    @Override public void resolveSharedTrivia(UUID player) {
        var entry = visits.find(player);
        if (entry == null) return;
        entry.visit().resolveTrivia();
        visits.save();
    }

    @Override public TriviaQuestion sharedQuestion(UUID player) {
        var entry = visits.find(player);
        return entry == null ? null : entry.question();
    }

    @Override public void setSharedQuestion(UUID player, TriviaQuestion question) {
        var entry = visits.find(player);
        if (entry != null) visits.setQuestion(entry, question);
    }

    public void startComposition() {
        rotation.apply(CustomLifeObjectives.effectiveProfile(profile), rotationLimit(profile));
        endDisabledTrials(profile);
    }

    public CustomLifeProfile prepareRecovery(MinecraftServer server, Session session) throws IOException {
        var saved = readProfile(server);
        prepareRuntime(session);
        return saved;
    }

    public CustomLifeProfile effectiveProfile(CustomLifeProfile saved) {
        return CustomLifeObjectives.effectiveProfile(saved);
    }

    public void recoverComposition(CustomLifeProfile saved) {
        rotation.recover(effectiveProfile(saved));
        profile = saved;
    }

    public boolean hasSimpleTraders() {
        return traderTag != null;
    }

    public void tickComposition() {
        if (rotation == null) return;

        tickRotation();
        tickRandomEvents();
    }

    private void tickRotation() {
        if (callback == null) {
            rotation.tick();
            return;
        }
        var runtime = owner.getTwistRuntime();
        if (!runtime.clock().running()) return;
        int duration = owner.isInfiniteSession() ? 144000 : owner.getSessionLength().getTicks();
        double turnOff = number(profile, CallbackRotation.ID, "turn_off_percent", DEFAULT_TURN_OFF_PERCENT) / 100.0;
        int nextLimit = callback.schedule.tick(runtime.clock().elapsedTicks(), duration, turnOff,
                profile.rotation().maxConcurrent());
        if (nextLimit >= 0) rotation.rotate(nextLimit);
    }

    private void tickRandomEvents() {
        var runtime = owner.getTwistRuntime();
        if (randomEvents == null || !runtime.clock().running()) return;

        var schedule = randomEvents.schedule;
        var rules = CustomLifeRandomEvents.rules(profile);
        long elapsed = runtime.clock().elapsedTicks();
        String previous = schedule.event();
        if (!schedule.tick(elapsed, rules, CustomLifeRandomEvents.candidates(profile), rnd)) return;

        try {
            rotation.refresh();
        } catch (RuntimeException failure) {
            LifeSeries.LOGGER.error("Could not change the Custom Life random event", failure);
            schedule.end(elapsed, rules);
            rotation.refresh();
            return;
        }
        announceRandomEvent(previous, schedule.event());
    }

    private void announceRandomEvent(String previous, String next) {
        CustomLifeEditor.refreshCommands();
        LifeSeriesNetworkHandlerServer.sendUpdatePackets();

        if (!next.isEmpty()) {
            WildcardManager.showCryptTitle(ModifiableText.WILDLIFE_WILDCARD_ACTIVATE_CRYPT_TITLE.get());
        }
        else if (!owner.getTwistRuntime().manager().isActive(previous)) {
            PlayerUtils.broadcastMessage(Component.literal("§7The random event is over."));
        }
    }

    private int rotationLimit(CustomLifeProfile candidate) {
        int cap = candidate.rotation().maxConcurrent();
        if (!candidate.selection().persistent().contains(CallbackRotation.ID)) return cap;
        if (callback == null) return 1;
        var live = owner.getTwistRuntime().checkpoint();
        int rotating = (int) new net.mat0u5.lifeseries.seasons.twist.TwistSelection(live.ownership())
                .rotating()
                .stream()
                .filter(candidate.selection().rotating()::contains)
                .count();
        return callback.schedule.activeLimit(cap, rotating);
    }

    private static boolean sessionRunning() {
        return LifeSeries.currentSession.statusStarted() || LifeSeries.currentSession.statusPaused();
    }

    /** Throws the reason a candidate cannot be applied right now, without changing anything. */
    void requireLiveApplicable(CustomLifeProfile candidate) {
        validateBindings(candidate);

        if (LifeSeries.currentSession.isStarting()) {
            throw new IllegalStateException("Profile edits must wait until the session countdown completes");
        }
        if (!sessionRunning()) return;
        requireTaskLocations(candidate);

        if (usesTime(profile) != usesTime(candidate)) {
            throw new IllegalArgumentException("Changing the life unit requires a new session");
        }
    }

    public boolean votingActive() {
        return voting != null;
    }

    public CustomLifeProfiles.Transition applyLive(CustomLifeProfile candidate) {
        requireLiveApplicable(candidate);
        if (!sessionRunning()) {
            LivesManager previousLives = livesManager;
            CustomLifeProfile cached = profile;
            var saved = currentProfile();
            // CLARIFICATION: a failed start leaves its profile cached, which would outlive this edit
            profile = null;
            selectLives(candidate);
            Runnable restoreQueuedTrials = dropDisabledQueuedTrials(candidate);
            return transition(
                    () -> {
                        restoreQueuedTrials.run();
                        useLivesManager(previousLives);
                        profile = cached;
                    },
                    () -> releaseDisabledVisits(saved, candidate));
        }
        var previous = profile;
        var replaced = currentProfile();
        Runnable rollback = rotation.apply(effectiveProfile(candidate), rotationLimit(candidate));
        profile = candidate;
        Runnable restoreTrials = endDisabledTrials(candidate);
        Runnable restoreQueuedTrials = dropDisabledQueuedTrials(candidate);
        return transition(
                () -> {
                    rollback.run();
                    restoreQueuedTrials.run();
                    restoreTrials.run();
                    profile = previous;
                },
                () -> releaseDisabledVisits(replaced, candidate));
    }

    private static CustomLifeProfiles.Transition transition(Runnable rollback, Runnable commit) {
        return new CustomLifeProfiles.Transition() {
            @Override public void rollback() { rollback.run(); }

            @Override public void commit() { commit.run(); }
        };
    }

    public CustomLifeProfile chooseObjective(CustomLifeProfile desired, String objective) {
        var settings = new java.util.LinkedHashMap<>(desired.settings());
        var boogeyman = new java.util.LinkedHashMap<>(
                settings.getOrDefault(CustomLifeObjectives.BOOGEYMAN, Map.of()));
        var mode = boogeyman.get("activation_mode");
        if (mode instanceof CustomLifeProfile.Text text && !text.value().equals("executor_choice")) {
            throw new IllegalStateException("The profile is not in Executor Choice mode");
        }
        if (desired.selection().ownership().get(objective) != TwistOwnership.PERSISTENT) {
            throw new IllegalArgumentException("The selected objective is not enabled");
        }
        boogeyman.put("choice", new CustomLifeProfile.Text(objective));
        settings.put(CustomLifeObjectives.BOOGEYMAN, Map.copyOf(boogeyman));
        return new CustomLifeProfile(desired.schemaVersion(), desired.id(), desired.selection(), desired.rotation(), settings);
    }

    public void finishObjectives() {
        boogeymanManager.sessionEnd();
        secretSociety.sessionEnd();
    }

    public int giftLifeAmount() {
        CustomLifeProfile desired = profile;
        if (desired == null) {
            try { desired = readProfile(server); }
            catch (IOException | RuntimeException unavailable) { return 1; }
        }
        return usesTime(desired) ? Math.max(0,
                -number(desired, TIME_LIVES, "time_death", LimitedLifeConfig.get().TIME_DEATH.get())) : 1;
    }

    @Override
    public void sessionEnd() {
        releaseSummons();
        profile = null;
        if (owner != null) {
            rotation = new CustomLifeRotationController(owner.getTwistRuntime(), new Random(), DEFAULT_ROTATION_TICKS);
        }
        super.sessionEnd();
    }

    @Override public boolean hasTwist(String id) {
        return selects(currentProfile(), id) || randomEvents != null && randomEvents.schedule.event().equals(id);
    }

    /** Always available, since activating one is how a profile gains it. */
    @Override public boolean hasWildcards() { return true; }

    @Override public boolean hasScheduledTrivia() { return hasTwist(TwistIds.TRIVIA_BOT) && triviaFlag("scheduled"); }

    @Override public boolean hasNighttimeTrivia() { return hasTwist(TwistIds.TRIVIA_BOT) && triviaFlag("nighttime"); }

    @Override public boolean supportsManualVotes() { return true; }

    @Override public SoulmateControl soulmates() { return soulmateBinding; }

    @Override public VoteListControl voteLists() { return voting; }

    @Override public void spawnSnail(ServerPlayer player) {
        if (snailBinding == null) super.spawnSnail(player);
        else snailBinding.spawnFor(player);
    }

    @Override public void replaceSnail(ServerPlayer player, Snail previous, BlockPos pos) {
        if (snailBinding != null && snailBinding.replace(player, previous, pos)) return;

        super.replaceSnail(player, previous, pos);
    }

    @Override public void despawnSnails(ServerPlayer player) {
        if (snailBinding != null) snailBinding.despawnFor(player.getUUID());
        super.despawnSnails(player);
    }

    @Override public boolean randomizeFood() {
        if (hunger == null || !hunger.active()) return false;

        hunger.reroll();
        return true;
    }

    @Override public boolean swapMobs() { return mobSwap != null && mobSwap.trigger(); }

    @Override public void spawnTriviaBot(ServerPlayer player) {
        if (trivia == null) super.spawnTriviaBot(player);
        else trivia.visit(player);
    }

    @Override public void chooseWildcard(Wildcards wildcard) {
        try {
            CustomLifeWildcards.setOwnership(() -> true, List.of(wildcard), TwistOwnership.PERSISTENT);
        } catch (IOException | IllegalArgumentException | IllegalStateException failure) {
            PlayerUtils.broadcastMessageToAdmins(Component.literal("Custom Life: " + failure.getMessage()));
        }
    }
}
