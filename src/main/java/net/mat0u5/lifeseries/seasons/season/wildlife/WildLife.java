package net.mat0u5.lifeseries.seasons.season.wildlife;

import net.mat0u5.lifeseries.seasons.twist.TwistIds;
import java.util.Set;
import net.mat0u5.lifeseries.utils.world.WorldTickRate;
import net.mat0u5.lifeseries.LifeSeries;
import net.mat0u5.lifeseries.config.SeasonConfig;
import net.mat0u5.lifeseries.config.modifiable.ModifiableText;
import net.mat0u5.lifeseries.entity.snail.Snail;
import net.mat0u5.lifeseries.entity.triviabot.server.trivia.TriviaHandler;
import net.mat0u5.lifeseries.entity.triviabot.server.trivia.WildLifeTriviaHandler;
import net.mat0u5.lifeseries.seasons.season.Season;
import net.mat0u5.lifeseries.seasons.season.Seasons;
import net.mat0u5.lifeseries.seasons.season.wildlife.wildcards.WildcardManager;
import net.mat0u5.lifeseries.seasons.season.wildlife.wildcards.wildcard.*;
import net.mat0u5.lifeseries.seasons.season.wildlife.wildcards.wildcard.snails.PreBuiltSnailSkins;
import net.mat0u5.lifeseries.seasons.season.wildlife.wildcards.wildcard.snails.Snails;
import net.mat0u5.lifeseries.seasons.season.wildlife.wildcards.wildcard.superpowers.SuperpowerEvents;
import net.mat0u5.lifeseries.seasons.season.wildlife.wildcards.wildcard.superpowers.SuperpowersWildcard;
import net.mat0u5.lifeseries.seasons.season.wildlife.wildcards.wildcard.superpowers.superpower.*;
import net.mat0u5.lifeseries.seasons.season.wildlife.wildcards.wildcard.trivia.TriviaWildcard;
import net.mat0u5.lifeseries.seasons.session.SessionAction;
import net.mat0u5.lifeseries.seasons.util.LivesManager;
import net.mat0u5.lifeseries.utils.interfaces.IPlayer;
import net.mat0u5.lifeseries.utils.player.PlayerUtils;
import net.mat0u5.matlib.events.EventResult;
import net.mat0u5.matlib.utils.other.Time;
import net.mat0u5.matlib.utils.player.AttributeUtils;
import net.mat0u5.matlib.utils.player.PermissionManager;
import net.mat0u5.matlib.utils.player.ScoreboardUtils;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.boss.enderdragon.EnderDragon;
import net.minecraft.world.entity.boss.wither.WitherBoss;
import net.minecraft.world.entity.monster.warden.Warden;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.EntityHitResult;

import java.util.ArrayList;
import java.util.List;

import static net.mat0u5.lifeseries.LifeSeries.currentSession;
import net.mat0u5.matlib.utils.player.*;

//? if >= 1.21.2 {
import net.minecraft.server.level.ServerLevel;
//?}

public class WildLife extends Season {
    @Override
    public Seasons getSeason() {
        return Seasons.WILD_LIFE;
    }

    @Override
    public SeasonConfig createConfig() {
        Snails.loadConfig();
        return new WildLifeConfig();
    }

    @Override
    public void onConfigFilesReset() {
        TriviaWildcard.clearUsedQuestionConfigs();
    }

    @Override
    public LivesManager createLivesManager() {
        return new WildLifeLivesManager();
    }

    @Override
    public void initialize() {
        super.initialize();
        Snails.loadConfig();
        Snails.loadSnailNames();
        WildLifeTriviaHandler.initializeItemSpawner();
        PreBuiltSnailSkins.initialize();
    }

    @Override
    public void switchOutOfSeason(Seasons changedTo) {
        super.switchOutOfSeason(changedTo);
        WorldTickRate.reset();
        Snails.killAllSnails();
        TriviaWildcard.killAllTriviaSnails();
        TriviaWildcard.killAllBots();
        //? if > 1.20.3 {
        PlayerUtils.getAllPlayers().forEach(player -> SizeShifting.setPlayerSize(player, 1));
        //?}
    }

    @Override
    public void onPlayerJoin(ServerPlayer player) {
        super.onPlayerJoin(player);
        WildcardManager.onPlayerJoin(player);
    }

    @Override
    public void onPlayerFinishJoining(ServerPlayer player, boolean showMessages) {
        super.onPlayerFinishJoining(player, showMessages);
        WildcardManager.onPlayerFinishJoining(player);
    }

    @Override
    public boolean isAllowedToAttack(ServerPlayer attacker, ServerPlayer victim, boolean allowSelfDefense) {
        if (SuperpowerEvents.allowsAttack(attacker, victim)) return true;
        return super.isAllowedToAttack(attacker, victim, allowSelfDefense);
    }

