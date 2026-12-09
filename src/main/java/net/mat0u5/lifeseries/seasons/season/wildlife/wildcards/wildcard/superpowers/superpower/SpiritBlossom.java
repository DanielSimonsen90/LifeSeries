package net.mat0u5.lifeseries.seasons.season.wildlife.wildcards.wildcard.superpowers.superpower;

import net.mat0u5.lifeseries.seasons.season.wildlife.WildLifeConfig;
import net.mat0u5.lifeseries.network.packets.simple.SimplePackets;
import net.mat0u5.lifeseries.seasons.season.wildlife.wildcards.wildcard.superpowers.Superpower;
import net.mat0u5.lifeseries.seasons.season.wildlife.wildcards.wildcard.superpowers.Superpowers;
import net.mat0u5.lifeseries.utils.interfaces.IPlayer;
import net.mat0u5.lifeseries.utils.player.PlayerUtils;
import net.mat0u5.matlib.utils.world.LevelUtils;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
//? if >= 1.21.9 {
import net.minecraft.core.particles.PowerParticleOption;
//?}
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.TamableAnimal;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

public class SpiritBlossom extends Superpower {
    private enum Spirit {
        BEEGS("Beegs", ParticleTypes.HEART),
        //? if >= 1.21.9 {
        DRAGON("Dragon", PowerParticleOption.create(ParticleTypes.DRAGON_BREATH, 1.0F)),
        //?} else {
        /*DRAGON("Dragon", ParticleTypes.DRAGON_BREATH),
        *///?}
        CAT("Cat", ParticleTypes.CLOUD),
        PHANTOM("Phantom", ParticleTypes.END_ROD),
        AXOLOTL("Axolotl", ParticleTypes.BUBBLE_POP),
        FOX("Fox", ParticleTypes.HAPPY_VILLAGER);

        final String label;
        final ParticleOptions particle;
        Spirit(String label, ParticleOptions particle) {
            this.label = label;
            this.particle = particle;
        }
    }

    private static final String BEEGS_TAG = "garden_spirit_beegs";
    // Only currently summoned wolves are valid; stale saved entities clean themselves up on tick.
    private static final Map<UUID, Long> LIVE_BEEGS = new ConcurrentHashMap<>();
    private Spirit spirit;
    private ServerPlayer activationPlayer;
    private TamableAnimal beegs;
    private long lastDamageAt;
    private long expiresAt;
    private long nextFeedback;
    private long nextHudHeartbeat;
    private int catFeatherLevel = 1;
    private String lastHudState = "";
    private final List<MobEffectInstance> ownedEffects = new ArrayList<>();

    public SpiritBlossom(ServerPlayer player) {
        super(player);
    }

    @Override
    public Superpowers getSuperpower() {
        return Superpowers.SPIRIT_BLOSSOM;
    }

    private static int millis(int seconds) {
        return (int) Math.min(Integer.MAX_VALUE, Math.max(1L, seconds) * 1000L);
    }

    @Override
    public int getCooldownMillis() {
        return millis(WildLifeConfig.get().SUPERPOWER_COOLDOWN_SPIRIT_BLOSSOM.get());
    }

    private boolean eligible(ServerPlayer player) {
        return player != null && player.isAlive() && !player.isSpectator()
                && ((IPlayer) player).ls$isAlive() && !((IPlayer) player).ls$isWatcher();
    }

    public void onDamage() {
        lastDamageAt = System.currentTimeMillis();
    }

    private Spirit select(ServerPlayer player, long now) {
        if (player.isOnFire() || player.isInLava()) return Spirit.DRAGON;
        if (!player.onGround() && !player.isInWater() && !player.isPassenger() && player.fallDistance > 2) {
            return Spirit.CAT;
        }
        if (player.isInWater()) return Spirit.AXOLOTL;
        if (lastDamageAt > 0 && now - lastDamageAt
                <= millis(WildLifeConfig.get().SUPERPOWER_SPIRIT_BLOSSOM_DAMAGE_WINDOW.get())) return Spirit.BEEGS;
        ServerLevel level = ((IPlayer) player).ls$getServerLevel();
        BlockPos pos = player.blockPosition();
        // Cave heuristic: covered by at least eight blocks relative to the local surface.
        if (!level.canSeeSky(pos) && pos.getY() <= level.getHeight(
                Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, pos.getX(), pos.getZ()) - 8) return Spirit.PHANTOM;
        return Spirit.FOX;
    }

