package net.mat0u5.lifeseries.seasons.season.wildlife.wildcards.wildcard.superpowers;

import net.mat0u5.lifeseries.seasons.season.wildlife.wildcards.wildcard.superpowers.superpower.DungeonMaster;
import net.mat0u5.lifeseries.seasons.season.wildlife.wildcards.wildcard.superpowers.superpower.LifeLink;
import net.mat0u5.lifeseries.compatibilities.CompatibilityManager;
import net.mat0u5.lifeseries.compatibilities.voicechat.VoicechatMain;
import net.mat0u5.lifeseries.config.modifiable.ModifiableSound;
import net.mat0u5.lifeseries.config.modifiable.ModifiableText;
import net.mat0u5.lifeseries.seasons.season.wildlife.WildLifeConfig;
import net.mat0u5.lifeseries.seasons.season.wildlife.wildcards.Wildcard;
import net.mat0u5.lifeseries.seasons.season.wildlife.wildcards.Wildcards;
import net.mat0u5.lifeseries.seasons.season.wildlife.wildcards.wildcard.superpowers.superpower.Mimicry;
import net.mat0u5.lifeseries.seasons.season.wildlife.wildcards.wildcard.superpowers.superpower.WildcardPower;
import net.mat0u5.lifeseries.seasons.season.wildlife.wildcards.wildcard.superpowers.superpower.Necromancy;
import net.mat0u5.lifeseries.utils.interfaces.IPlayer;
import net.mat0u5.lifeseries.utils.player.PlayerUtils;
import net.mat0u5.lifeseries.utils.world.DatapackIntegration;
import net.mat0u5.matlib.config.entry.ConfigRef;
import net.minecraft.server.level.ServerPlayer;
import org.jetbrains.annotations.Nullable;

import java.util.*;
import java.util.concurrent.ConcurrentHashMap;

import static net.mat0u5.lifeseries.LifeSeries.livesManager;

public class SuperpowersWildcard extends Wildcard {
    public static final ConfigRef<Boolean> WILDCARD_SUPERPOWERS_DISABLE_INTRO_THEME = ConfigRef.of(() -> WildLifeConfig.get().WILDCARD_SUPERPOWERS_DISABLE_INTRO_THEME);
    public static List<Superpowers> blacklistedPowers = List.of();
    private static final Map<UUID, Superpower> playerSuperpowers = new ConcurrentHashMap<>();
    public static final Map<UUID, Superpowers> preAssignedSuperpowers = new HashMap<>();
    public static final ConfigRef<Integer> ZOMBIES_HEALTH = ConfigRef.of(() -> WildLifeConfig.get().WILDCARD_SUPERPOWERS_ZOMBIES_HEALTH);

    public static void setBlacklist(List<String> blacklist) {
        blacklistedPowers = new ArrayList<>();
        for (String powerName : blacklist) {
            Superpowers power = Superpowers.fromString(powerName.trim());
            if (power == null || power == Superpowers.NULL) continue;
            blacklistedPowers.add(power);
        }
    }

    @Override
    public Wildcards getType() {
        return Wildcards.SUPERPOWERS;
    }

    @Override
    public void activate() {
        rollRandomSuperpowers();
        super.activate();
    }

    public static void dismissDungeonSummons() {
        for (Superpower power : playerSuperpowers.values()) {
            if (power instanceof DungeonMaster master) master.dismiss();
        }
    }

    @Override
    public void deactivate() {
        resetAllSuperpowers();
        super.deactivate();
    }

    public static void onTick() {
        Necromancy.tickManuallyRessurectedPlayers();
        playerSuperpowers.values().forEach(power -> { power.tick(); power.tickCooldownSound(); power.tickGuideReminder(); });
    }

