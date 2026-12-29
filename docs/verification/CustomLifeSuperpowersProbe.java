package net.mat0u5.lifeseries.events;

import com.mojang.authlib.GameProfile;
import net.mat0u5.lifeseries.LifeSeries;
import net.mat0u5.lifeseries.config.CustomLifeProfileConfig;
import net.mat0u5.lifeseries.seasons.season.Seasons;
import net.mat0u5.lifeseries.seasons.season.finallife.inbetween.ability.Abilities;
import net.mat0u5.lifeseries.seasons.season.finallife.inbetween.ability.AbilityManager;
import net.mat0u5.lifeseries.seasons.season.finallife.inbetween.ability.InBetweenChoice;
import net.mat0u5.lifeseries.seasons.season.finallife.inbetween.ability.InBetweenChoices;
import net.mat0u5.lifeseries.seasons.season.wildlife.wildcards.wildcard.superpowers.Superpower;
import net.mat0u5.lifeseries.seasons.season.wildlife.wildcards.wildcard.superpowers.SuperpowerCooldownService;
import net.mat0u5.lifeseries.seasons.season.wildlife.wildcards.wildcard.superpowers.SuperpowerEvents;
import net.mat0u5.lifeseries.seasons.season.wildlife.wildcards.wildcard.superpowers.Superpowers;
import net.mat0u5.lifeseries.seasons.season.wildlife.wildcards.wildcard.superpowers.SuperpowersWildcard;
import net.mat0u5.lifeseries.seasons.season.wildlife.wildcards.wildcard.superpowers.superpower.WindCharge;
import net.mat0u5.lifeseries.seasons.twist.CustomLifeProfile;
import net.mat0u5.lifeseries.seasons.twist.CustomLifeProfileStore;
import net.mat0u5.lifeseries.seasons.twist.TrialSource;
import net.mat0u5.lifeseries.seasons.twist.TwistOwnership;
import net.mat0u5.lifeseries.seasons.twist.TwistSelection;
import net.mat0u5.lifeseries.seasons.util.SeasonChanger;
import net.mat0u5.lifeseries.utils.other.TaskScheduler;
import net.mat0u5.lifeseries.utils.world.WorldTickRate;
import net.minecraft.network.Connection;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.network.protocol.game.ServerboundPlayerLoadedPacket;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ClientInformation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.CommonListenerCookie;
import net.minecraft.server.network.ServerGamePacketListenerImpl;
import net.minecraft.server.players.SleepStatus;
import net.minecraft.world.level.SimpleExplosionDamageCalculator;
import net.minecraft.world.level.storage.LevelResource;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

/** Run twice against one fresh Custom Life world: the first run plays the powers, the second checks recovery. */
final class CustomLifeSuperpowersProbe {
    private static final String ID = "superpowers";
    private static final String DILATION = "time_dilation";

    static void start(MinecraftServer server) {
        after(server, 2, () -> {
            var marker = server.getWorldPath(LevelResource.ROOT).resolve("superpowers-probe.marker");
            LifeSeries.seasonConfig.SESSION_START_COUNTDOWN.set(false);

            if (Files.exists(marker)) verifyRecovery(server, marker);
            else verifyEarned(server, marker);
        });
    }

    private static void verifyEarned(MinecraftServer server, Path marker) throws Exception {
        apply(server, false, false);
        check(LifeSeries.currentSession.sessionStart(), "session starts");
        var player = join(server, "SpEarned");

        verifyTrial(player);
        verifyRing(player);
        verifyOneEquipped(player);
        verifyEarnedCooldown(server, marker, player);
    }

    private static void verifyTrial(ServerPlayer player) {
        check(AbilityManager.grantTrial(player, Abilities.SUPERPOWER_SHADOW_PLAY, TrialSource.TRIVIA_BOT), "trial granted");
        check(holds(player, Superpowers.SHADOW_PLAY), "trial lends the power");
        AbilityManager.endTrials(player, TrialSource.TRIVIA_BOT);
        check(!SuperpowersWildcard.hasPower(player), "next trigger of the source ends the trial");
    }

