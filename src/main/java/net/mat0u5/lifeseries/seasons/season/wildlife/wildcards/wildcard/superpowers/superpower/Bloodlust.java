package net.mat0u5.lifeseries.seasons.season.wildlife.wildcards.wildcard.superpowers.superpower;

import net.mat0u5.lifeseries.seasons.season.wildlife.wildcards.wildcard.superpowers.SuperpowerCooldownService;
import net.mat0u5.lifeseries.seasons.season.wildlife.WildLifeConfig;
import net.mat0u5.lifeseries.seasons.season.wildlife.wildcards.wildcard.superpowers.Superpower;
import net.mat0u5.lifeseries.seasons.season.wildlife.wildcards.wildcard.superpowers.Superpowers;
import net.mat0u5.lifeseries.utils.interfaces.IPlayer;
import net.mat0u5.lifeseries.utils.player.PlayerUtils;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.TamableAnimal;
import net.minecraft.core.particles.ParticleTypes;

import java.util.ArrayList;
import java.util.List;

public class Bloodlust extends Superpower {
    private double blood = 50;
    private long lastUpdate;
    private long nextFeedback;
    private long nextEffects;
    private long passiveWindowStart;
    private double passiveWindowGain;
    private final List<MobEffectInstance> ownedEffects = new ArrayList<>();
    private int appliedTier = -1;

    public Bloodlust(ServerPlayer player) {
        super(player);
        lastUpdate = SuperpowerCooldownService.now();
    }

    @Override
    public Superpowers getSuperpower() {
        return Superpowers.BLOODLUST;
    }

    @Override
    public int getCooldownMillis() {
        return 0;
    }

    private boolean eligible(ServerPlayer player) {
        return player != null && player.isAlive() && !player.isSpectator()
                && !player.isCreative() && ((IPlayer) player).ls$isAlive()
                && !((IPlayer) player).ls$isWatcher()
                && !(Mimicry.DISABLE_OTHER_POWER.get() && SuperpowerCooldownService.now() < stolenUntil);
    }

    private int tier() {
        return blood < 20 ? 0 : blood < 40 ? 1 : blood < 60 ? 2 : blood < 80 ? 3 : 4;
    }

    private void decay(long now) {
        double seconds = Math.max(0, now - lastUpdate) / 1000.0;
        lastUpdate = now;
        double baseRate = Math.max(0, WildLifeConfig.get().SUPERPOWER_BLOODLUST_DECAY.get());
        double curve = Math.max(0, WildLifeConfig.get().SUPERPOWER_BLOODLUST_DECAY_CURVE.get());
        // Below 50%, keep the base rate so starvation remains possible.
        // Above 50%, increase decay quadratically, without discontinuities at tier boundaries.
        // Integrate the curve over elapsed time, including crossing the 50% threshold.
        double minutes = seconds / 60.0;
        if (blood <= 50 || curve == 0 || baseRate == 0) {
            blood = Math.max(0, blood - baseRate * minutes);
            return;
        }
        double k = Math.sqrt(curve);
        double angle = Math.atan(k * (blood - 50) / 50.0);
        double angleRate = baseRate * k / 50.0;
        double timeToBase = angle / angleRate;
        if (minutes >= timeToBase) {
            blood = Math.max(0, 50 - baseRate * (minutes - timeToBase));
        } else {
            blood = Math.max(50, Math.min(blood,
                    50 + 50 * Math.tan(angle - angleRate * minutes) / k));
        }
    }

    @Override
    public void tick() {
        ServerPlayer player = getPlayer();
        long now = SuperpowerCooldownService.now();
        if (!eligible(player)) {
            if (active) deactivate();
            // Pause decay while offline, dead, spectating or temporarily disabled.
            lastUpdate = now;
            return;
        }
        active = true;
        decay(now);
        refresh(player, now, false);
    }

    @Override
    public KeyPressResult onKeyPressed() {
        ServerPlayer player = getPlayer();
        if (Mimicry.DISABLE_OTHER_POWER.get() && SuperpowerCooldownService.now() < stolenUntil) return KeyPressResult.STOLEN;
        if (!eligible(player)) return KeyPressResult.DEAD;
        tick();
        nextFeedback = 0;
        refresh(player, SuperpowerCooldownService.now(), false);
        return KeyPressResult.ACTIVATED;
    }

