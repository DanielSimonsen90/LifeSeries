package net.mat0u5.lifeseries.seasons.season.wildlife.wildcards.wildcard.superpowers.superpower;

import net.mat0u5.lifeseries.LifeSeries;
import net.mat0u5.lifeseries.compatibilities.CompatibilityManager;
import net.mat0u5.lifeseries.compatibilities.voicechat.VoicechatMain;
import net.mat0u5.lifeseries.network.packets.simple.SimplePackets;
import net.mat0u5.lifeseries.seasons.season.wildlife.WildLifeConfig;
import net.mat0u5.lifeseries.seasons.season.wildlife.wildcards.wildcard.superpowers.*;
import net.mat0u5.lifeseries.utils.interfaces.IPlayer;
import net.mat0u5.lifeseries.utils.player.PlayerUtils;
import net.mat0u5.lifeseries.utils.world.DatapackIntegration;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/** An assignment that delegates to a real power for each rotation. */
public final class WildcardPower extends Superpower {
    // Reuse inactive instances so per-mob, partner, and other secondary
    // cooldowns cannot be bypassed by a short rotation interval.
    private final Map<Superpowers, Superpower> instances = new EnumMap<>(Superpowers.class);
    private Superpower rolled;
    private Superpowers previous = Superpowers.NULL;
    private long nextRotationAt;
    private long lastTickAt = -1;
    private long nextHudAt;
    private boolean announcedEmpty;

    public WildcardPower(ServerPlayer player) {
        super(player);
    }

    @Override public Superpowers getSuperpower() { return Superpowers.WILDCARD; }

    @Override public int getCooldownMillis() {
        return (int)Math.min(Integer.MAX_VALUE, intervalMillis());
    }

    private static long intervalMillis() {
        return 1000L * Math.max(1, WildLifeConfig.get().SUPERPOWER_WILDCARD_INTERVAL.get());
    }

    public Superpower getRolledPower() { return rolled; }

    private static boolean paused() {
        return LifeSeries.currentSession != null && LifeSeries.currentSession.statusPaused();
    }

    private static boolean living(ServerPlayer player) {
        return player != null && player.isAlive() && !PlayerUtils.isFakePlayer(player)
                && ((IPlayer) player).ls$isAlive() && !((IPlayer) player).ls$isWatcher();
    }

    public static List<Superpowers> eligiblePowers(ServerPlayer player) {
        var config = WildLifeConfig.get();
        List<Superpowers> pool = new ArrayList<>(Superpowers.getImplemented());
        pool.removeIf(p -> p == Superpowers.NULL || p == Superpowers.MIMICRY || p == Superpowers.WILDCARD);
        pool.removeAll(SuperpowersWildcard.blacklistedPowers);
        for (String id : config.SUPERPOWER_WILDCARD_BLACKLIST.get()) pool.remove(Superpowers.fromString(id.trim()));
        if (!CompatibilityManager.voicechatLoaded() || !VoicechatMain.isConnectedToSVC(player.getUUID()))
            pool.remove(Superpowers.LISTENING);
        if (!Necromancy.shouldBeIncluded()) pool.remove(Superpowers.NECROMANCY);
        return pool;
    }

    private Superpower instance(Superpowers type, ServerPlayer player) {
        Superpower cached = instances.get(type);
        // Life Link must make the Last Heart decision at each assignment,
        // because the holder may have become red in a different rotation.
        if (cached instanceof LifeLink link &&
                link.assignedAsLastHeart() != (net.mat0u5.lifeseries.garden.GardenEventService.wildlife()
                        && ((IPlayer)player).ls$isOnLastLife(false))) {
            Superpower replacement = type.getInstance(player);
            if (replacement != null) {
                replacement.cooldown = cached.cooldown;
                replacement.stolenUntil = cached.stolenUntil;
                instances.put(type, replacement);
            }
            return replacement;
        }
        if (cached != null) return cached;
        Superpower created = type.getInstance(player);
        if (created != null) instances.put(type, created);
        return created;
    }