    private static void verifyRing(ServerPlayer player) {
        check(offersSuperpower(player), "an In-Between ring can offer a superpower");
        AbilityManager.onChosen(player, InBetweenChoice.of(Abilities.SUPERPOWER_SHADOW_PLAY));
        check(holds(player, Superpowers.SHADOW_PLAY), "the ring grants the power");
        AbilityManager.endTrials(player, TrialSource.TRIVIA_BOT);
        check(holds(player, Superpowers.SHADOW_PLAY), "the ring grant is owned");
        AbilityManager.clearAbilities(player);
        check(!SuperpowersWildcard.hasPower(player), "clearing removes the power");
    }

    private static void verifyOneEquipped(ServerPlayer player) {
        AbilityManager.addAbility(player, Abilities.SUPERPOWER_SHADOW_PLAY, false);
        AbilityManager.addAbility(player, Abilities.SUPERPOWER_TELEPORTATION, false);
        check(AbilityManager.hasStoredAbility(player, Abilities.SUPERPOWER_TELEPORTATION), "second power is held");
        check(holds(player, Superpowers.SHADOW_PLAY), "first power stays equipped");
        check(!AbilityManager.setEquipped(player, Abilities.SUPERPOWER_TELEPORTATION, true), "only one is equipped");
        check(AbilityManager.setEquipped(player, Abilities.SUPERPOWER_SHADOW_PLAY, false), "unequip");
        check(AbilityManager.setEquipped(player, Abilities.SUPERPOWER_TELEPORTATION, true), "swap");
        check(holds(player, Superpowers.TELEPORTATION), "swapped power is assigned");
        AbilityManager.clearAbilities(player);
    }

    private static void verifyEarnedCooldown(MinecraftServer server, Path marker, ServerPlayer player) {
        AbilityManager.addAbility(player, Abilities.SUPERPOWER_SHADOW_PLAY, false);
        press(player);
        check(cooldown(player) > 0, "using the power starts its cooldown");
        check(AbilityManager.setEquipped(player, Abilities.SUPERPOWER_SHADOW_PLAY, false), "unequip on cooldown");
        check(!SuperpowersWildcard.hasPower(player), "unequipping takes the power away");
        check(AbilityManager.setEquipped(player, Abilities.SUPERPOWER_SHADOW_PLAY, true), "equip again");
        check(cooldown(player) > 0, "unequipping keeps the cooldown");

        LifeSeries.currentSeason.onPlayerDisconnect(player);
        remove(server, player);
        var rejoined = join(server, "SpEarned");
        LifeSeries.currentSeason.onPlayerJoin(rejoined);

        after(server, 5, () -> {
            check(holds(rejoined, Superpowers.SHADOW_PLAY), "rejoining hands the power back");
            check(cooldown(rejoined) > 0, "disconnecting keeps the cooldown");
            verifyTimeControl(server, marker, rejoined);
        });
    }

    private static void verifyTimeControl(MinecraftServer server, Path marker, ServerPlayer earned) throws Exception {
        apply(server, false, true);
        var first = join(server, "SpTimeOne");
        var second = join(server, "SpTimeTwo");
        AbilityManager.addAbility(first, Abilities.SUPERPOWER_TIME_CONTROL, false);
        AbilityManager.addAbility(second, Abilities.SUPERPOWER_TIME_CONTROL, false);

        after(server, 30, () -> {
            check(WorldTickRate.current() > 8, "Time Dilation baseline " + WorldTickRate.current());
            press(first);
            after(server, 30, () -> {
                check(WorldTickRate.current() == 4, "Time Control replaces the baseline " + WorldTickRate.current());
                press(second);
                check(cooldown(second) > 0, "the second use spends its cooldown");
                after(server, 50, () -> {
                    check(WorldTickRate.current() == 4, "the second use restarts the duration");
                    after(server, 60, () -> {
                        check(!WorldTickRate.hasTemporarySpeed(), "the override ends");
                        check(WorldTickRate.current() > 8 && WorldTickRate.current() < 12,
                                "Time Dilation baseline restored " + WorldTickRate.current());
                        AbilityManager.clearAbilities(first);
                        AbilityManager.clearAbilities(second);
                        remove(server, first);
                        remove(server, second);
                        verifyTwist(server, marker, earned);
                    });
                });
            });
        });
    }

