package net.mat0u5.lifeseries.seasons.season.wildlife.wildcards.wildcard.superpowers;

import net.mat0u5.lifeseries.LifeSeries;
import net.mat0u5.lifeseries.entity.snail.Snail;
import net.mat0u5.lifeseries.seasons.season.Seasons;
import net.mat0u5.lifeseries.seasons.season.wildlife.WildLifeConfig;
import net.mat0u5.lifeseries.seasons.season.wildlife.wildcards.wildcard.superpowers.superpower.*;
import net.mat0u5.lifeseries.seasons.util.LivesManager;
import net.mat0u5.lifeseries.utils.interfaces.IPlayer;
import net.mat0u5.lifeseries.utils.player.PlayerUtils;
import net.mat0u5.matlib.utils.player.ScoreboardUtils;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import org.jetbrains.annotations.Nullable;

import static net.mat0u5.lifeseries.LifeSeries.livesManager;

/** The season events superpowers react to, shared by every season that hands them out. */
public final class SuperpowerEvents {
    private SuperpowerEvents() {}

    public static boolean runsIn(Seasons season) {
        return season == Seasons.WILD_LIFE || season == Seasons.CUSTOM_LIFE;
    }

    public static boolean runsInCurrentSeason() {
        return LifeSeries.isSeason(Seasons.WILD_LIFE) || LifeSeries.isSeason(Seasons.CUSTOM_LIFE);
    }

    public static boolean acceptsKeys() {
        if (LifeSeries.isSeason(Seasons.WILD_LIFE)) return true;
        return LifeSeries.isSeason(Seasons.CUSTOM_LIFE) && LifeSeries.currentSession.statusStarted();
    }

    public static void reloadSettings() {
        SuperpowersWildcard.setBlacklist(WildLifeConfig.get().WILDCARD_SUPERPOWERS_POWER_BLACKLIST.get());

        TimeControl.COOLDOWN_MILLIS = 1000 * WildLifeConfig.get().SUPERPOWER_COOLDOWN_TIME_CONTROL.get();
        CreakingPower.COOLDOWN_MILLIS = 1000 * WildLifeConfig.get().SUPERPOWER_COOLDOWN_CREAKING.get();
        WindCharge.COOLDOWN_MILLIS = 1000 * WildLifeConfig.get().SUPERPOWER_COOLDOWN_WIND_CHARGE.get();
        AstralProjection.COOLDOWN_MILLIS = 1000 * WildLifeConfig.get().SUPERPOWER_COOLDOWN_ASTRAL_PROJECTION.get();
        SuperPunch.COOLDOWN_MILLIS = 1000 * WildLifeConfig.get().SUPERPOWER_COOLDOWN_SUPER_PUNCH.get();
        Mimicry.COOLDOWN_MILLIS = 1000 * WildLifeConfig.get().SUPERPOWER_COOLDOWN_MIMICRY.get();
        Teleportation.COOLDOWN_MILLIS = 1000 * WildLifeConfig.get().SUPERPOWER_COOLDOWN_TELEPORTATION.get();
        Listening.COOLDOWN_MILLIS = 1000 * WildLifeConfig.get().SUPERPOWER_COOLDOWN_LISTENING.get();
        ShadowPlay.COOLDOWN_MILLIS = 1000 * WildLifeConfig.get().SUPERPOWER_COOLDOWN_SHADOW_PLAY.get();
        Flight.COOLDOWN_MILLIS = 1000 * WildLifeConfig.get().SUPERPOWER_COOLDOWN_FLIGHT.get();
        PlayerDisguise.COOLDOWN_MILLIS = 1000 * WildLifeConfig.get().SUPERPOWER_COOLDOWN_PLAYER_DISGUISE.get();
        AnimalDisguise.COOLDOWN_MILLIS = 1000 * WildLifeConfig.get().SUPERPOWER_COOLDOWN_ANIMAL_DISGUISE.get();
        TripleJump.COOLDOWN_MILLIS = 1000 * WildLifeConfig.get().SUPERPOWER_COOLDOWN_TRIPLE_JUMP.get();
        Invisibility.COOLDOWN_MILLIS = 1000 * WildLifeConfig.get().SUPERPOWER_COOLDOWN_INVISIBILITY.get();
        Superspeed.COOLDOWN_MILLIS = 1000 * WildLifeConfig.get().SUPERPOWER_COOLDOWN_SUPERSPEED.get();
        Necromancy.COOLDOWN_MILLIS = 1000 * WildLifeConfig.get().SUPERPOWER_COOLDOWN_NECROMANCY.get();

        TimeControl.TARGET_TICK_RATE = Math.max(1, WildLifeConfig.get().WILDCARD_SUPERPOWERS_TIME_DILATION_TICK_RATE.get());
        ShadowPlay.BLIND_TIME = 20 * WildLifeConfig.get().WILDCARD_SUPERPOWERS_SHADOW_PLAY_BLIND_TIME.get();
    }