    private void retire() {
        if (rolled == null) return;
        Superpower old = rolled;
        previous = old.getSuperpower();
        long priorCooldown = old.cooldown;
        boolean wasActive = old.active;
        // An unused toggle has nothing to clean up. Some vanilla toggles
        // remove potion effects on deactivation, so do not strip unrelated ones.
        if (wasActive || !(old instanceof ToggleableSuperpower)) old.turnOff();
        else if (getPlayer() != null) SimplePackets.SUPERPOWER_COOLDOWN.sendToClient(0L, getPlayer());
        // Toggleable powers start their deactivation cooldown in turnOff;
        // never shorten an existing cooldown or penalize an unused power.
        old.cooldown = Math.max(priorCooldown, wasActive ? old.cooldown : priorCooldown);
        if (old instanceof Bloodlust) instances.remove(Superpowers.BLOODLUST); // new roll starts at a neutral meter
        rolled = null;
        active = false;
        Necromancy.checkRessurectedPlayersReset();
    }

    private void rotate(ServerPlayer player, long now) {
        retire();
        List<Superpowers> pool = eligiblePowers(player);
        pool.remove(previous); // even with a one-entry pool, never repeat consecutively
        while (!pool.isEmpty() && rolled == null) {
            Superpowers type = pool.remove(player.getRandom().nextInt(pool.size()));
            rolled = instance(type, player);
        }
        if (rolled == null) {
            nextRotationAt = now + 5000;
            DatapackIntegration.activateSuperpower(player, Superpowers.WILDCARD);
            SuperpowersWildcard.refreshPowerCommands(player);
            if (!announcedEmpty) {
                player.sendSystemMessage(Component.literal("Wildcard: no different eligible power is available yet.").withStyle(ChatFormatting.YELLOW));
                announcedEmpty = true;
            }
            return;
        }
        announcedEmpty = false;
        active = true;
        nextRotationAt = now + intervalMillis();
        DatapackIntegration.activateSuperpower(player, rolled.getSuperpower());
        SuperpowersWildcard.refreshPowerCommands(player);
        String name = displayName(rolled);
        PlayerUtils.sendTitle(player, Component.literal("Wildcard: " + name).withStyle(ChatFormatting.LIGHT_PURPLE), 10, 50, 10);
        player.sendSystemMessage(Component.literal(name + ": ").withStyle(ChatFormatting.LIGHT_PURPLE, ChatFormatting.BOLD)
                .append(Component.literal(description(rolled)).withStyle(ChatFormatting.WHITE))
                .append(Component.literal(" /superpower guide").withStyle(ChatFormatting.GRAY)));
        playReadySound(true);
        rolled.sendCooldownPacket();
        nextHudAt = 0;
    }

    @Override public void tick() {
        if (paused()) return;
        long now = SuperpowerCooldownService.now();
        if (now == lastTickAt) return;
        lastTickAt = now;
        ServerPlayer player = getPlayer();
        if (player == null) {
            // Let existing power cleanup handle disconnects; don't grant a
            // new ability to someone who is not online.
            if (rolled != null) rolled.tick();
            return;
        }
        if (!((IPlayer)player).ls$isAlive() || ((IPlayer)player).ls$isWatcher()) {
            retire();
            SimplePackets.WILDCARD_POWER_HUD.sendToClient("", player);
            return;
        }
        if (!living(player)) return;
        if (now >= nextRotationAt) rotate(player, now);
        if (rolled != null) {
            rolled.tick();
            rolled.tickCooldownSound();
        }
        if (now >= nextHudAt) {
            nextHudAt = now + 500;
            long seconds = (Math.max(0, nextRotationAt - now) + 999) / 1000;
            String name = rolled == null ? "Waiting for a roll" : displayName(rolled);
            SimplePackets.WILDCARD_POWER_HUD.sendToClient("§dWildcard §7| §f" + name + " §7| §e"
                    + (seconds / 60) + ":" + String.format(Locale.ROOT, "%02d", seconds % 60), player);
        }
    }

