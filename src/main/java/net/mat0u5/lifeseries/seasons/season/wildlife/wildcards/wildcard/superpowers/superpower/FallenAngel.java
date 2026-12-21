package net.mat0u5.lifeseries.seasons.season.wildlife.wildcards.wildcard.superpowers.superpower;

import net.mat0u5.lifeseries.seasons.season.wildlife.wildcards.wildcard.superpowers.SuperpowerCooldownService;
import net.mat0u5.lifeseries.seasons.season.wildlife.WildLifeConfig;
import net.mat0u5.lifeseries.seasons.season.wildlife.wildcards.wildcard.superpowers.Superpower;
import net.mat0u5.lifeseries.seasons.season.wildlife.wildcards.wildcard.superpowers.Superpowers;
import net.mat0u5.lifeseries.utils.interfaces.IPlayer;
import net.mat0u5.lifeseries.utils.player.PlayerUtils;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundSetEntityMotionPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.List;

public class FallenAngel extends Superpower {
    private enum Form { ANGEL, DEMON }

    private Form form;
    private Form previousForm;
    private int consecutiveForms;
    private ServerLevel activationLevel;
    private ServerPlayer activationPlayer;
    private long expiresAt;
    private long nextDashAt;
    private long nextFeedbackAt;
    private boolean grantedFlight;
    private final List<MobEffectInstance> ownedEffects = new ArrayList<>();

    public FallenAngel(ServerPlayer player) {
        super(player);
    }

    @Override
    public Superpowers getSuperpower() {
        return Superpowers.FALLEN_ANGEL;
    }

    private static int millis(int seconds) {
        return (int) Math.min(Integer.MAX_VALUE, Math.max(1L, seconds) * 1000L);
    }

    @Override
    public int getCooldownMillis() {
        return millis(WildLifeConfig.get().SUPERPOWER_COOLDOWN_FALLEN_ANGEL.get());
    }

    private boolean eligible(ServerPlayer player) {
        return player != null && player.isAlive() && !player.isSpectator()
                && ((IPlayer) player).ls$isAlive() && !((IPlayer) player).ls$isWatcher();
    }

    @Override
    public KeyPressResult onKeyPressed() {
        ServerPlayer player = getPlayer();
        if (!eligible(player)) return KeyPressResult.DEAD;
        if (Mimicry.DISABLE_OTHER_POWER.get() && SuperpowerCooldownService.now() < stolenUntil) {
            return KeyPressResult.STOLEN;
        }
        tick();
        if (form != null) {
            if (form == Form.DEMON && SuperpowerCooldownService.now() >= nextDashAt && !player.isPassenger()) {
                dash(player);
                return KeyPressResult.ACTIVATED;
            }
            return KeyPressResult.COOLDOWN;
        }
        return super.onKeyPressed();
    }

    @Override
    public void activate() {
        ServerPlayer player = getPlayer();
        if (!eligible(player) || form != null || SuperpowerCooldownService.now() < cooldown) return;
        activationPlayer = player;
        activationLevel = ((IPlayer) player).ls$getServerLevel();
        int switchChance = switch (consecutiveForms) {
            case 0 -> 50;
            case 1 -> 65;
            case 2 -> 80;
            default -> 90;
        };
        int angelChance = previousForm == Form.ANGEL ? 100 - switchChance : switchChance;
        form = player.getRandom().nextInt(100) < angelChance ? Form.ANGEL : Form.DEMON;
        consecutiveForms = form == previousForm ? Math.min(3, consecutiveForms + 1) : 1;
        previousForm = form;
        long now = SuperpowerCooldownService.now();
        int duration = millis(WildLifeConfig.get().SUPERPOWER_FALLEN_ANGEL_DURATION.get());
        expiresAt = now + duration;
        nextFeedbackAt = 0;
        nextDashAt = 0;
        active = true;
        int ticks = (int) Math.min(Integer.MAX_VALUE, (duration + 49L) / 50L);
        if (form == Form.ANGEL) {
            addOwned(player, new MobEffectInstance(MobEffects.JUMP_BOOST, ticks, 1, false, false, true));
            addOwned(player, new MobEffectInstance(MobEffects.SLOW_FALLING, ticks, 0, false, false, true));
            float heal = (float) Math.max(0, WildLifeConfig.get().SUPERPOWER_FALLEN_ANGEL_HEAL.get());
            int radius = Math.max(0, WildLifeConfig.get().SUPERPOWER_FALLEN_ANGEL_HEAL_RADIUS.get());
            player.heal(heal);
            for (ServerPlayer other : activationLevel.getEntitiesOfClass(ServerPlayer.class,
                    player.getBoundingBox().inflate(radius), p -> p != player && eligible(p)
                            && p.distanceTo(player) <= radius && !PlayerUtils.isFakePlayer(p))) {
                other.heal(heal);
            }
        } else {
            // Grant flight without swapping equipment or entering creative mode.
            grantedFlight = !player.getAbilities().mayfly;
            if (grantedFlight) {
                player.getAbilities().mayfly = true;
                player.onUpdateAbilities();
            }
            addOwned(player, new MobEffectInstance(MobEffects.NIGHT_VISION,
                    Math.max(240, ticks), 0, false, false, true));
        }
        triggerActivated();
        updateFeedback(player, now);
    }