    public static void resetSuperpower(ServerPlayer player) {
        UUID uuid = player.getUUID();
        if (!playerSuperpowers.containsKey(uuid)) {
            return;
        }
        playerSuperpowers.get(uuid).turnOff();
        playerSuperpowers.remove(uuid);
        Necromancy.checkRessurectedPlayersReset();
        DatapackIntegration.deactivateSuperpower(player);
        refreshPowerCommands(player);
    }

    public static void refreshPowerCommands(ServerPlayer player) {
        var server=net.mat0u5.matlib.MatLib.server;
        if(server!=null) server.getCommands().sendCommands(player);
    }
    public static void resetAllSuperpowers() {
        playerSuperpowers.values().forEach(Superpower::turnOff);
        playerSuperpowers.clear();
        PlayerUtils.getAllPlayers().forEach(SuperpowersWildcard::refreshPowerCommands);
        Necromancy.checkRessurectedPlayersReset();
        DatapackIntegration.initSuperpowers();
    }

    public static void rollRandomSuperpowers() {
        rollRandomSuperpowers(livesManager.getAlivePlayers());
    }

    public static void rollRandomSuperpowers(List<ServerPlayer> allPlayers) {
        allPlayers.removeIf(player -> ((IPlayer) player).ls$isDead());
        allPlayers.removeIf(player -> ((IPlayer) player).ls$isWatcher());
        allPlayers.forEach(SuperpowersWildcard::resetSuperpower);

        List<ServerPlayer> prioritizedList = new ArrayList<>();
        //Put all the players with assigned superpowers first - to prevent duplicating powers.
        for (ServerPlayer player : allPlayers) {
            if (preAssignedSuperpowers.containsKey(player.getUUID())) prioritizedList.add(player);
        }
        for (ServerPlayer player : allPlayers) {
            if (!prioritizedList.contains(player)) prioritizedList.add(player);
        }

        for (ServerPlayer player : prioritizedList) {
            if (hasPower(player)) continue;
            Superpowers power = getRandomPower(player);
            Superpower instance = power.getInstance(player);
            if (instance != null) {
                playerSuperpowers.put(player.getUUID(), instance);
                DatapackIntegration.activateSuperpower(player, power);
                refreshPowerCommands(player);
                if (instance instanceof WildcardPower rotating) rotating.tick();
            }
        }
        if (!WILDCARD_SUPERPOWERS_DISABLE_INTRO_THEME.get()) {
            var assigned = allPlayers
                    .stream()
                    .filter(SuperpowersWildcard::hasPower)
                    .toList();
            ModifiableSound.WILDLIFE_SUPERPOWERS.play(assigned, 0.2f, 1);
        }
    }

    private static Superpowers getRandomPower(ServerPlayer player) {
        if (preAssignedSuperpowers.containsKey(player.getUUID())) {
            Superpowers power = preAssignedSuperpowers.get(player.getUUID());
            preAssignedSuperpowers.remove(player.getUUID());
            return power;
        }

        List<Superpowers> implemented = new ArrayList<>(Superpowers.getImplemented());
        blacklistedPowers.forEach(implemented::remove);
        implemented.removeIf(power -> !isUsableBy(power, player));
        if (!WildLifeConfig.get().WILDCARD_SUPERPOWERS_GARDEN_RANDOM.get()) {
            implemented.removeIf(Superpowers::isGardenPower);
        }
        if (CompatibilityManager.voicechatLoaded() && !VoicechatMain.isConnectedToSVC(player.getUUID())) {
            implemented.remove(Superpowers.LISTENING);
        }

        List<Superpowers> nonAssigned = new ArrayList<>(implemented);
        for (Superpower assignedPower : playerSuperpowers.values()) {
            Superpowers power = assignedPower.getSuperpower();
            nonAssigned.remove(power);
        }
        Collections.shuffle(nonAssigned);

        boolean canHaveNecromancy = false;
        if (nonAssigned.contains(Superpowers.NECROMANCY) && Necromancy.shouldBeIncluded()) {
            int alivePlayersNum = livesManager.getAlivePlayers().size();
            int deadPlayersNum = livesManager.getDeadPlayers().size();
            int totalPlayersNum = alivePlayersNum + deadPlayersNum;
            if (totalPlayersNum >= 6) {
                canHaveNecromancy = true;
                if (player.getRandom().nextDouble() <= (double)deadPlayersNum / (double)alivePlayersNum) {
                    return Superpowers.NECROMANCY;
                }
            }
        }
        if (!canHaveNecromancy) {
            implemented.remove(Superpowers.NECROMANCY);
            nonAssigned.remove(Superpowers.NECROMANCY);
        }

        //A shuffled queue with assigned superpowers at the very end - we can just choose the first power in the list.
        List<Superpowers> queue = new ArrayList<>(nonAssigned);
        for (Superpower assignedPower : playerSuperpowers.values()) {
            //This puts all the assigned powers at the end of the queue.
            Superpowers power = assignedPower.getSuperpower();
            if (!implemented.contains(power)) continue;
            queue.remove(power);
            queue.add(power);
        }

        return queue.isEmpty() ? Superpowers.NULL : queue.get(0);
    }