    public void onKill(LivingEntity victim, boolean playerKill) {
        ServerPlayer player = getPlayer();
        if (!eligible(player) || victim == player) return;
        double gain;
        if (playerKill) {
            gain = WildLifeConfig.get().SUPERPOWER_BLOODLUST_PLAYER_GAIN.get();
        } else {
            // Exclude non-mobs, tamed pets and Garden summons tagged at creation.
            if (!(victim instanceof Mob)) return;
            //? if <= 1.21.11 {
            //if (victim.getTags().contains("garden_summon")) return;
            //?} else {
            if (victim.entityTags().contains("garden_summon")) return;
            //?}
            if (victim instanceof TamableAnimal pet && pet.isTame()) return;
            gain = victim.getType().getCategory() == MobCategory.MONSTER
                    ? WildLifeConfig.get().SUPERPOWER_BLOODLUST_HOSTILE_GAIN.get()
                    : WildLifeConfig.get().SUPERPOWER_BLOODLUST_PASSIVE_GAIN.get();
        }
        long now = SuperpowerCooldownService.now();
        decay(now);
        // Cap passive farming to ten points per minute; hostile kills remain the main source.
        if (!playerKill && victim.getType().getCategory() != MobCategory.MONSTER) {
            if (now - passiveWindowStart >= 60000) {
                passiveWindowStart = now;
                passiveWindowGain = 0;
            }
            gain = Math.max(0, Math.min(gain, 10 - passiveWindowGain));
            passiveWindowGain += gain;
        }
        if (gain <= 0) return;
        boolean frenzy = tier() == 4;
        blood = Math.min(100, blood + Math.max(0, gain));
        active = true;
        // A capped heal on credited kills while already frenzied, not on blocked hits.
        if (frenzy && (playerKill || victim.getType().getCategory() == MobCategory.MONSTER)) player.heal((float) Math.max(0,
                WildLifeConfig.get().SUPERPOWER_BLOODLUST_FRENZY_HEAL.get()));
        ((IPlayer) player).ls$getServerLevel().sendParticles(ParticleTypes.DAMAGE_INDICATOR,
                player.getX(), player.getY() + 1, player.getZ(), 12, 0.4, 0.5, 0.4, 0.05);
        refresh(player, now, true);
    }

    private void refresh(ServerPlayer player, long now, boolean immediate) {
        int tier = tier();
        if (tier != appliedTier || now >= nextEffects) {
            if (tier != appliedTier) {
                clearEffects(player);
                appliedTier = tier;
            }
            nextEffects = now + 1000;
            switch (tier) {
                case 0 -> {
                    addOwned(player, new MobEffectInstance(MobEffects.WEAKNESS, 60, 0, false, false, true));
                    addOwned(player, new MobEffectInstance(MobEffects.SLOWNESS, 60, 0, false, false, true));
                    addOwned(player, new MobEffectInstance(MobEffects.HUNGER, 60, 0, false, false, true));
                }
                case 1 -> addOwned(player, new MobEffectInstance(MobEffects.WEAKNESS, 60, 0, false, false, true));
                case 3 -> {
                    addOwned(player, new MobEffectInstance(MobEffects.STRENGTH, 60, 0, false, false, true));
                    addOwned(player, new MobEffectInstance(MobEffects.SPEED, 60, 0, false, false, true));
                    addOwned(player, new MobEffectInstance(MobEffects.RESISTANCE, 60, 0, false, false, true));
                }
                case 4 -> {
                    addOwned(player, new MobEffectInstance(MobEffects.STRENGTH, 60, 1, false, false, true));
                    addOwned(player, new MobEffectInstance(MobEffects.SPEED, 60, 0, false, false, true));
                    addOwned(player, new MobEffectInstance(MobEffects.RESISTANCE, 60, 0, false, false, true));
                }
            }
        }
        if (immediate || now >= nextFeedback) {
            nextFeedback = now + 500;
            int filled = Math.min(10, (int) (blood / 10));
            String[] labels = {"Starved", "Hungry", "Satisfied", "Bloodthirsty", "Frenzy"};
            String color = tier < 2 ? "§7" : tier == 2 ? "§f" : tier == 3 ? "§c" : "§4";
            PlayerUtils.displayMessageToPlayer(player, Component.literal("Bloodlust: " + color
                    + "■".repeat(filled) + "§8" + "■".repeat(10 - filled) + "§r "
                    + (int) blood + "% | " + labels[tier]), 15);
        }
    }

    private void addOwned(ServerPlayer player, MobEffectInstance effect) {
        MobEffectInstance current = player.getEffect(effect.getEffect());
        if (current != null) {
            if (ownedEffects.stream().noneMatch(owned -> owned == current)) return;
            // Do not overwrite stronger or longer effects merged by other sources.
            if (current.getAmplifier() != effect.getAmplifier() || current.getDuration() > 60) {
                ownedEffects.removeIf(owned -> owned == current);
                return;
            }
        }
        ownedEffects.removeIf(owned -> owned.getEffect().equals(effect.getEffect()));
        player.addEffect(effect);
        MobEffectInstance installed = player.getEffect(effect.getEffect());
        if (installed != null) ownedEffects.add(installed);
    }

    private void clearEffects(ServerPlayer player) {
        if (player != null) {
            for (MobEffectInstance effect : ownedEffects) {
                if (player.getEffect(effect.getEffect()) == effect && effect.getDuration() <= 60) {
                    player.removeEffect(effect.getEffect());
                }
            }
        }
        ownedEffects.clear();
        appliedTier = -1;
        nextEffects = 0;
    }

    /** A new life starts at the neutral meter value; logout is not a death. */
    public void onDeath() {
        deactivate();
        blood = 50;
        passiveWindowStart = 0;
        passiveWindowGain = 0;
        lastUpdate = SuperpowerCooldownService.now();
    }

    @Override
    public void deactivate() {
        ServerPlayer player = getPlayer();
        clearEffects(player);
        if (active && player != null) PlayerUtils.displayMessageToPlayer(player, Component.literal(""), 0);
        super.deactivate();
        lastUpdate = SuperpowerCooldownService.now();
        nextFeedback = 0;
    }
}
