package net.mat0u5.lifeseries.seasons.season.wildlife.wildcards.wildcard.superpowers.superpower;

import net.mat0u5.lifeseries.seasons.season.wildlife.wildcards.wildcard.superpowers.SuperpowerCooldownService;
import net.mat0u5.lifeseries.seasons.season.wildlife.WildLifeConfig;
import net.mat0u5.lifeseries.seasons.season.wildlife.wildcards.wildcard.superpowers.Superpower;
import net.mat0u5.lifeseries.seasons.season.wildlife.wildcards.wildcard.superpowers.Superpowers;
import net.mat0u5.lifeseries.utils.interfaces.IPlayer;
import net.mat0u5.lifeseries.utils.player.PlayerUtils;
import net.mat0u5.matlib.utils.world.LevelUtils;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

public class Checkpoint extends Superpower {
    private record Snapshot(ServerLevel level, Vec3 position, float yaw, float pitch,
                            float health, int food, float saturation, long expiresAt) {}

    private Snapshot snapshot;
    private long nextFeedbackAt;
    private long feedbackPausedUntil;
    private MobEffectInstance checkpointSpeed;
    private ServerPlayer speedPlayer;

    public Checkpoint(ServerPlayer player) {
        super(player);
    }

    @Override
    public Superpowers getSuperpower() {
        return Superpowers.CHECKPOINT;
    }

    @Override
    public int getCooldownMillis() {
        return secondsToMillis(WildLifeConfig.get().SUPERPOWER_COOLDOWN_CHECKPOINT.get());
    }

    private static int secondsToMillis(int seconds) {
        return (int) Math.min(Integer.MAX_VALUE, Math.max(1L, seconds) * 1000L);
    }

    @Override
    public KeyPressResult onKeyPressed() {
        ServerPlayer player = getPlayer();
        if (!eligible(player)) return KeyPressResult.DEAD;
        if (Mimicry.DISABLE_OTHER_POWER.get() && SuperpowerCooldownService.now() < stolenUntil) {
            return KeyPressResult.STOLEN;
        }
        tick();
        if (SuperpowerCooldownService.now() < cooldown) {
            sendCooldownPacket();
            return KeyPressResult.COOLDOWN;
        }
        if (snapshot != null) {
            if (!recall(player)) return KeyPressResult.MISSING;
            return KeyPressResult.DEACTIVATED;
        }
        if (!save(player)) return KeyPressResult.MISSING;
        return KeyPressResult.ACTIVATED;
    }

    @Override
    public void activate() {
        ServerPlayer player = getPlayer();
        if (eligible(player) && snapshot == null && SuperpowerCooldownService.now() >= cooldown) save(player);
    }

    private boolean eligible(ServerPlayer player) {
        return player != null && player.isAlive() && !player.isSpectator()
                && ((IPlayer) player).ls$isAlive() && !((IPlayer) player).ls$isWatcher();
    }

    private boolean save(ServerPlayer player) {
        ServerLevel level = ((IPlayer) player).ls$getServerLevel();
        if (!player.onGround() || player.isPassenger() || !safeDestination(player, level, player.position())) {
            message(player, "Find safe, solid ground to set a checkpoint.");
            return false;
        }
        snapshot = new Snapshot(level, player.position(), player.getYRot(), player.getXRot(),
                player.getHealth(), player.getFoodData().getFoodLevel(),
                player.getFoodData().getSaturationLevel(),
                SuperpowerCooldownService.now() + secondsToMillis(WildLifeConfig.get().SUPERPOWER_CHECKPOINT_DURATION.get()));
        active = true;
        refreshSpeed(player);
        particles(level, snapshot.position());
        nextFeedbackAt = 0;
        feedbackPausedUntil = 0;
        updateFeedback(player, SuperpowerCooldownService.now());
        triggerActivated();
        return true;
    }