    @Override public KeyPressResult onKeyPressed() {
        if (paused()) return KeyPressResult.COOLDOWN;
        tick();
        return rolled == null ? KeyPressResult.MISSING : rolled.onKeyPressed();
    }

    // The delegate owns its cooldown/HUD and the normal 20-minute guide
    // delay is deliberately not applied to temporary rolls.
    @Override public void tickCooldownSound() {}
    @Override public void tickGuideReminder() {}
    @Override public void sendCooldownPacket() {
        if (rolled != null) rolled.sendCooldownPacket();
    }

    @Override public void deactivate() {
        retire();
        instances.clear();
        ServerPlayer player = getPlayer();
        if (player != null) SimplePackets.WILDCARD_POWER_HUD.sendToClient("", player);
        super.deactivate();
    }

    public static String displayName(Superpower power) {
        if (power instanceof LifeLink link && link.assignedAsLastHeart()) return "Last Heart";
        if (power.getSuperpower() == Superpowers.EGGUH) return "Egguh Sanctuary";
        if (power.getSuperpower() == Superpowers.CREAKING) return "Creaking";
        StringBuilder name = new StringBuilder();
        for (String word : power.getSuperpower().getString().split("_")) {
            if (name.length() > 0) name.append(' ');
            name.append(Character.toUpperCase(word.charAt(0))).append(word.substring(1));
        }
        return name.toString();
    }

    public static String description(Superpower power) {
        if (power instanceof LifeLink link && link.assignedAsLastHeart())
            return "Press power to dash or heal; a ready survival ability can protect you from a fatal hit.";
        return switch (power.getSuperpower()) {
            case TIME_CONTROL -> "Press power to briefly slow the world.";
            case CREAKING -> "Press power to summon friendly Creakings.";
            case WIND_CHARGE -> "Toggle a wind-charge and mace kit with fall protection.";
            case ASTRAL_PROJECTION -> "Toggle a spectator projection while leaving your body behind.";
            case SUPER_PUNCH -> "Toggle powerful knockback and the ability to ride other players.";
            case TELEPORTATION -> "Look at a destination to teleport, or a player to swap places.";
            case LISTENING -> "Toggle and look toward a distant location to listen through voice chat.";
            case SHADOW_PLAY -> "Press power to blind nearby players and briefly become invisible.";
            case FLIGHT -> "Press power to launch into elytra-style flight.";
            case PLAYER_DISGUISE -> "Look at another player and activate to copy their appearance.";
            case ANIMAL_DISGUISE -> "Toggle an animal disguise; look at a mob to choose its form.";
            case TRIPLE_JUMP -> "Toggle the ability to jump again in midair.";
            case INVISIBILITY -> "Toggle invisibility.";
            case SUPERSPEED -> "Toggle increased movement speed at the cost of hunger.";
            case NECROMANCY -> "Press power to temporarily resurrect eliminated players as allies.";
            case FALLEN_ANGEL -> "Transform randomly into a healing Angel or a flying Demon.";
            case SPIRIT_BLOSSOM -> "Call the spirit suited to your current situation.";
            case CHECKPOINT -> "Create a checkpoint and recall before it expires.";
            case DUNGEON_MASTER -> "Open the summon menu; defeat supported mobs to unlock companions.";
            case BLOODLUST -> "Kill mobs and justified players to fill your passive blood meter.";
            case LIFE_LINK -> "Look at a player and bond to protect, heal and travel toward them.";
            case EGGUH -> "Summon a recovery sanctuary, or sneak and activate for a portable blessing.";
            default -> "Use your superpower key to activate your current power.";
        };
    }
}
