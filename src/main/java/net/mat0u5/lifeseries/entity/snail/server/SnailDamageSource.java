package net.mat0u5.lifeseries.entity.snail.server;

import net.mat0u5.lifeseries.entity.snail.Snail;
import net.minecraft.core.Holder;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageType;

/**
 * The damage of a snail's hit, which keeps track of the snail that dealt it.
 * The snail is deliberately not the source's entity, so the death message stays the one for an attacker-less hit.
 */
public class SnailDamageSource extends DamageSource {
    private final Snail snail;

    public SnailDamageSource(Holder<DamageType> type, Snail snail) {
        super(type);
        this.snail = snail;
    }

    public Snail getSnail() {
        return snail;
    }
}
