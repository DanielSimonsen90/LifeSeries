package net.mat0u5.lifeseries.seasons.season.customlife;

import net.mat0u5.lifeseries.LifeSeries;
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
import net.mat0u5.lifeseries.seasons.util.LivesManager;
import net.mat0u5.matlib.events.EventResult;
import net.minecraft.world.damagesource.DamageSource;
import net.mat0u5.lifeseries.seasons.season.wildlife.wildcards.wildcard.sponsors.SponsorGames;
import net.mat0u5.lifeseries.seasons.session.Session;
import net.mat0u5.lifeseries.seasons.twist.CallbackRotation;
import net.mat0u5.lifeseries.seasons.twist.CustomLifeProfile;
import net.mat0u5.lifeseries.seasons.twist.CustomLifeRotationController;
import net.mat0u5.lifeseries.seasons.twist.TwistOwnership;
import net.mat0u5.lifeseries.seasons.twist.TwistActivationContext;
import net.mat0u5.lifeseries.seasons.twist.TrialSource;
import net.mat0u5.lifeseries.utils.interfaces.IPlayer;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.item.Item;

import java.io.IOException;
import java.util.EnumSet;
import java.util.Map;
import java.util.Random;

import static net.mat0u5.matlib.MatLib.server;

public final class CustomLife extends Season {
    public static final String COUNT_LIVES = "count_based_lives";
    public static final String TIME_LIVES = "time_based_lives";
    public static final String TIME_DILATION = "time_dilation";
    private static final long DEFAULT_ROTATION_TICKS = 5 * 60 * 20L;
    private static final int DEFAULT_TRIAL_PERCENT = 10;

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
    CustomLifeSoulmates soulmateBinding;
    CustomLifeFinalProgression finalProgression;
    CustomLifeHunger hunger;
    CustomLifeVoting voting;
    CustomLifeMobSwap mobSwap;
    CustomLifeWinter winter;
    CustomLifeRedWinter redWinter;
    private CustomSecretTasks secretTasks;
    CustomLifeAbilities abilities;
    CustomLifeTrivia trivia;
    final CustomLifeTriviaBots triviaBots = new CustomLifeTriviaBots();

    @Override public Seasons getSeason() { return Seasons.CUSTOM_LIFE; }

    @Override public SeasonConfig createConfig() {
        return new SeasonConfig(Seasons.CUSTOM_LIFE) {};
    }

    @Override public LivesManager createLivesManager() {
        return new LivesManager() {
            @Override public String getTeamForLives(Integer lives) {
                return finalProgression == null ? super.getTeamForLives(lives) : finalProgression.teamForLives(lives);
            }
        };
    }

    private CustomLifeProfile readProfile(MinecraftServer server) throws IOException {
        var saved = CustomLifeProfileConfig.profiles(server).read().orElseThrow(
                () -> new IllegalStateException("Save a Custom Life profile before starting the session"));
        validateBindings(saved.profile());
        return saved.profile();
    }