    public static boolean allowsAttack(ServerPlayer attacker, ServerPlayer victim) {
        return Necromancy.isRessurectedPlayer(victim) || Necromancy.isRessurectedPlayer(attacker);
    }

    public static void onPlayerKill(ServerPlayer victim, ServerPlayer killer, boolean wasAllowedToAttack,
                                    boolean wasBoogeyCure, Runnable announceLifeGain) {
        if ((wasAllowedToAttack || wasBoogeyCure) && !PlayerUtils.isFakePlayer(victim)
                && SuperpowersWildcard.getSuperpowerInstance(killer) instanceof Bloodlust bloodlust) {
            bloodlust.onKill(victim, true);
        }
        if (!((IPlayer) victim).ls$isOnAtLeastLives(4, false) || !wasAllowedToAttack || wasBoogeyCure) return;
        else if (!Necromancy.isRessurectedPlayer(killer)) return;
        else if (!WildLifeConfig.get().WILDCARD_SUPERPOWERS_ZOMBIES_REVIVE_BY_KILLING_DARK_GREEN.get()) return;

        Integer currentLives = ((IPlayer) killer).ls$getLives();
        int lives = (currentLives == null ? 0 : currentLives) + 1;

        if (lives <= 0) {
            if (!livesManager.LIVES_SYSTEM_DISABLED.get()) ScoreboardUtils.setScore(killer.getScoreboardName(), LivesManager.SCOREBOARD_NAME, lives);
            return;
        }
        announceLifeGain.run();
        ((IPlayer) killer).ls$addLife();
    }

    public static void onMobDeath(LivingEntity entity, DamageSource source) {
        if (!(source.getEntity() instanceof ServerPlayer killer)) return;
        if (SuperpowersWildcard.getSuperpowerInstance(killer) instanceof DungeonMaster master) master.onKill(entity);
        if (entity instanceof Snail || entity instanceof net.mat0u5.lifeseries.entity.triviabot.TriviaBot) return;
        if (SuperpowersWildcard.getSuperpowerInstance(killer) instanceof Bloodlust bloodlust) bloodlust.onKill(entity, false);
    }

    /** True when the player's team has to be reloaded once the death is handled. */
    public static boolean beforePlayerDeath(ServerPlayer player) {
        Necromancy.onPlayerDeath(player);
        if (!SuperpowersWildcard.hasActivatedPower(player, Superpowers.CREAKING)) return false;
        if (!(SuperpowersWildcard.getSuperpowerInstance(player) instanceof CreakingPower creakingPower)) return false;

        creakingPower.deactivate();
        return true;
    }

    public static void afterPlayerDeath(ServerPlayer player) {
        Superpower power = SuperpowersWildcard.getSuperpowerInstance(player);

        if (power instanceof Bloodlust bloodlust) {
            bloodlust.onDeath();
            return;
        }
        // Preserve a living holder's bond across ordinary deaths
        if (power instanceof LifeLink && !((IPlayer) player).ls$isDead()) return;
        if (power != null) power.deactivate();
    }

    public static void onPlayerDisconnect(ServerPlayer player) {
        Superpower power = SuperpowersWildcard.getSuperpowerInstance(player);
        if (power != null && !(power instanceof LifeLink)) power.deactivate();
    }

    public static void onPlayerLivesChanged(ServerPlayer player) {
        if (SuperpowersWildcard.getSuperpowerInstance(player) instanceof AstralProjection projection
                && SuperpowersWildcard.hasActivatedPower(player, Superpowers.ASTRAL_PROJECTION)) {
            projection.onChangeLives();
        }
    }