    // Do not replace effects supplied by potions, other powers or mods.
    private void addOwned(ServerPlayer player, MobEffectInstance effect) {
        if (player.hasEffect(effect.getEffect())) return;
        player.addEffect(effect);
        MobEffectInstance installed = player.getEffect(effect.getEffect());
        if (installed != null) ownedEffects.add(installed);
    }

    private void dash(ServerPlayer player) {
        double strength = Math.max(0.0, Math.min(3.0,
                WildLifeConfig.get().SUPERPOWER_FALLEN_ANGEL_DASH_STRENGTH.get()));
        Vec3 velocity = player.getLookAngle().scale(strength);
        player.setDeltaMovement(velocity);
        player.connection.send(new ClientboundSetEntityMotionPacket(player));
        nextDashAt = SuperpowerCooldownService.now()
                + millis(WildLifeConfig.get().SUPERPOWER_FALLEN_ANGEL_DASH_COOLDOWN.get());
        activationLevel.sendParticles(ParticleTypes.LARGE_SMOKE, player.getX(), player.getY() + 0.9,
                player.getZ(), 25, 0.35, 0.5, 0.35, 0.04);
        nextFeedbackAt = 0;
        updateFeedback(player, SuperpowerCooldownService.now());
    }

    @Override
    public void tick() {
        if (form == null) return;
        ServerPlayer player = getPlayer();
        long now = SuperpowerCooldownService.now();
        if (!eligible(player) || player != activationPlayer
                || (Mimicry.DISABLE_OTHER_POWER.get() && now < stolenUntil)) {
            deactivate();
            return;
        }
        ServerLevel currentLevel = ((IPlayer) player).ls$getServerLevel();
        if (currentLevel != activationLevel) {
            activationLevel = currentLevel;
            nextFeedbackAt = 0;
            // Dimension transfer can resynchronize abilities. Keep the existing grant,
            // without re-rolling the form or restarting its timer.
            if (form == Form.DEMON && grantedFlight && !player.getAbilities().mayfly) {
                player.getAbilities().mayfly = true;
                player.onUpdateAbilities();
            }
        }
        if (now >= expiresAt) {
            boolean landing = form == Form.DEMON && grantedFlight && !player.onGround();
            deactivate();
            if (landing && !player.hasEffect(MobEffects.SLOW_FALLING)) {
                player.addEffect(new MobEffectInstance(MobEffects.SLOW_FALLING, 60, 0, false, false, true));
            }
            PlayerUtils.displayMessageToPlayer(player, Component.literal("Transformation ended."), 40);
            return;
        }
        if (form == Form.DEMON && nextDashAt > 0 && now >= nextDashAt) {
            nextDashAt = 0;
            playReadySound(true);
        }
        updateFeedback(player, now);
    }

    private void updateFeedback(ServerPlayer player, long now) {
        if (now < nextFeedbackAt) return;
        nextFeedbackAt = now + 500;
        long remaining = Math.max(0, (expiresAt - now + 999) / 1000);
        String label = form == Form.ANGEL ? "Angel" : "Demon";
        String dash = form == Form.DEMON
                ? (now >= nextDashAt ? " | Dash ready" : " | Dash: " + ((nextDashAt - now + 999) / 1000) + "s")
                : "";
        PlayerUtils.displayMessageToPlayer(player, Component.literal(label + " form: " + remaining + "s" + dash), 15);
        activationLevel.sendParticles(form == Form.ANGEL ? ParticleTypes.END_ROD : ParticleTypes.LARGE_SMOKE,
                player.getX(), player.getY() + 1.0, player.getZ(), 12, 0.45, 0.6, 0.45, 0.01);
        activationLevel.sendParticles(form == Form.ANGEL ? ParticleTypes.HAPPY_VILLAGER : ParticleTypes.FLAME,
                player.getX(), player.getY() + 0.5, player.getZ(), 5, 0.35, 0.35, 0.35, 0.01);
    }

    @Override
    public void deactivate() {
        boolean transformed = form != null;
        ServerPlayer player = activationPlayer;
        form = null;
        activationLevel = null;
        activationPlayer = null;
        super.deactivate();
        if (player != null) {
            if (grantedFlight && !player.isCreative() && !player.isSpectator()) {
                player.getAbilities().mayfly = false;
                player.getAbilities().flying = false;
                player.onUpdateAbilities();
            }
            for (MobEffectInstance effect : ownedEffects) {
                if (player.getEffect(effect.getEffect()) == effect) player.removeEffect(effect.getEffect());
            }
        }
        grantedFlight = false;
        ownedEffects.clear();
        if (transformed) {
            cooldown(getCooldownMillis());
            ServerPlayer current = getPlayer();
            if (current != null) {
                PlayerUtils.displayMessageToPlayer(current, Component.literal(""), 0);
                sendCooldownPacket();
                sendShowCooldownPacket();
            }
        }
    }
}