    @Override
    public void onPlayerKilledByPlayer(ServerPlayer victim, ServerPlayer killer) {
        boolean wasAllowedToAttack = isAllowedToAttack(killer, victim, false);
        boolean wasBoogeyCure = boogeymanManager.isBoogeymanThatCanBeCured(killer, victim);
        super.onPlayerKilledByPlayer(victim, killer);
        SuperpowerEvents.onPlayerKill(victim, killer, wasAllowedToAttack, wasBoogeyCure, () -> broadcastLifeGain(killer, victim));
    }

    @Override
    public void onMobDeath(LivingEntity entity, DamageSource source) {
        super.onMobDeath(entity, source);
        SuperpowerEvents.onMobDeath(entity, source);
    }

    @Override
    public boolean shouldBeInSpectator(ServerPlayer player) {
        if (!PermissionManager.isAdmin(player)) {
            if (((IPlayer) player).ls$hasAssignedLives() && ((IPlayer) player).ls$isDead() && !Necromancy.isRessurectedPlayer(player)) {
                return true;
            }
            if (((IPlayer) player).ls$isWatcher()) {
                return true;
            }
        }
        return false;
    }



    @Override
    public void tickSessionOn(MinecraftServer server) {
        super.tickSessionOn(server);
        WildcardManager.tickSessionOn();
    }

    @Override
    public void tick(MinecraftServer server) {
        super.tick(server);
        WildcardManager.tick();
    }

    @Override
    public boolean sessionStart() {
        super.sessionStart();
        WildcardManager.onSessionStart();
        return true;
    }

    @Override
    public void addSessionActions() {
        super.addSessionActions();
        if (net.mat0u5.lifeseries.garden.GardenEventService.wildlife()) return;
        currentSession.addSessionActionIfTime(
                new SessionAction.Invisible(Time.minutes(WildcardManager.ACTIVATE_WILDCARD_MINUTE.get()-2), "Wildcard activate 2 minute warning") {
                    @Override
                    public void trigger() {
                        if (WildcardManager.activeWildcards.isEmpty()) {
                            PlayerUtils.broadcastMessage(ModifiableText.WILDLIFE_WILDCARD_WARNING_2MIN.get());
                        }
                    }
                }
        );
        currentSession.addSessionAction(
                new SessionAction(Time.minutes(WildcardManager.ACTIVATE_WILDCARD_MINUTE.get()), ModifiableText.SESSION_ACTION_WILDCARD.getString()) {
                    @Override
                    public void trigger() {
                        if (WildcardManager.activeWildcards.isEmpty()) {
                            WildcardManager.activateWildcards();
                        }
                    }
                }
        );
    }

    @Override
    public void sessionEnd() {
        WildcardManager.onSessionEnd();
        super.sessionEnd();
    }

    @Override
    public void reloadStart() {
        super.reloadStart();
        SuperpowersWildcard.dismissDungeonSummons();
    }

    @Override
    public void reload() {
        super.reload();
        Hunger.SWITCH_DELAY = 20 * WildLifeConfig.get().WILDCARD_HUNGER_RANDOMIZE_INTERVAL.get();
        Hunger.newNonEdibleItems(WildLifeConfig.get().WILDCARD_HUNGER_NON_EDIBLE_ITEMS.get());

        Snails.SNAILS_PER_PLAYER = Math.max(1, WildLifeConfig.get().WILDCARD_SNAILS_PER_PLAYER.get());

        TimeDilation.MIN_TICK_RATE = (float) (20.0 * WildLifeConfig.get().WILDCARD_TIMEDILATION_MIN_SPEED.get());
        TimeDilation.MAX_TICK_RATE = (float) (20.0 * WildLifeConfig.get().WILDCARD_TIMEDILATION_MAX_SPEED.get());
        TimeDilation.MIN_PLAYER_MSPT = (float) (50.0 / WildLifeConfig.get().WILDCARD_TIMEDILATION_PLAYER_MAX_SPEED.get());

        MobSwap.MAX_DELAY = 20 * WildLifeConfig.get().WILDCARD_MOBSWAP_START_SPAWN_DELAY.get();
        MobSwap.MIN_DELAY = 20 * WildLifeConfig.get().WILDCARD_MOBSWAP_END_SPAWN_DELAY.get();

        Callback.setBlacklist(WildLifeConfig.get().WILDCARD_CALLBACK_WILDCARDS_BLACKLIST.get());
        Callback.INITIAL_ACTIVATION_INTERVAL = 20 * WildLifeConfig.get().WILDCARD_CALLBACK_INITIAL_ACTIVATION_INTERVAL.get();
        Callback.INITIAL_DEACTIVATION_INTERVAL = (int)(30*20 * ((double)Callback.INITIAL_ACTIVATION_INTERVAL / (double)Callback.INITIAL_ACTIVATION_INTERVAL_DEFAULT));

        SuperpowerEvents.reloadSettings();
        TriviaHandler.guiType = WildLifeConfig.get().WILDCARD_TRIVIA_GUI_TYPE.get();

        Snails.loadConfig();
        Snails.loadSnailNames();
        Snails.reloadSnails();
        TriviaWildcard.reload();
    }