    @Override
    public KeyPressResult onKeyPressed() {
        ServerPlayer player = getPlayer();
        if (!eligible(player)) return KeyPressResult.DEAD;
        if (Mimicry.DISABLE_OTHER_POWER.get() && System.currentTimeMillis() < stolenUntil) return KeyPressResult.STOLEN;
        tick();
        if (spirit != null) {
            nextFeedback = 0;
            feedback(player, System.currentTimeMillis());
            return KeyPressResult.ACTIVATED;
        }
        if (System.currentTimeMillis() < cooldown) {
            sendCooldownPacket();
            return KeyPressResult.COOLDOWN;
        }
        activate();
        return spirit == null ? KeyPressResult.MISSING : KeyPressResult.ACTIVATED;
    }

    @Override
    public void activate() {
        ServerPlayer player = getPlayer();
        if (!eligible(player) || spirit != null || System.currentTimeMillis() < cooldown) return;
        long now = System.currentTimeMillis();
        spirit = select(player, now);
        activationPlayer = player;
        int duration = millis(WildLifeConfig.get().SUPERPOWER_SPIRIT_BLOSSOM_DURATION.get());
        expiresAt = now + duration;
        int ticks = (int) Math.min(Integer.MAX_VALUE, (duration + 49L) / 50L);
        active = true;
        switch (spirit) {
            case BEEGS -> {
                summonBeegs(player);
                player.heal((float) Math.max(0, WildLifeConfig.get().SUPERPOWER_SPIRIT_BLOSSOM_BEEGS_HEAL.get()));
                addOwned(player, new MobEffectInstance(MobEffects.RESISTANCE, ticks, 0, false, false, true));
            }
            case DRAGON -> {
                player.clearFire();
                addOwned(player, new MobEffectInstance(MobEffects.FIRE_RESISTANCE, ticks, 0, false, false, true));
                addOwned(player, new MobEffectInstance(MobEffects.SPEED, ticks, 1, false, false, true));
            }
            case CAT -> {
                updateCatProtection(player);
                addOwned(player, new MobEffectInstance(MobEffects.NIGHT_VISION, Math.max(240, ticks), 0, false, false, true));
                addOwned(player, new MobEffectInstance(MobEffects.SPEED, ticks, 0, false, false, true));
            }
            case PHANTOM -> {
                addOwned(player, new MobEffectInstance(MobEffects.NIGHT_VISION, Math.max(240, ticks), 0, false, false, true));
                addOwned(player, new MobEffectInstance(MobEffects.INVISIBILITY, Math.min(120, ticks), 0, false, false, true));
            }
            case AXOLOTL -> {
                player.setAirSupply(player.getMaxAirSupply());
                addOwned(player, new MobEffectInstance(MobEffects.WATER_BREATHING, ticks, 0, false, false, true));
                addOwned(player, new MobEffectInstance(MobEffects.DOLPHINS_GRACE, ticks, 0, false, false, true));
            }
            case FOX -> {
                addOwned(player, new MobEffectInstance(MobEffects.SPEED, ticks, 1, false, false, true));
                addOwned(player, new MobEffectInstance(MobEffects.JUMP_BOOST, ticks, 1, false, false, true));
            }
        }
        nextFeedback = 0;
        feedback(player, now);
        updateHud(player, now);
        triggerActivated();
    }