    @Nullable
    public static String team(ServerPlayer player) {
        if (SuperpowersWildcard.hasActivatedPower(player, Superpowers.CREAKING)) return "creaking_" + player.getScoreboardName();
        if (Necromancy.isRessurectedPlayer(player) && !player.isSpectator()) return "zombie";
        return null;
    }

    public static void onPlayerDamage(ServerPlayer player, DamageSource source, float amount) {
        Egguh.retaliate(player, source, amount);
        Superpower instance = SuperpowersWildcard.getSuperpowerInstance(player);

        if (amount > 0 && instance instanceof DungeonMaster master) master.onOwnerDamaged(source);
        if (amount > 0 && instance instanceof SpiritBlossom blossom) blossom.onDamage();
        if (SuperpowersWildcard.hasActivatedPower(player, Superpowers.PLAYER_DISGUISE)
                && instance instanceof PlayerDisguise disguise) disguise.onTakeDamage();
        if (SuperpowersWildcard.hasActivatedPower(player, Superpowers.ANIMAL_DISGUISE)
                && instance instanceof AnimalDisguise disguise) disguise.onTakeDamage();
        if (SuperpowersWildcard.hasActivatedPower(player, Superpowers.INVISIBILITY)
                && instance instanceof Invisibility invisibility) invisibility.onTakeDamage();

        Entity sourceEntity = source.getEntity();
        if (sourceEntity == null || !SuperpowersWildcard.hasActivatedPower(player, Superpowers.SUPER_PUNCH)) return;
        //? if <= 1.21 {
        /*sourceEntity.hurt(player.damageSources().thorns(player), (float) (double) SuperPunch.THORNS_DAMAGE.get());
         *///?} else {
        sourceEntity.hurtServer(((IPlayer) player).ls$getServerLevel(), player.damageSources().thorns(player), (float) (double) SuperPunch.THORNS_DAMAGE.get());
        //?}
    }

    public static boolean deniesDamage(ServerPlayer player, DamageSource source) {
        if (source.getEntity() instanceof ServerPlayer attacker && LifeLink.linked(player, attacker)) return true;
        // Slime landing cancellation is handled at LivingEntity damage entry
        if (!source.is(DamageTypes.FALL) && !source.is(DamageTypes.STALAGMITE) && !source.is(DamageTypes.FLY_INTO_WALL)) return false;

        Superpower instance = SuperpowersWildcard.getSuperpowerInstance(player);
        if (SuperpowersWildcard.hasActivePower(player, Superpowers.FLIGHT)
                && instance instanceof Flight flight && flight.isLaunchedUp) {
            if (!source.is(DamageTypes.FLY_INTO_WALL)) flight.isLaunchedUp = false;
            return true;
        }
        if (SuperpowersWildcard.hasActivatedPower(player, Superpowers.TRIPLE_JUMP)
                && instance instanceof TripleJump jump && jump.isInAir) {
            jump.isInAir = false;
            return true;
        }
        return SuperpowersWildcard.hasActivatedPower(player, Superpowers.SUPER_PUNCH)
                && player.isPassenger()
                && player.getVehicle() instanceof ServerPlayer;
    }

    public static void onAnimalInteraction(ServerPlayer player, net.minecraft.world.InteractionHand hand, Entity entity) {
        if (SuperpowersWildcard.getSuperpowerInstance(player) instanceof Wildheart wildheart) {
            wildheart.onAnimalInteraction(player, hand, entity);
        }
    }

    public static void onRightClickEntity(ServerPlayer player, Entity entity) {
        if (SuperpowersWildcard.hasActivatedPower(player, Superpowers.SUPER_PUNCH)
                && SuperpowersWildcard.getSuperpowerInstance(player) instanceof SuperPunch punch) punch.tryRideEntity(entity);
    }

    public static void onAttackEntity(ServerPlayer player, Entity entity) {
        if (SuperpowersWildcard.getSuperpowerInstance(player) instanceof DungeonMaster master) master.onOwnerAttack(entity);
        if (SuperpowersWildcard.hasActivatedPower(player, Superpowers.INVISIBILITY)
                && SuperpowersWildcard.getSuperpowerInstance(player) instanceof Invisibility invisibility) invisibility.onAttack();
    }
}