    private static void verifyTwist(MinecraftServer server, Path marker, ServerPlayer earned) throws Exception {
        check(holds(earned, Superpowers.SHADOW_PLAY), "earned power before the twist");
        AbilityManager.addAbility(earned, Abilities.SUPERPOWER_TELEPORTATION, false);
        apply(server, true, true);
        var dead = join(server, "SpDead");
        LifeSeries.livesManager.setPlayerLives(dead, 0);
        var late = join(server, "SpLate");

        after(server, 30, () -> {
            check(SuperpowersWildcard.hasPower(earned), "living player gets a power");
            check(SuperpowersWildcard.hasPower(late), "late joiner gets a power");
            check(!SuperpowersWildcard.hasPower(dead), "eliminated player gets none");
            check(!Abilities.SUPERPOWER_SHADOW_PLAY.isEnabled(), "earned powers are off");
            check(!offersSuperpower(late), "rings offer no superpower");
            check(!AbilityManager.grantTrial(late, Abilities.SUPERPOWER_FLIGHT, TrialSource.TRIVIA_BOT), "no trial");
            check(AbilityManager.hasStoredAbility(earned, Abilities.SUPERPOWER_SHADOW_PLAY), "earned grant is kept");
            check(!AbilityManager.setEquipped(earned, Abilities.SUPERPOWER_TELEPORTATION, true),
                    "no second superpower is equipped while the first is off");
            verifyWindCharge(late);
            verifyTimeControlSleep(server, late);

            SuperpowersWildcard.setSuperpower(late, Superpowers.TIME_CONTROL);
            press(late);
            after(server, 30, () -> {
                check(WorldTickRate.current() == 4, "twist Time Control slows the world");
                apply(server, false, true);
                after(server, 5, () -> {
                    check(!WorldTickRate.hasTemporarySpeed(), "disabling the twist ends Time Control");
                    check(WorldTickRate.current() > 8, "disabling the twist restores the baseline");
                    check(!SuperpowersWildcard.hasPower(late), "rolled power removed");
                    check(holds(earned, Superpowers.SHADOW_PLAY), "earned power returns");
                    check(cooldown(earned) > 0, "earned cooldown survives the twist");
                    verifyRestartSetup(server, marker, earned, late);
                });
            });
        });
    }

    private static void verifyWindCharge(ServerPlayer player) {
        SuperpowersWildcard.setSuperpower(player, Superpowers.WIND_CHARGE);
        press(player);
        var calculator = new SimpleExplosionDamageCalculator(true, true, Optional.empty(), Optional.empty());
        check(calculator.getKnockbackMultiplier(player) == (float) (double) WindCharge.EXPLOSION_POWER.get(),
                "Wind Charge raises knockback");
    }

    private static void verifyTimeControlSleep(MinecraftServer server, ServerPlayer holder) {
        var players = server.getPlayerList().getPlayers();
        players.forEach(player -> player.setSleepingPos(player.blockPosition()));
        SuperpowersWildcard.setSuperpower(holder, Superpowers.SHADOW_PLAY);
        check(!new SleepStatus().areEnoughSleeping(100), "sleepers alone do not skip the empty count");
        SuperpowersWildcard.setSuperpower(holder, Superpowers.TIME_CONTROL);
        check(new SleepStatus().areEnoughSleeping(100), "a sleeping Time Control holder skips the night");
        players.forEach(ServerPlayer::clearSleepingPos);
    }

    private static void verifyRestartSetup(MinecraftServer server, Path marker, ServerPlayer earned, ServerPlayer late)
            throws Exception {
        apply(server, true, true);

        after(server, 30, () -> {
            SuperpowersWildcard.setSuperpower(late, Superpowers.SHADOW_PLAY);
            press(late);
            LifeSeries.currentSession.getTwistRuntime().reload();
            check(holds(late, Superpowers.SHADOW_PLAY), "reload keeps the assignment");
            check(cooldown(late) > 0, "reload keeps the cooldown");

            SuperpowersWildcard.setSuperpower(earned, Superpowers.INVISIBILITY);
            press(earned);
            LifeSeries.currentSession.sessionPause();
            check(!SuperpowersWildcard.hasActivatedPower(earned, Superpowers.INVISIBILITY), "pause switches powers off");
            check(holds(earned, Superpowers.INVISIBILITY), "pause keeps the assignment");
            LifeSeries.currentSession.sessionPause();

            Files.writeString(marker, "granted", StandardCharsets.UTF_8);
            System.out.println("CUSTOM_LIFE_SUPERPOWERS_STARTED");
            finish(server);
        });
    }