    // A downward collision ray measures the potential drop. Keep the highest
    // level during the same descent so protection does not vanish at landing.
    private void updateCatProtection(ServerPlayer player) {
        if (player.onGround() || player.isInWater()) {
            catFeatherLevel = 1;
            return;
        }
        ServerLevel level = ((IPlayer) player).ls$getServerLevel();
        Vec3 start = player.position();
        Vec3 end = start.add(0, -64, 0);
        var hit = level.clip(new ClipContext(start, end, ClipContext.Block.COLLIDER,
                ClipContext.Fluid.NONE, player));
        double below = hit.getType() == HitResult.Type.MISS ? 64 : Math.max(0, start.y - hit.getLocation().y);
        catFeatherLevel = Math.max(catFeatherLevel, featherLevel(player.fallDistance + below));
    }

    private static int featherLevel(double distance) {
        return distance <= 8 ? 1 : distance <= 16 ? 2 : distance <= 24 ? 3 : 4;
    }

    // Equivalent to Feather Falling's 12% per level, without touching equipment.
    // Called at the damage boundary, before vanilla armor/enchantment processing.
    public static float modifyCatFallDamage(LivingEntity entity, DamageSource source, float amount) {
        if (!(entity instanceof ServerPlayer player) || !source.is(DamageTypes.FALL)
                || !(net.mat0u5.lifeseries.seasons.season.wildlife.wildcards.wildcard.superpowers.SuperpowersWildcard
                .getSuperpowerInstance(player) instanceof SpiritBlossom blossom)) return amount;
        long now = System.currentTimeMillis();
        if (blossom.spirit != Spirit.CAT || blossom.activationPlayer != player
                || !blossom.eligible(player) || now >= blossom.expiresAt
                || (Mimicry.DISABLE_OTHER_POWER.get() && now < blossom.stolenUntil)) return amount;
        int level = Math.max(blossom.catFeatherLevel, featherLevel(Math.max(player.fallDistance, amount + 3)));
        return amount * (1.0f - 0.12f * level);
    }

    public static boolean isBeegsOwnerDamage(LivingEntity entity, DamageSource source) {
        if (!(source.getEntity() instanceof ServerPlayer player)
                || !(net.mat0u5.lifeseries.seasons.season.wildlife.wildcards.wildcard.superpowers.SuperpowersWildcard
                .getSuperpowerInstance(player) instanceof SpiritBlossom blossom)) return false;
        return blossom.beegs == entity && LIVE_BEEGS.containsKey(entity.getUUID());
    }

    private void summonBeegs(ServerPlayer player) {
        ServerLevel level = ((IPlayer) player).ls$getServerLevel();
        Entity entity = LevelUtils.spawnEntity(EntityTypes.WOLF, level, player.blockPosition());
        if (entity instanceof TamableAnimal wolf) {
            wolf.addTag("garden_summon");
            wolf.addTag(BEEGS_TAG);
            wolf.tame(player);
            wolf.setOrderedToSit(false);
            wolf.setCustomName(Component.literal("Beegs"));
            wolf.setCustomNameVisible(true);
            beegs = wolf;
            LIVE_BEEGS.put(wolf.getUUID(), expiresAt);
        } else if (entity != null) {
            entity.discard();
        }
    }

    // Called on the logical server from the living entity tick hook.
    public static boolean tickBeegs(LivingEntity entity) {
        if (!(entity instanceof TamableAnimal) || entity.getType() != EntityTypes.WOLF
                || !(entity.level() instanceof ServerLevel level)) return false;
        //? if <= 1.21.11 {
        //if (!entity.getTags().contains(BEEGS_TAG)) return false;
        //?} else {
        if (!entity.entityTags().contains(BEEGS_TAG)) return false;
        //?}
        Long expiry = LIVE_BEEGS.get(entity.getUUID());
        if (expiry == null || System.currentTimeMillis() >= expiry) {
            LIVE_BEEGS.remove(entity.getUUID());
            entity.discard();
            return true;
        }
        if (entity.tickCount % 10 == 0) {
            level.sendParticles(ParticleTypes.CHERRY_LEAVES, entity.getX(), entity.getY() + 0.7,
                    entity.getZ(), 8, 0.35, 0.4, 0.35, 0.01);
        }
        return false;
    }