    public static void setSuperpower(ServerPlayer player, Superpowers superpower) {
        assignSuperpower(player, superpower);

        if (!WILDCARD_SUPERPOWERS_DISABLE_INTRO_THEME.get()) {
            ModifiableSound.WILDLIFE_SUPERPOWERS.play(player, 0.2f, 1);
        }
    }

    /** Gives the power without the intro theme. Returns null when this server cannot create it. */
    @Nullable
    public static Superpower assignSuperpower(ServerPlayer player, Superpowers superpower) {
        if (playerSuperpowers.containsKey(player.getUUID())) {
            playerSuperpowers.get(player.getUUID()).turnOff();
        }
        Superpower instance = superpower.getInstance(player);
        if (instance != null) {
            playerSuperpowers.put(player.getUUID(), instance);
            DatapackIntegration.activateSuperpower(player, superpower);
            refreshPowerCommands(player);
            if (instance instanceof WildcardPower rotating) rotating.tick();
        }
        Necromancy.checkRessurectedPlayersReset();
        return instance;
    }

    /** A copy of who holds which power, including offline players. */
    public static Map<UUID, Superpower> assignments() {
        return Map.copyOf(playerSuperpowers);
    }

    /** The assignment itself, not the power it currently rolls or mimics. */
    @Nullable
    public static Superpower getAssignment(ServerPlayer player) {
        return playerSuperpowers.get(player.getUUID());
    }

    /** Switches off whatever is running and keeps the assignments. */
    public static void suspendSuperpowers() {
        playerSuperpowers
                .values()
                .stream()
                .filter(power -> power.active && !(power instanceof WildcardPower) && !(power instanceof LifeLink))
                .forEach(Superpower::deactivate);
    }

    /** Whether a player may own this power outside the wildcard, following the same pool as the random roll. */
    public static boolean isEarnable(Superpowers power) {
        if (power == Superpowers.NULL || power == Superpowers.WILDCARD) return false;
        else if (!Superpowers.getImplemented().contains(power) || blacklistedPowers.contains(power)) return false;
        else if (power.isGardenPower() && !WildLifeConfig.get().WILDCARD_SUPERPOWERS_GARDEN_RANDOM.get()) return false;
        return power != Superpowers.NECROMANCY || Necromancy.shouldBeIncluded();
    }

    /** Whether the power has someone to work on, so it is worth handing to this player at random. */
    public static boolean isUsableBy(Superpowers power, ServerPlayer player) {
        return !power.requiresOtherPlayer() || PlayerUtils.hasOtherLivingPlayer(player);
    }