    private static void verifyRecovery(MinecraftServer server, Path marker) throws Exception {
        var late = join(server, "SpLate");
        var earned = join(server, "SpEarned");
        check(LifeSeries.currentSession.statusPaused(), "session is recovered paused");
        LifeSeries.currentSession.sessionPause();

        after(server, 30, () -> {
            check(holds(late, Superpowers.SHADOW_PLAY), "restart keeps the assignment");
            check(cooldown(late) > 0, "restart keeps the cooldown");
            check(holds(earned, Superpowers.INVISIBILITY), "restart keeps the other assignment");

            apply(server, false, false);
            check(!SuperpowersWildcard.hasPower(late), "rolled power removed after restart");

            after(server, 5, () -> {
                check(holds(earned, Superpowers.SHADOW_PLAY), "earned grant survives the restart");
                check(cooldown(earned) > 0, "earned cooldown survives the restart");

                verifyFinalLife(server);
                verifyWildLife(server);
                System.out.println("CUSTOM_LIFE_SUPERPOWERS_RECOVERED");
                Files.delete(marker);
                finish(server);
            });
        });
    }

    private static void verifyFinalLife(MinecraftServer server) {
        check(SeasonChanger.changeSeasonTo(Seasons.FINAL_LIFE), "switch to Final Life");
        var player = join(server, "SpFinal");
        check(!Abilities.SUPERPOWER_SHADOW_PLAY.isEnabled(), "Final Life has no superpowers");
        check(!offersSuperpower(player), "Final Life rings offer no superpower");
        AbilityManager.addAbility(player, Abilities.SUPERPOWER_SHADOW_PLAY, false);
        check(!SuperpowersWildcard.hasPower(player), "Final Life grants no superpower");
    }

    private static void verifyWildLife(MinecraftServer server) {
        check(SeasonChanger.changeSeasonTo(Seasons.WILD_LIFE), "switch to Wild Life");
        var player = join(server, "SpWild");
        check(SuperpowerEvents.acceptsKeys(), "Wild Life takes power keys outside a session");
        check(!Abilities.SUPERPOWER_SHADOW_PLAY.isEnabled(), "Wild Life has no earnable superpowers");

        SuperpowersWildcard.rollRandomSuperpowers(new ArrayList<>(java.util.List.of(player)));
        check(SuperpowersWildcard.hasPower(player), "the wildcard roll assigns a power");

        SuperpowersWildcard.setSuperpower(player, Superpowers.INVISIBILITY);
        press(player);
        LifeSeries.currentSeason.onPlayerDamage(player, player.damageSources().generic(), 1);
        check(!SuperpowersWildcard.hasActivatedPower(player, Superpowers.INVISIBILITY), "damage ends invisibility");

        SuperpowersWildcard.setSuperpower(player, Superpowers.INVISIBILITY);
        press(player);
        LifeSeries.currentSeason.onPlayerDisconnect(player);
        check(!SuperpowersWildcard.hasActivatedPower(player, Superpowers.INVISIBILITY), "disconnect ends invisibility");
        SuperpowersWildcard.resetAllSuperpowers();
    }

    private static boolean offersSuperpower(ServerPlayer player) {
        for (int attempt = 0; attempt < 20; attempt++) {
            for (int death = 1; death <= 4; death++) {
                boolean offered = InBetweenChoices
                        .getPossibleChoices(player, death)
                        .stream()
                        .anyMatch(choice -> choice.ability().ability().superpower() != null);
                if (offered) return true;
            }
        }
        return false;
    }