    private boolean recall(ServerPlayer player) {
        Snapshot saved = snapshot;
        ServerLevel level = ((IPlayer) player).ls$getServerLevel();
        if (level != saved.level()) {
            deactivate();
            return false;
        }
        int range = Math.max(1, WildLifeConfig.get().SUPERPOWER_CHECKPOINT_RANGE.get());
        if (player.position().distanceToSqr(saved.position()) > (double) range * range) {
            feedbackPausedUntil = SuperpowerCooldownService.now() + 2000;
            message(player, "Checkpoint is out of range.");
            return false;
        }
        if (player.isPassenger() || !safeDestination(player, level, saved.position())) {
            feedbackPausedUntil = SuperpowerCooldownService.now() + 2000;
            message(player, "Checkpoint is obstructed, unsafe or unloaded.");
            return false;
        }
        particles(level, player.position());
        LevelUtils.teleport(player, level, saved.position(), saved.yaw(), saved.pitch());
        player.setDeltaMovement(Vec3.ZERO);
        // Teleporting must not carry the original fall distance to the destination.
        player.resetFallDistance();
        if (WildLifeConfig.get().SUPERPOWER_CHECKPOINT_RESTORE_VITALS.get()) {
            player.setHealth(Math.min(player.getMaxHealth(), saved.health()));
            player.getFoodData().setFoodLevel(saved.food());
            player.getFoodData().setSaturation(Math.min(saved.food(), saved.saturation()));
        }
        particles(level, saved.position());
        deactivate();
        message(player, "Checkpoint recalled.");
        return true;
    }

    private boolean safeDestination(ServerPlayer player, ServerLevel level, Vec3 pos) {
        BlockPos feet = BlockPos.containing(pos);
        BlockPos floor = feet.below();
        AABB box = player.getBoundingBox().move(pos.subtract(player.position()));
        if (!level.getWorldBorder().isWithinBounds(box)) return false;
        for (BlockPos block : BlockPos.betweenClosed(
                BlockPos.containing(box.minX, box.minY - 0.1, box.minZ),
                BlockPos.containing(box.maxX, box.maxY, box.maxZ))) {
            if (!level.hasChunkAt(block)) return false;
            var state = level.getBlockState(block);
            if (!state.getFluidState().isEmpty() || state.is(Blocks.FIRE)
                    || state.is(Blocks.SOUL_FIRE) || state.is(Blocks.CACTUS)
                    || state.is(Blocks.MAGMA_BLOCK) || state.is(Blocks.CAMPFIRE)
                    || state.is(Blocks.SOUL_CAMPFIRE) || state.is(Blocks.POWDER_SNOW)
                    || state.is(Blocks.SWEET_BERRY_BUSH) || state.is(Blocks.WITHER_ROSE)) return false;
        }
        return level.hasChunkAt(floor)
                && level.getBlockState(floor).isFaceSturdy(level, floor, net.minecraft.core.Direction.UP)
                && level.noCollision(player, box);
    }

    @Override
    public void tick() {
        if (snapshot == null) return;
        ServerPlayer player = getPlayer();
        if (!eligible(player) || ((IPlayer) player).ls$getServerLevel() != snapshot.level()
                || SuperpowerCooldownService.now() >= snapshot.expiresAt()
                || (Mimicry.DISABLE_OTHER_POWER.get() && SuperpowerCooldownService.now() < stolenUntil)) {
            deactivate();
            if (eligible(player)) message(player, "Checkpoint expired or invalidated.");
            return;
        }
        refreshSpeed(player);
        updateFeedback(player, SuperpowerCooldownService.now());
    }

    private void refreshSpeed(ServerPlayer player) {
        if (speedPlayer != null && speedPlayer != player) clearSpeed();
        MobEffectInstance current = player.getEffect(MobEffects.SPEED);
        if (current != null) {
            // Preserve independent potion effects, including stronger or longer Speed.
            if (current != checkpointSpeed || current.getAmplifier() != 0 || current.getDuration() > 15) {
                checkpointSpeed = null;
                speedPlayer = null;
                return;
            }
            if (current.getDuration() > 5) return;
        }
        player.addEffect(new MobEffectInstance(MobEffects.SPEED, 15, 0, false, false, true));
        checkpointSpeed = player.getEffect(MobEffects.SPEED);
        speedPlayer = player;
    }