    private void addOwned(ServerPlayer player, MobEffectInstance effect) {
        // Preserve effects supplied by potions, other powers and mods.
        if (player.hasEffect(effect.getEffect())) return;
        player.addEffect(effect);
        MobEffectInstance installed = player.getEffect(effect.getEffect());
        if (installed != null) ownedEffects.add(installed);
    }

    private void feedback(ServerPlayer player, long now) {
        if (spirit == null || now < nextFeedback) return;
        nextFeedback = now + 500;
        long remaining = Math.max(0, (expiresAt - now + 999) / 1000);
        PlayerUtils.displayMessageToPlayer(player,
                Component.literal("Spirit Blossom: " + spirit.label + " | " + remaining + "s"
                        + (spirit == Spirit.CAT ? " | Feather Falling " + catFeatherLevel : "")), 15);
        // Do not reveal the Phantom's position while its stealth effect is active.
        if (spirit == Spirit.PHANTOM && player.hasEffect(MobEffects.INVISIBILITY)) return;
        ServerLevel level = ((IPlayer) player).ls$getServerLevel();
        level.sendParticles(ParticleTypes.CHERRY_LEAVES, player.getX(), player.getY() + 1,
                player.getZ(), 10, 0.45, 0.6, 0.45, 0.01);
        level.sendParticles(spirit.particle, player.getX(), player.getY() + 0.6,
                player.getZ(), 5, 0.35, 0.35, 0.35, 0.01);
    }

    // Server-authoritative preview uses exactly the same selector as activation.
    private void updateHud(ServerPlayer player, long now) {
        if (player == null) {
            lastHudState = "";
            nextHudHeartbeat = 0;
            return;
        }
        String state = "";
        if (eligible(player) && !(Mimicry.DISABLE_OTHER_POWER.get() && now < stolenUntil)) {
            Spirit shown = spirit != null ? spirit : select(player, now);
            String status = spirit != null ? "active" : now < cooldown ? "cooldown" : "ready";
            long remaining = spirit != null ? expiresAt - now : Math.max(0, cooldown - now);
            state = shown.label + "|" + status + "|" + Math.max(0, (remaining + 999) / 1000);
        }
        if (!state.equals(lastHudState) || (!state.isEmpty() && now >= nextHudHeartbeat)) {
            SimplePackets.SPIRIT_HUD.sendToClient(state, player);
            lastHudState = state;
            nextHudHeartbeat = now + 1000;
        }
    }

    @Override
    public void tick() {
        ServerPlayer player = getPlayer();
        long now = System.currentTimeMillis();
        if (spirit != null) {
            if (!eligible(player) || player != activationPlayer
                    || (Mimicry.DISABLE_OTHER_POWER.get() && now < stolenUntil) || now >= expiresAt) {
                deactivate();
            } else {
                // Lava can ignite the player again after activation.
                if (spirit == Spirit.DRAGON && player.isOnFire()) player.clearFire();
                if (spirit == Spirit.CAT) updateCatProtection(player);
                feedback(player, now);
            }
        }
        updateHud(player, now);
    }

    @Override
    public void turnOff() {
        super.turnOff();
        ServerPlayer player = getPlayer();
        if (player != null) SimplePackets.SPIRIT_HUD.sendToClient("", player);
        lastHudState = "";
        nextHudHeartbeat = 0;
    }

    @Override
    public void deactivate() {
        boolean summoned = spirit != null;
        ServerPlayer player = activationPlayer;
        spirit = null;
        activationPlayer = null;
        if (beegs != null) {
            LIVE_BEEGS.remove(beegs.getUUID());
            if (!beegs.isRemoved()) beegs.discard();
            beegs = null;
        }
        if (player != null) {
            for (MobEffectInstance effect : ownedEffects) {
                if (player.getEffect(effect.getEffect()) == effect) player.removeEffect(effect.getEffect());
            }
        }
        ownedEffects.clear();
        lastDamageAt = 0;
        catFeatherLevel = 1;
        nextFeedback = 0;
        nextHudHeartbeat = 0;
        super.deactivate();
        if (summoned) {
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