    private static void validateBindings(CustomLifeProfile candidate) {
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
            boolean persistentOnly = CustomLifeObjectives.BOOGEYMAN.equals(id) || CustomLifeObjectives.SOCIETY.equals(id)
                    || CustomSecretTasks.ID.equals(id) || CustomLifeSoulmates.ID.equals(id)
                    || CustomLifeFinalProgression.ID.equals(id) || CustomLifeWinter.ID.equals(id)
                    || CustomLifeRedWinter.ID.equals(id) || CustomLifeVoting.ID.equals(id)
                    || CustomLifeAbilities.ID.equals(id);
            if (persistentOnly && mode != TwistOwnership.DISABLED && mode != TwistOwnership.PERSISTENT) {
                throw new IllegalArgumentException(id + " requires persistent ownership");
            }
            if (mode != TwistOwnership.DISABLED && CustomLifeSizeShifting.ID.equals(id)
                    && !CustomLifeSizeShifting.supported()) {
                throw new IllegalArgumentException("Size Shifting requires Minecraft 1.21.2 or newer");
            }
            if (mode != TwistOwnership.DISABLED && SponsorGames.CUSTOM_ID.equals(id)
                    && !SponsorGames.supportsCustomBinding()) {
                throw new IllegalArgumentException("Sponsor Games requires Minecraft 1.20.5 or newer");
            }
            if (mode != TwistOwnership.DISABLED && !persistentOnly
                    && !COUNT_LIVES.equals(id) && !TIME_LIVES.equals(id) && !TIME_DILATION.equals(id)
                    && !CustomLifeTraders.ID.equals(id) && !CustomLifeSizeShifting.ID.equals(id)
                    && !SponsorGames.CUSTOM_ID.equals(id) && !CustomLifeSnails.ID.equals(id)
                    && !CallbackRotation.ID.equals(id) && !CustomLifeHunger.ID.equals(id) && !CustomLifeMobSwap.ID.equals(id)
                    && !CustomLifeTrivia.ID.equals(id)) {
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
        runtime.register(CustomLifeProfileConfig.definition(CustomLifeFinalProgression.ID), () -> new CustomLifeFinalProgression(this));
        runtime.register(CustomLifeProfileConfig.definition(CustomLifeVoting.ID), () -> new CustomLifeVoting(this));
        runtime.register(CustomLifeProfileConfig.definition(CustomLifeMobSwap.ID), () -> new CustomLifeMobSwap(this));
        runtime.register(CustomLifeProfileConfig.definition(CustomLifeHunger.ID), () -> new CustomLifeHunger(this));
        runtime.register(CustomLifeProfileConfig.definition(CustomLifeWinter.ID), () -> new CustomLifeWinter(this));
        runtime.register(CustomLifeProfileConfig.definition(CustomLifeRedWinter.ID), () -> new CustomLifeRedWinter(this));
        runtime.register(CustomLifeProfileConfig.definition(CustomLifeAbilities.ID), () -> new CustomLifeAbilities(this));
        runtime.register(CustomLifeProfileConfig.definition(CustomLifeTrivia.ID), () -> new CustomLifeTrivia(this));
        runtime.register(CustomLifeProfileConfig.definition(CustomLifeObjectives.BOOGEYMAN),
                () -> CustomLifeObjectives.boogeyman(this));
        runtime.register(CustomLifeProfileConfig.definition(CustomLifeObjectives.SOCIETY),
                () -> CustomLifeObjectives.society(this));
        runtime.register(CustomLifeProfileConfig.definition(CustomSecretTasks.ID), () -> new CustomSecretTasks(this));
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
        CustomLifeProfile desired = currentProfile();
        if (desired == null) return null;
        return usesTime(desired)
                ? number(desired, TIME_LIVES, "time_default", LimitedLifeConfig.get().TIME_DEFAULT.get())
                : number(desired, COUNT_LIVES, "default_lives",
                        desired.selection().persistent().contains(CustomLifeFinalProgression.ID)
                                ? CustomLifeFinalProgression.STARTING_LIVES : LifeSeries.seasonConfig.DEFAULT_LIVES.get());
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
            return readProfile(server);
        } catch (IOException | RuntimeException unavailable) {
            return null;
        }
    }

    private static boolean usesTime(CustomLifeProfile desired) {
        return desired.selection().ownership().get(TIME_LIVES) == TwistOwnership.PERSISTENT;
    }

    private static int number(CustomLifeProfile desired, String twist, String key, int fallback) {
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
        if (server != null) initializeProfile(server);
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
        if (sizeShifting != null) sizeShifting.reattach(player);
        if (secretSociety.isMember(player)) player.addTag("society_member");
        else player.removeTag("society_member");
    }

    @Override public void onPlayerRespawn(ServerPlayer player) {
        super.onPlayerRespawn(player);
        if (snailBinding != null) snailBinding.onRespawn(player);
        if (sizeShifting != null) sizeShifting.reattach(player);
        if (secretTasks != null && LifeSeries.currentSession.statusStarted()) {
            secretTasks.onPlayerRespawn(player);
        }
    }

    @Override public boolean isAllowedToAttack(ServerPlayer attacker, ServerPlayer victim, boolean allowSelfDefense) {
        Boolean rule = voting == null ? null : voting.attackRule(victim);
        if (rule != null) return rule;
        return secretTasks != null && LifeSeries.currentSession.statusStarted() && secretTasks.isInfected(attacker)
                || super.isAllowedToAttack(attacker, victim, allowSelfDefense);
    }

    @Override public void onPlayerDisconnect(ServerPlayer player) {
        if (hunger != null) hunger.release(player);
        if (voting != null) voting.releaseGlow(player);
        super.onPlayerDisconnect(player);
        ThrownWeapon.returnWeapons(player);
        AbilityManager.onPlayerDisconnect(player);
        if (snailBinding != null) snailBinding.onDisconnect(player);
    }

    int soulmateAssignmentSeconds() {
        return number(profile, CustomLifeSoulmates.ID, "assign_seconds", 60);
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
        if (soulmateBinding != null && soulmateBinding.deniesDamage(player, source)) return EventResult.DENY;
        if (AbilityManager.preventDamage(player, source, amount)) return EventResult.DENY;
        return super.onPrePlayerDamage(player, source, amount);
    }

    @Override public void onPlayerDamage(ServerPlayer player, DamageSource source, float amount) {
        super.onPlayerDamage(player, source, amount);
        AbilityManager.onPlayerDamage(player, source, amount);
        if (soulmateBinding != null) soulmateBinding.damage(player, source, amount);
    }

    @Override public void onPlayerHeal(ServerPlayer player, float amount) {
        super.onPlayerHeal(player, amount);
        if (soulmateBinding != null) soulmateBinding.heal(player, amount);
    }

