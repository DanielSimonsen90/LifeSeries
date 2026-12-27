package net.mat0u5.lifeseries.seasons.season.doublelife;

import net.mat0u5.lifeseries.utils.interfaces.IPlayer;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;

/** Applies a linked death while retaining the damage type used by the preset and Summon ability. */
public final class SoulmateBond {
    private SoulmateBond() {}

    public static void propagateDeath(ServerPlayer player, ServerPlayer soulmate) {
        //? if <=1.21 {
        /*DamageSource damageSource = new DamageSource( soulmate.level().registryAccess()
                .registryOrThrow(Registries.DAMAGE_TYPE).getHolderOrThrow(DoubleLife.SOULMATE_DAMAGE));
        soulmate.setLastHurtByMob(player);
        soulmate.setLastHurtByPlayer(player);
        boolean invulnerable = soulmate.isInvulnerableTo(damageSource);
        soulmate.hurt(damageSource, 1000);
         *///?} else {
        DamageSource damageSource = new DamageSource( ((IPlayer) soulmate).ls$getServerLevel().registryAccess()
                .lookupOrThrow(Registries.DAMAGE_TYPE).getOrThrow(DoubleLife.SOULMATE_DAMAGE));
        soulmate.setLastHurtByMob(player);
        //? if <= 1.21.4 {
        /*soulmate.setLastHurtByPlayer(player);
        *///?} else {
        soulmate.setLastHurtByPlayer(player, 100);
        //?}
        boolean invulnerable = soulmate.isInvulnerableTo(((IPlayer) soulmate).ls$getServerLevel(), damageSource);
        soulmate.hurtServer(((IPlayer) soulmate).ls$getServerLevel(), damageSource, 1000);
        //?}
        if (invulnerable && soulmate.isAlive()) {
            soulmate.getCombatTracker().recordDamage(damageSource, soulmate.getHealth());
            soulmate.setHealth(0);
            soulmate.die(damageSource);
        }
    }
}