    @Override
    public EventResult modifyEntityDrops(LivingEntity entity, DamageSource damageSource) {
        if (DungeonMaster.isSummon(entity)) return EventResult.DENY;
        EventResult original = super.modifyEntityDrops(entity, damageSource);
        if (damageSource.getDirectEntity() instanceof Player) {
            if (entity instanceof Warden || entity instanceof WitherBoss || entity instanceof EnderDragon) {
                //? if <= 1.21 {
                /*entity.spawnAtLocation(Items.TOTEM_OF_UNDYING.getDefaultInstance());
                 *///?} else {
                entity.spawnAtLocation((ServerLevel) entity.level(), Items.TOTEM_OF_UNDYING.getDefaultInstance());
                //?}
            }
        }
        return original;
    }

    @Override
    public boolean modifyKeepInventory(ServerPlayer player, boolean originalKeepInventory) {
        if (Necromancy.isRessurectedPlayer(player)) {
            return WildLifeConfig.get().WILDCARD_SUPERPOWERS_ZOMBIES_KEEP_INVENTORY.get();
        }
        return super.modifyKeepInventory(player, originalKeepInventory);
    }

    @Override
    public void onPlayerDeath(ServerPlayer player, DamageSource source) {
        if (SuperpowerEvents.beforePlayerDeath(player)) reloadPlayerTeam(player);
        super.onPlayerDeath(player, source);
        WildLifeTriviaHandler.removeCursesOnDeath(player);
        SuperpowerEvents.afterPlayerDeath(player);
    }

    @Override
    public void onPlayerDisconnect(ServerPlayer player) {
        super.onPlayerDisconnect(player);
        SuperpowerEvents.onPlayerDisconnect(player);
    }

    @Override
    public String getTeamForPlayer(ServerPlayer player) {
        String team = super.getTeamForPlayer(player);
        String powerTeam = SuperpowerEvents.team(player);
        return powerTeam == null ? team : powerTeam;
    }

    @Override
    public void onPlayerDamage(ServerPlayer player, DamageSource source, float amount) {
        super.onPlayerDamage(player, source, amount);
        if (LifeSeries.isClientOrDisabled()) return;
        SuperpowerEvents.onPlayerDamage(player, source, amount);
    }

    @Override
    public EventResult onPrePlayerDamage(ServerPlayer player, DamageSource source, float amount) {
        EventResult original = super.onPrePlayerDamage(player, source, amount);
        return SuperpowerEvents.deniesDamage(player, source) ? EventResult.DENY : original;
    }

    @Override
    public void onRightClickEntity(ServerPlayer player, Level level, InteractionHand hand, Entity entity, EntityHitResult hitResult) {
        SuperpowerEvents.onRightClickEntity(player, entity);
    }

    @Override
    public void onAttackEntity(ServerPlayer player, Level level, Entity entity) {
        super.onAttackEntity(player, level, entity);
        SuperpowerEvents.onAttackEntity(player, entity);
    }

    @Override
    public void onUpdatedInventory(ServerPlayer player, Inventory inventory) {
        super.onUpdatedInventory(player, inventory);
        Hunger.updateInventory(player);
    }
    @Override
    public void onPlayerRespawn(ServerPlayer player) {
        super.onPlayerRespawn(player);
        net.mat0u5.lifeseries.seasons.season.wildlife.wildcards.wildcard.superpowers.superpower.LifeLink.onRespawn(player);
        if (!Snails.snails.isEmpty() && Snails.canHaveSnail(player)) {
            List<Snail> snails = Snails.snails.get(player.getUUID());
            if (snails == null) return;
            for (Snail snail : new ArrayList<>(snails)) {
                if (snail != null && player.distanceTo(snail) <= 15) {
                    snail.serverData.despawn();
                    Snails.spawnSnailFor(player);
                }
            }
        }
    }

    @Override
    public void usernameChanged(ServerPlayer player) {
        Snails.reloadSnails();
    }

    @Override protected Set<String> twists() {
        return Set.of(
                TwistIds.COUNT_BASED_LIVES,
                TwistIds.SIZE_SHIFTING,
                TwistIds.HUNGER,
                TwistIds.SNAILS,
                TwistIds.TIME_DILATION,
                TwistIds.TRIVIA_BOT,
                TwistIds.MOB_SWAP,
                TwistIds.SUPERPOWERS,
                TwistIds.CALLBACK,
                TwistIds.SPONSOR_GAMES);
    }

    @Override public boolean hasScheduledTrivia() { return true; }
}