    private void clearSpeed() {
        if (speedPlayer != null && checkpointSpeed != null
                && speedPlayer.getEffect(MobEffects.SPEED) == checkpointSpeed
                && checkpointSpeed.getAmplifier() == 0 && checkpointSpeed.getDuration() <= 15) {
            speedPlayer.removeEffect(MobEffects.SPEED);
        }
        checkpointSpeed = null;
        speedPlayer = null;
    }

    private void updateFeedback(ServerPlayer player, long now) {
        if (now < nextFeedbackAt) return;
        nextFeedbackAt = now + 500;
        Snapshot saved = snapshot;
        if (saved == null) return;
        Vec3 pos = saved.position();
        BlockPos block = BlockPos.containing(pos);
        ServerLevel level = saved.level();
        if (level.hasChunkAt(block)) {
            // A vertical, non-solid particle marker; no entity or block cleanup required.
            for (int i = 0; i <= 8; i++) {
                level.sendParticles(ParticleTypes.END_ROD, pos.x(), pos.y() + i * 0.4, pos.z(),
                        1, 0, 0, 0, 0);
            }
            level.sendParticles(ParticleTypes.PORTAL, pos.x(), pos.y() + 0.15, pos.z(),
                    12, 0.4, 0.05, 0.4, 0);
        }
        if (now < feedbackPausedUntil) return;
        long seconds = Math.max(0, (saved.expiresAt() - now + 999) / 1000);
        double distance = player.position().distanceTo(pos);
        double dx = pos.x() - player.getX();
        double dz = pos.z() - player.getZ();
        String direction = "";
        if (dx * dx + dz * dz >= 1) {
            String[] compass = {"S", "SW", "W", "NW", "N", "NE", "E", "SE"};
            int sector = Math.floorMod((int) Math.round(Math.toDegrees(Math.atan2(-dx, dz)) / 45), 8);
            direction = " " + compass[sector];
        }
        int maxRange = Math.max(1, WildLifeConfig.get().SUPERPOWER_CHECKPOINT_RANGE.get());
        double rangeFraction = distance / maxRange;
        var distanceColor = rangeFraction >= 0.9 ? net.minecraft.ChatFormatting.RED
                : rangeFraction >= 0.75 ? net.minecraft.ChatFormatting.YELLOW : net.minecraft.ChatFormatting.WHITE;
        var hud = Component.literal("Checkpoint: " + seconds + "s | ")
                .append(Component.literal(Math.round(distance) + "m").withStyle(distanceColor))
                .append(Component.literal(direction + " | " + block.getX() + ", " + block.getY() + ", " + block.getZ()));
        if (distance > maxRange) hud.append(Component.literal(" | OUT OF RANGE").withStyle(net.minecraft.ChatFormatting.RED));
        PlayerUtils.displayMessageToPlayer(player, hud, 15);
    }

    @Override
    public void deactivate() {
        boolean hadCheckpoint = snapshot != null;
        clearSpeed();
        snapshot = null;
        nextFeedbackAt = 0;
        feedbackPausedUntil = 0;
        super.deactivate();
        if (hadCheckpoint) {
            cooldown(getCooldownMillis());
            if (getPlayer() != null) {
                PlayerUtils.displayMessageToPlayer(getPlayer(), Component.literal(""), 0);
                sendCooldownPacket();
                sendShowCooldownPacket();
            }
        }
    }

    private void particles(ServerLevel level, Vec3 pos) {
        level.sendParticles(ParticleTypes.PORTAL, pos.x(), pos.y() + 0.9, pos.z(),
                40, 0.3, 0.5, 0.3, 0);
    }

    private void message(ServerPlayer player, String text) {
        PlayerUtils.displayMessageToPlayer(player, Component.literal(text), 60);
    }
}