    @Override public void onPlayerDeath(ServerPlayer player, DamageSource source) {
        SnailProtectAbility.onPlayerDeath(player);
        super.onPlayerDeath(player, source);
        WildLifeTriviaHandler.removeCursesOnDeath(player);
        if (soulmateBinding != null) soulmateBinding.death(player, source);
        if (voting != null) voting.death(player);
    }

    @Override public void onAttackEntity(ServerPlayer player, Level level, Entity entity) {
        super.onAttackEntity(player, level, entity);
        AbilityManager.onAttackEntity(player, entity);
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
        WildLifeTriviaHandler.tickSliding();

        if (!abilitiesBound()) return;
        ThrownWeaponManager.onTick();
        AbilityManager.tick();
    }

    @Override public void switchOutOfSeason(Seasons changedTo) {
        super.switchOutOfSeason(changedTo);
        ThrownWeapon.returnAllWeapons();
        ThrownWeaponManager.removeAllThrowableWeaponNBTs();
    }

    public boolean abilitiesBound() {
        return abilities != null;
    }

    public boolean abilitiesUsable() {
        return abilities != null && abilities.usable();
    }

    /** Zero means unlimited. */
    public int abilityEquipCap() {
        CustomLifeProfile desired = currentProfile();
        return desired == null ? 0 : number(desired, CustomLifeAbilities.ID, "equip_cap", 0);
    }

    boolean triviaFlag(String name) {
        var desired = currentProfile();
        if (desired == null) return false;
        var settings = desired.settings().getOrDefault(CustomLifeTrivia.ID, Map.of());
        return !(settings.get(name) instanceof CustomLifeProfile.Flag flag) || flag.value();
    }

    int triviaTrialPercent() {
        var desired = currentProfile();
        return desired == null ? 0 : number(desired, CustomLifeTrivia.ID, "trial_percent", DEFAULT_TRIAL_PERCENT);
    }

    boolean abilitiesConfigured() {
        var desired = currentProfile();
        return desired != null
                && desired.selection().ownership().get(CustomLifeAbilities.ID) == TwistOwnership.PERSISTENT;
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
        var sources = EnumSet.noneOf(TrialSource.class);
        var triviaMode = desired.selection().ownership().getOrDefault(CustomLifeTrivia.ID, TwistOwnership.DISABLED);
        if (triviaMode != TwistOwnership.DISABLED) sources.add(TrialSource.TRIVIA_BOT);
        if (hasSecretTasks(desired)) sources.add(TrialSource.SECRET_TASK);
        return AbilityManager.retainTrialSources(sources);
    }

    @Override public String getTeamForPlayer(ServerPlayer player) {
        String special = voting == null ? null : voting.team(player);
        return special == null ? super.getTeamForPlayer(player) : special;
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
        if (callback == null) {
            rotation.tick();
            return;
        }
        var runtime = owner.getTwistRuntime();
        if (!runtime.clock().running()) return;
        int duration = owner.isInfiniteSession() ? 144000 : owner.getSessionLength().getTicks();
        double turnOff = number(profile, CallbackRotation.ID, "turn_off_percent", 75) / 100.0;
        int nextLimit = callback.schedule.tick(runtime.clock().elapsedTicks(), duration, turnOff,
                profile.rotation().maxConcurrent());
        if (nextLimit >= 0) rotation.rotate(nextLimit);
    }

    private int rotationLimit(CustomLifeProfile candidate) {
        int cap = candidate.rotation().maxConcurrent();
        if (!candidate.selection().persistent().contains(CallbackRotation.ID)) return cap;
        if (callback == null) return 1;
        var live = owner.getTwistRuntime().checkpoint();
        return callback.schedule.activeLimit(cap, new net.mat0u5.lifeseries.seasons.twist.TwistSelection(live.ownership())
                .rotating().size());
    }

    public Runnable applyLive(CustomLifeProfile candidate) {
        validateBindings(candidate);
        if (LifeSeries.currentSession.isStarting()) {
            throw new IllegalStateException("Profile edits must wait until the session countdown completes");
        }
        if (!LifeSeries.currentSession.statusStarted() && !LifeSeries.currentSession.statusPaused()) {
            LivesManager previousLives = livesManager;
            selectLives(candidate);
            return () -> useLivesManager(previousLives);
        }
        var previous = profile;
        requireTaskLocations(candidate);
        if (usesTime(previous) != usesTime(candidate)) {
            throw new IllegalArgumentException("Changing the life unit requires a new session");
        }
        Runnable rollback = rotation.apply(effectiveProfile(candidate), rotationLimit(candidate));
        profile = candidate;
        Runnable restoreTrials = endDisabledTrials(candidate);
        return () -> {
            rollback.run();
            restoreTrials.run();
            profile = previous;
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
        profile = null;
        if (owner != null) {
            rotation = new CustomLifeRotationController(owner.getTwistRuntime(), new Random(), DEFAULT_ROTATION_TICKS);
        }
        super.sessionEnd();
    }
}