    public static Superpower.KeyPressResult pressedSuperpowerKey(ServerPlayer player) {
        if (playerSuperpowers.containsKey(player.getUUID())) {
            if (((IPlayer) player).ls$isAlive()) {
                Superpower power = playerSuperpowers.get(player.getUUID());
                Superpower.KeyPressResult result = power.onKeyPressed();
                if (result == Superpower.KeyPressResult.STOLEN) {
                    Superpower effective = getSuperpowerInstance(player);
                    Mimicry.displayStolenPowerActionbar(effective != null ? effective : power, player);
                }
                return result;
            }
            else {
                PlayerUtils.displayMessageToPlayer(player, ModifiableText.WILDLIFE_SUPERPOWERS_DEAD.get(), 60);
                return Superpower.KeyPressResult.DEAD;
            }
        }
        return Superpower.KeyPressResult.MISSING;
    }

    public static boolean hasPower(ServerPlayer player) {
        return playerSuperpowers.containsKey(player.getUUID());
    }

    public static boolean hasActivePower(ServerPlayer player, Superpowers superpower) {
        if (!playerSuperpowers.containsKey(player.getUUID())) return false;
        Superpower power = playerSuperpowers.get(player.getUUID());
        if (power instanceof WildcardPower rotating && superpower != Superpowers.WILDCARD) {
            Superpower rolled = rotating.getRolledPower();
            return rolled != null && rolled.getSuperpower() == superpower;
        }
        if (power instanceof Mimicry mimicry && superpower != Superpowers.MIMICRY) {
            return mimicry.getMimickedPower().getSuperpower() == superpower;
        }
        return power.getSuperpower() == superpower;
    }

    public static boolean hasActivatedPower(ServerPlayer player, Superpowers superpower) {
        if (!hasActivePower(player, superpower)) return false;
        Superpower power = playerSuperpowers.get(player.getUUID());
        if (power instanceof WildcardPower rotating && superpower != Superpowers.WILDCARD) {
            Superpower rolled = rotating.getRolledPower();
            return rolled != null && rolled.active;
        }
        if (power instanceof Mimicry mimicry && superpower != Superpowers.MIMICRY) {
            return mimicry.getMimickedPower().active;
        }
        return power.active;
    }
    public static boolean anyoneHasActivatedPower(Superpowers superpower) {
        for (ServerPlayer player : livesManager.getAlivePlayers()) {
            if (hasActivatedPower(player, superpower)) {
                return true;
            }
        }
        return false;
    }

    public static Superpowers getSuperpower(ServerPlayer player) {
        if (playerSuperpowers.containsKey(player.getUUID())) {
            Superpower power = playerSuperpowers.get(player.getUUID());
            if (power instanceof WildcardPower rotating && rotating.getRolledPower() != null) {
                return rotating.getRolledPower().getSuperpower();
            }
            if (power instanceof Mimicry mimicry) {
                return mimicry.getMimickedPower().getSuperpower();
            }
            return power.getSuperpower();
        }
        return Superpowers.NULL;
    }

    /** Stable assignment, even while Wildcard has a different effective power. */
    @Nullable
    public static WildcardPower getWildcardAssignment(ServerPlayer player) {
        Superpower power = playerSuperpowers.get(player.getUUID());
        return power instanceof WildcardPower rotating ? rotating : null;
    }

    /** Access the current assigned/rolled ability, but not a temporarily mimicked power. */
    @Nullable
    public static Superpower getAssignedSuperpowerInstance(ServerPlayer player) {
        Superpower assigned = playerSuperpowers.get(player.getUUID());
        return assigned instanceof WildcardPower rotating ? rotating.getRolledPower() : assigned;
    }

    @Nullable
    public static Superpower getSuperpowerInstance(ServerPlayer player) {
        if (!playerSuperpowers.containsKey(player.getUUID())) return null;
        Superpower power = playerSuperpowers.get(player.getUUID());
        if (power instanceof WildcardPower rotating) return rotating.getRolledPower() != null ? rotating.getRolledPower() : rotating;
        if (power instanceof Mimicry mimicry) {
            return mimicry.getMimickedPower();
        }
        return power;
    }
}
