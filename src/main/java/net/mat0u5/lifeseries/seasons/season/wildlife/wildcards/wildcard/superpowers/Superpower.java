package net.mat0u5.lifeseries.seasons.season.wildlife.wildcards.wildcard.superpowers;

import net.mat0u5.lifeseries.network.packets.simple.SimplePackets;
import net.mat0u5.lifeseries.seasons.season.wildlife.wildcards.wildcard.superpowers.superpower.Mimicry;
import net.mat0u5.lifeseries.seasons.session.SessionTranscript;
import net.mat0u5.lifeseries.utils.player.PlayerUtils;
import net.mat0u5.lifeseries.utils.world.DatapackIntegration;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.mat0u5.lifeseries.seasons.season.wildlife.WildLifeConfig;
import org.jetbrains.annotations.Nullable;

import java.util.List;
import java.util.UUID;

public abstract class Superpower {

    public enum KeyPressResult {
        MISSING,
        DEAD,
        COOLDOWN,
        ACTIVATED,
        DEACTIVATED,
        STOLEN
    }

    public boolean active = false;
    public long stolenUntil = 0;
    public long cooldown = 0;
    private final UUID playerUUID;
    private final long assignedAt;
    private long observedCooldown;
    private long announcedCooldown;
    private long lastGuideReminder = -1;
    private boolean guideReadyAnnounced;
    public Superpower(ServerPlayer player) {
        playerUUID = player.getUUID();
        assignedAt = SuperpowerCooldownService.now();
        SessionTranscript.newSuperpower(player, getSuperpower());
    }

    @Nullable
    public ServerPlayer getPlayer() {
        return PlayerUtils.getPlayer(playerUUID);
    }

    public long getAssignedAt() { return assignedAt; }

    public abstract Superpowers getSuperpower();
    public abstract int getCooldownMillis();

    public void tick() {}

    /** Called centrally, independently of whether a subclass overrides tick(). */
    public void tickCooldownSound() {
        long now=SuperpowerCooldownService.now();
        if(cooldown>now) observedCooldown=cooldown;
        else if(cooldown>0 && cooldown==observedCooldown && announcedCooldown!=cooldown) {
            announcedCooldown=cooldown;
            playReadySound(false);
        }
        if(cooldown<=0) observedCooldown=0;
        if (SuperpowerCooldownService.isSyncTick()) sendCooldownPacket();
    }

    /** Chat countdown avoids overwriting the power's own actionbar/HUD. */
    public void tickGuideReminder() {
        if (!getSuperpower().isGardenPower()) return;
        ServerPlayer player = getPlayer();
        WildLifeConfig config = WildLifeConfig.get();
        if (!SuperpowerGuides.canNotify(player, this, config)) return;
        long remaining = SuperpowerGuides.remainingMillis(this, config);
        if (remaining == 0) {
            if (!guideReadyAnnounced) {
                guideReadyAnnounced = true;
                player.sendSystemMessage(Component.literal("Your superpower guide is ready! ")
                        .withStyle(ChatFormatting.GREEN, ChatFormatting.BOLD)
                        .append(Component.literal("Use /superpower guide to claim it.").withStyle(ChatFormatting.GOLD)));
            }
            return;
        }
        if (guideReadyAnnounced) {
            guideReadyAnnounced = false;
            lastGuideReminder = -1;
        }
        long seconds = (remaining + 999L) / 1000L;
        // Initial countdown, then five-minute milestones and the final minute.
        long milestone = seconds > 60 ? (seconds + 299L) / 300L : 0L;
        if (lastGuideReminder == milestone) return;
        lastGuideReminder = milestone;
        player.sendSystemMessage(Component.literal("Superpower guide: ")
                .withStyle(ChatFormatting.GOLD)
                .append(Component.literal(SuperpowerGuides.countdown(remaining)).withStyle(ChatFormatting.YELLOW, ChatFormatting.BOLD))
                .append(Component.literal(" until /superpower guide is available.").withStyle(ChatFormatting.GRAY)));
    }

    protected void playReadySound(boolean secondary) {
        ServerPlayer player=getPlayer();
        if(player==null || !player.isAlive() || player.isSpectator() || (Mimicry.DISABLE_OTHER_POWER.get() && SuperpowerCooldownService.now()<stolenUntil)) return;
        ((net.mat0u5.lifeseries.utils.interfaces.IPlayer)player).ls$playNotifySound(
            secondary ? net.minecraft.sounds.SoundEvents.NOTE_BLOCK_PLING.value() : net.minecraft.sounds.SoundEvents.EXPERIENCE_ORB_PICKUP,
            net.minecraft.sounds.SoundSource.PLAYERS, 0.8f, secondary ? 1.4f : 1.0f);
    }

    public KeyPressResult onKeyPressed() {
        if (Mimicry.DISABLE_OTHER_POWER.get() && SuperpowerCooldownService.now() < stolenUntil) {
            return KeyPressResult.STOLEN;
        }
        if (SuperpowerCooldownService.now() < cooldown) {
            sendCooldownPacket();
            return KeyPressResult.COOLDOWN;
        }
        activate();
        return KeyPressResult.ACTIVATED;
    }

    public void activate() {
        active = true;
        cooldown(getCooldownMillis());
        triggerActivated();
    }

    public void deactivate() {
        active = false;
    }

    public void turnOff() {
        deactivate();
        if (getPlayer() != null) SimplePackets.SUPERPOWER_COOLDOWN.sendToClient(0L, getPlayer());
    }

    public void cooldown(int millis) {
        cooldown = SuperpowerCooldownService.deadline(millis);
        observedCooldown = millis > 0 ? cooldown : 0;
        announcedCooldown = 0;
    }

    public void sendCooldownPacket() {
        ServerPlayer player = getPlayer();
        if (player != null) SimplePackets.SUPERPOWER_COOLDOWN.sendToClient(SuperpowerCooldownService.remaining(cooldown), player);
    }
    public void sendShowCooldownPacket() {
        SimplePackets.SUPERPOWER_SHOW_COOLDOWN.sendToClient(getPlayer());
    }

    public void triggerActivated() {
        ServerPlayer player = getPlayer();
        if (player != null) {
            DatapackIntegration.EVENT_SUPERPOWER_TRIGGER.trigger(List.of(
                    new DatapackIntegration.Events.MacroEntry("Player", player.getScoreboardName()),
                    new DatapackIntegration.Events.MacroEntry("SuperpowerIndex", String.valueOf(getSuperpower().getIndex()))
            ));
        }
    }
}