    private static boolean holds(ServerPlayer player, Superpowers power) {
        Superpower assigned = SuperpowersWildcard.getAssignment(player);
        return assigned != null && assigned.getSuperpower() == power;
    }

    private static long cooldown(ServerPlayer player) {
        Superpower assigned = SuperpowersWildcard.getAssignment(player);
        return assigned == null ? 0 : SuperpowerCooldownService.remaining(assigned.cooldown);
    }

    /** What the superpower key packet does. */
    private static void press(ServerPlayer player) {
        var result = SuperpowersWildcard.pressedSuperpowerKey(player);
        check(result == Superpower.KeyPressResult.ACTIVATED, "power activates: " + result);
        AbilityManager.onSuperpowerUsed(player);
    }

    private static void apply(MinecraftServer server, boolean superpowers, boolean dilation) throws Exception {
        var profiles = CustomLifeProfileConfig.profiles(server);
        var profile = profile(superpowers, dilation);
        long revision = profiles.read().map(CustomLifeProfileStore.SavedProfile::revision).orElse(0L);
        CustomLifeProfileConfig.stagedProfile(server).save(new CustomLifeProfileStore.SavedProfile(1, profile));
        server.getCommands().performPrefixedCommand(server.createCommandSourceStack(),
                "custom-life profile apply " + revision);
        check(profiles.read().orElseThrow().profile().equals(profile), "profile applied");
    }

    private static CustomLifeProfile profile(boolean superpowers, boolean dilation) {
        var selection = new HashMap<String, TwistOwnership>();
        selection.put("count_based_lives", TwistOwnership.PERSISTENT);
        selection.put("earned_abilities", TwistOwnership.PERSISTENT);
        selection.put("trivia_bot", TwistOwnership.PERSISTENT);
        selection.put(ID, superpowers ? TwistOwnership.PERSISTENT : TwistOwnership.DISABLED);
        selection.put(DILATION, dilation ? TwistOwnership.PERSISTENT : TwistOwnership.DISABLED);

        var noVisits = Map.<String, CustomLifeProfile.SettingValue>of(
                "scheduled", new CustomLifeProfile.Flag(false),
                "nighttime", new CustomLifeProfile.Flag(false));
        return new CustomLifeProfile(1, "superpowers-probe", new TwistSelection(selection),
                new CustomLifeProfile.Rotation(false, 0), Map.of("trivia_bot", noVisits));
    }

    private static ServerPlayer join(MinecraftServer server, String name) {
        var uuid = UUID.nameUUIDFromBytes(name.getBytes(StandardCharsets.UTF_8));
        var profile = new GameProfile(uuid, name);
        var player = new ServerPlayer(server, server.overworld(), profile, ClientInformation.createDefault());
        player.connection = new ServerGamePacketListenerImpl(server, new Connection(PacketFlow.SERVERBOUND), player,
                CommonListenerCookie.createInitial(profile, false));
        player.connection.handleAcceptPlayerLoad(new ServerboundPlayerLoadedPacket());
        server.getPlayerList().getPlayers().add(player);
        server.getPlayerList().getPlayersByUUID().put(player.getUUID(), player);
        LifeSeries.livesManager.setPlayerLives(player, 4);
        return player;
    }

    private static void remove(MinecraftServer server, ServerPlayer player) {
        server.getPlayerList().getPlayers().remove(player);
        server.getPlayerList().getPlayersByUUID().remove(player.getUUID());
    }

    private static void finish(MinecraftServer server) {
        for (var player : new ArrayList<>(server.getPlayerList().getPlayers())) {
            if (player.getScoreboardName().startsWith("Sp")) remove(server, player);
        }
        server.halt(false);
    }

    private static void check(boolean passed, String label) {
        if (!passed) throw new AssertionError(label);
    }

    private static void after(MinecraftServer server, int ticks, Checked task) {
        TaskScheduler.schedulePriorityTask(ticks, () -> {
            try {
                task.run();
            } catch (Throwable failure) {
                System.out.println("CUSTOM_LIFE_SUPERPOWERS_FAILED");
                failure.printStackTrace();
                finish(server);
            }
        });
    }

    private interface Checked {
        void run() throws Exception;
    }
}
