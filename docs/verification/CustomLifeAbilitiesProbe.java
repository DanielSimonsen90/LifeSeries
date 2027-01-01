package net.mat0u5.lifeseries.events;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.mojang.authlib.GameProfile;
import net.mat0u5.lifeseries.LifeSeries;
import net.mat0u5.lifeseries.config.CustomLifeProfileConfig;
import net.mat0u5.lifeseries.config.modifiable.ModifiableSound;
import net.mat0u5.lifeseries.config.modifiable.ModifiableText;
import net.mat0u5.lifeseries.seasons.season.customlife.CustomLife;
import net.mat0u5.lifeseries.seasons.season.Seasons;
import net.mat0u5.lifeseries.seasons.season.finallife.inbetween.ability.Abilities;
import net.mat0u5.lifeseries.seasons.season.finallife.inbetween.ability.Ability;
import net.mat0u5.lifeseries.seasons.season.finallife.inbetween.ability.AbilityManager;
import net.mat0u5.lifeseries.seasons.season.finallife.inbetween.ability.abilities.AirJumpAbility;
import net.mat0u5.lifeseries.seasons.season.finallife.inbetween.ability.abilities.DashAbility;
import net.mat0u5.lifeseries.seasons.season.finallife.inbetween.ability.abilities.GroundPoundAbility;
import net.mat0u5.lifeseries.seasons.season.finallife.inbetween.ability.abilities.ShieldBashAbility;
import net.mat0u5.lifeseries.seasons.season.finallife.inbetween.ability.abilities.SnailProtectAbility;
import net.mat0u5.lifeseries.seasons.season.finallife.inbetween.ability.abilities.ThrowSwordsAbility;
import net.mat0u5.lifeseries.seasons.season.finallife.inbetween.ability.abilities.TridentAbility;
import net.mat0u5.lifeseries.seasons.season.finallife.inbetween.ability.abilities.weapons.ThrownWeaponManager;
import net.mat0u5.lifeseries.seasons.season.finallife.inbetween.ability.abilities.template.ChargeAbility;
import net.mat0u5.lifeseries.seasons.season.secretlife.SecretKeeper;
import net.mat0u5.lifeseries.seasons.season.secretlife.TaskManager;
import net.mat0u5.lifeseries.seasons.season.secretlife.TaskTypes;
import net.mat0u5.lifeseries.seasons.twist.CustomLifeProfile;
import net.mat0u5.lifeseries.seasons.twist.CustomLifeProfileStore;
import net.mat0u5.lifeseries.seasons.twist.TrialSource;
import net.mat0u5.lifeseries.seasons.twist.TwistOwnership;
import net.mat0u5.lifeseries.seasons.twist.TwistSelection;
import net.mat0u5.lifeseries.seasons.util.SeasonChanger;
import net.mat0u5.lifeseries.utils.other.TaskScheduler;
import net.minecraft.core.BlockPos;
import net.minecraft.network.Connection;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.network.protocol.game.ServerboundPlayerLoadedPacket;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ClientInformation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.CommonListenerCookie;
import net.minecraft.server.network.ServerGamePacketListenerImpl;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.storage.LevelResource;

import java.lang.reflect.Field;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/** Run twice against one fresh Custom Life world: the first run grants abilities, the second checks recovery. */
final class CustomLifeAbilitiesProbe {
    private static final String ID = "earned_abilities";
    private static final String SECRET_TASKS = "secret_tasks";

    static void start(MinecraftServer server) {
        after(server, 2, () -> {
            var marker = server.getWorldPath(LevelResource.ROOT).resolve("abilities-probe.marker");

            placeSecretKeeper();

            if (Files.exists(marker)) verifyRecovery(server);
            else verifyGrants(server, marker);
            removePlayers(server);
            server.halt(false);
        });
    }

    private static void placeSecretKeeper() {
        SecretKeeper.successButtonPos = new BlockPos(0, 70, 0);
        SecretKeeper.rerollButtonPos = new BlockPos(1, 70, 0);
        SecretKeeper.failButtonPos = new BlockPos(2, 70, 0);
        SecretKeeper.itemSpawnerPos = new BlockPos(3, 70, 0);
    }

    private static void verifyGrants(MinecraftServer server, Path marker) throws Exception {
        LifeSeries.seasonConfig.SESSION_START_COUNTDOWN.set(false);
        apply(server, true, 0);
        var legacy = join(server, "AbilLegacy");
        verifyLegacySave(server, legacy);
        check(!AbilityManager.isAvailable(), "abilities wait for the session");
        check(LifeSeries.currentSession.sessionStart(), "session starts");
        check(AbilityManager.getAbility(legacy, Abilities.SPEED) != null, "legacy grant is equipped");
        check(hearts(legacy) == heartsOf(Abilities.SPEED), "legacy grant is owned");
        AbilityManager.clearAbilities(legacy);

        var player = join(server, "AbilOnline");
        verifyRegistrations();
        verifyTrials(player);
        verifyRollback(player);
        verifyDisabledSource(server, player);
        verifyEquipCap(server, player);
        apply(server, true, 0);
        check(AbilityManager.grantTrial(player, Abilities.SPEED, TrialSource.TRIVIA_BOT), "trial for restart");
        verifySurvivalOrder(player, List.of(Abilities.PARRY, Abilities.SNAIL_PROTECT, Abilities.SECOND_WIND));
        verifyPause(player);
        verifySingleSpend(server);
        verifyCooldownsSaved(server);
        verifyTridentCooldownSaved(server);
        verifySnailCooldownSaved(server);
        verifyThrownWeapons(server);
        //? if <= 26.3 {
        /*verifyLethalHit(server);
        *///?}

        AbilityManager.clearAbilities(player);
        AbilityManager.addAbility(player, Abilities.HASTE, false);
        AbilityManager.addAbility(player, Abilities.DASH, false);
        check(AbilityManager.setEquipped(player, Abilities.HASTE, false), "unequip before restart");
        check(AbilityManager.grantTrial(player, Abilities.SPEED, TrialSource.TRIVIA_BOT), "kept trial");
        LifeSeries.currentSession.sessionEnd();
        check(AbilityManager.hasStoredAbility(player, Abilities.SPEED), "ended session keeps the trial");
        check(AbilityManager.getAbility(player, Abilities.DASH) == null, "ended session blocks abilities");
        Files.writeString(marker, "granted", StandardCharsets.UTF_8);
        System.out.println("CUSTOM_LIFE_ABILITIES_STARTED");
    }

    private static void verifyLegacySave(MinecraftServer server, ServerPlayer player) throws Exception {
        var file = abilitiesFile(server);
        Files.createDirectories(file.getParent());
        Files.writeString(file, "{\"version\":1,\"players\":{\"" + player.getUUID() + "\":[{\"id\":\"speed\"}]}}",
                StandardCharsets.UTF_8);
        AbilityManager.loadStoredAbilities();
        AbilityManager.onReload();
        check(AbilityManager.hasStoredAbility(player, Abilities.SPEED), "legacy save loads");
    }

    private static void verifyTrials(ServerPlayer player) {
        check(AbilityManager.grantTrial(player, Abilities.SPEED, TrialSource.TRIVIA_BOT), "trial granted");
        check(AbilityManager.getAbility(player, Abilities.SPEED) != null, "trial is usable");
        check(hearts(player) == 0, "trial costs no hearts");
        check(AbilityManager.grantTrial(player, Abilities.HASTE, TrialSource.SECRET_TASK), "second trial");
        AbilityManager.addAbility(player, Abilities.HASTE, false);
        check(hearts(player) == heartsOf(Abilities.HASTE), "owning a trial applies its hearts");

        check(AbilityManager.grantTrial(player, Abilities.SPEED, TrialSource.SECRET_TASK), "trial from both sources");
        AbilityManager.endTrials(player, TrialSource.TRIVIA_BOT);
        check(AbilityManager.hasStoredAbility(player, Abilities.SPEED), "the other source keeps the trial");
        TaskManager.chooseTasks(List.of(player), TaskTypes.EASY);
        check(!AbilityManager.hasStoredAbility(player, Abilities.SPEED), "next Secret Task ends the trial");
        check(AbilityManager.hasStoredAbility(player, Abilities.HASTE), "owned ability survives the trigger");
        AbilityManager.clearAbilities(player);
    }

    private static void verifyRegistrations() {
        var message = ModifiableText.FINALLIFE_ABILITIES_ON_COOLDOWN
                .get("Dash")
                .getString();

        check(message.contains("Dash"), "ability text registered: " + message);
        check(ModifiableSound.FINALLIFE_ABILITY_GAIN.get().isPresent(), "ability sound registered");
    }

    private static void verifyRollback(ServerPlayer player) {
        var custom = (CustomLife) LifeSeries.currentSeason;
        check(AbilityManager.grantTrial(player, Abilities.DASH, TrialSource.SECRET_TASK), "trial before a failed change");
        var rollback = custom.applyLive(profile(false, 0));
        check(!AbilityManager.hasStoredAbility(player, Abilities.DASH), "the change ends the trial");
        rollback.rollback();
        check(AbilityManager.getAbility(player, Abilities.DASH) != null, "rollback hands the trial back");
        AbilityManager.clearAbilities(player);
    }

    private static void verifyThrownWeapons(MinecraftServer server) {
        var player = join(server, "AbilThrow");
        AbilityManager.addAbility(player, Abilities.THROW_SWORDS, false);
        var sword = new ItemStack(Items.IRON_SWORD);
        player.setItemInHand(InteractionHand.MAIN_HAND, sword);

        check(ThrownWeaponManager.canThrowWeapon(player, sword), "sword is throwable");
        check(ThrownWeaponManager.getChargeTicks(sword) > 0, "throw has a charge time");
        AbilityManager.clearAbilities(player);
        check(!ThrownWeaponManager.canThrowWeapon(player, sword), "sword needs the ability");
    }

    private static void verifyTridentCooldownSaved(MinecraftServer server) throws Exception {
        var player = join(server, "AbilTrident");
        AbilityManager.addAbility(player, Abilities.TRIDENT, false);
        var inventory = player.getInventory();

        for (int slot = 0; slot < inventory.getContainerSize(); slot++) {
            var stack = inventory.getItem(slot);
            if (!stack.is(Items.TRIDENT)) continue;
            inventory.setItem(slot, ItemStack.EMPTY);
            player.setItemInHand(InteractionHand.MAIN_HAND, stack);
            break;
        }
        ((TridentAbility) AbilityManager.getAbility(player, Abilities.TRIDENT)).onTriggerSpinPacket(player);
        check(saved(server, player, Abilities.TRIDENT).has("cooldown_ticks"), "spin cooldown written at once");
    }

    private static void verifySnailCooldownSaved(MinecraftServer server) throws Exception {
        var player = join(server, "AbilSnail");
        var attacker = join(server, "AbilAttack");
        AbilityManager.addAbility(player, Abilities.SNAIL_PROTECT, false);
        var ability = AbilityManager.getAbility(player, Abilities.SNAIL_PROTECT);

        check(AbilityManager.preventDamage(player, player.damageSources().playerAttack(attacker), 4), "snail blocks");
        ((LivingEntity) field(SnailProtectAbility.class, "snailEntity").get(ability)).setHealth(0);
        ability.tick();
        check(saved(server, player, Abilities.SNAIL_PROTECT).has("cooldown_ticks"), "snail heal timer written at once");
    }

    private static void verifyTridentAndSnailRestored(MinecraftServer server) throws Exception {
        var trident = AbilityManager.getAbility(join(server, "AbilTrident"), Abilities.TRIDENT);
        var snail = AbilityManager.getAbility(join(server, "AbilSnail"), Abilities.SNAIL_PROTECT);

        check(field(TridentAbility.class, "cooldown").getInt(trident) > 0, "restart keeps the spin cooldown");
        check(field(SnailProtectAbility.class, "healTicks").getInt(snail) > 0, "restart keeps the snail heal timer");
    }

    /** Goes through the damage hook itself, which only exists on 26.3 and older. */
    private static void verifyLethalHit(MinecraftServer server) {
        var player = join(server, "AbilLethal");
        AbilityManager.addAbility(player, Abilities.SECOND_WIND, false);
        player.hurtServer(server.overworld(), player.damageSources().generic(), 1000);

        check(player.isAlive() && player.getHealth() > 0, "Second Wind stops a lethal hit");
    }

    private static void verifyDisabledSource(MinecraftServer server, ServerPlayer online) throws Exception {
        var offline = join(server, "AbilOffline");
        check(AbilityManager.grantTrial(offline, Abilities.DASH, TrialSource.SECRET_TASK), "offline player trial");
        check(AbilityManager.grantTrial(online, Abilities.SPEED, TrialSource.TRIVIA_BOT), "other source trial");
        remove(server, offline);
        apply(server, false, 0);
        check(!AbilityManager.hasStoredAbility(offline, Abilities.DASH), "disabling Secret Tasks ends offline trials");
        check(AbilityManager.hasStoredAbility(online, Abilities.SPEED), "Trivia trials are kept");
        AbilityManager.clearAbilities(online);
        apply(server, true, 0);
    }

    private static void verifyEquipCap(MinecraftServer server, ServerPlayer player) throws Exception {
        apply(server, true, 1);
        AbilityManager.addAbility(player, Abilities.HASTE, false);
        AbilityManager.addAbility(player, Abilities.DASH, false);
        check(AbilityManager.hasStoredAbility(player, Abilities.DASH), "grant over the cap is held");
        check(AbilityManager.getAbility(player, Abilities.DASH) == null, "grant over the cap is unequipped");
        check(!AbilityManager.setEquipped(player, Abilities.DASH, true), "cap refuses a second equip");
        check(AbilityManager.setEquipped(player, Abilities.HASTE, false), "unequip");
        check(hearts(player) == heartsOf(Abilities.HASTE) + heartsOf(Abilities.DASH), "unequipped keeps hearts");
        check(AbilityManager.setEquipped(player, Abilities.DASH, true), "swap");
        check(AbilityManager.getAbility(player, Abilities.DASH) != null, "swapped ability is usable");
        AbilityManager.clearAbilities(player);
    }

    private static void verifyPause(ServerPlayer player) {
        AbilityManager.addAbility(player, Abilities.HASTE, false);
        int owned = hearts(player);
        LifeSeries.currentSession.sessionPause();
        check(AbilityManager.getAbility(player, Abilities.HASTE) == null, "pause blocks owned abilities");
        check(AbilityManager.hasStoredAbility(player, Abilities.SPEED), "pause keeps trials");
        check(hearts(player) == owned, "pause keeps hearts");
        LifeSeries.currentSession.sessionPause();
        check(AbilityManager.getAbility(player, Abilities.HASTE) != null, "resume restores abilities");
    }

    private static void verifyRecovery(MinecraftServer server) throws Exception {
        LifeSeries.seasonConfig.SESSION_START_COUNTDOWN.set(false);
        var player = join(server, "AbilOnline");
        check(AbilityManager.hasStoredAbility(player, Abilities.HASTE), "restart keeps the unequipped grant");
        check(AbilityManager.hasStoredAbility(player, Abilities.SPEED), "restart keeps the trial");
        check(LifeSeries.currentSession.sessionStart(), "session restarts");
        check(AbilityManager.getAbility(player, Abilities.DASH) != null, "restart keeps equipped");
        check(AbilityManager.getAbility(player, Abilities.HASTE) == null, "restart keeps unequipped");
        AbilityManager.onReload();
        check(hearts(player) == heartsOf(Abilities.HASTE) + heartsOf(Abilities.DASH), "restart keeps ownership");
        AbilityManager.endTrials(player, TrialSource.TRIVIA_BOT);
        check(!AbilityManager.hasStoredAbility(player, Abilities.SPEED), "restored trial still ends");
        verifyCooldownsRestored(server);
        verifyTridentAndSnailRestored(server);

        check(SeasonChanger.changeSeasonTo(Seasons.FINAL_LIFE), "switch to Final Life");
        check(AbilityManager.isSupported(Abilities.SUMMON), "Final Life keeps Summon");
        verifySurvivalOrder(player, List.of(Abilities.SECOND_WIND, Abilities.SNAIL_PROTECT, Abilities.PARRY));
        verifyFinalLifeCooldowns(server);
        System.out.println("CUSTOM_LIFE_ABILITIES_RECOVERED");
    }

    private static void verifySingleSpend(MinecraftServer server) throws Exception {
        var player = join(server, "AbilSpend");
        AbilityManager.addAbility(player, Abilities.AIR_JUMP, false);
        AbilityManager.addAbility(player, Abilities.GROUND_POUND, false);
        var airJump = (AirJumpAbility) AbilityManager.getAbility(player, Abilities.AIR_JUMP);
        var pound = AbilityManager.getAbility(player, Abilities.GROUND_POUND);
        var fall = player.damageSources().fall();
        airJump.airJump(player);
        field(GroundPoundAbility.class, "performingPound").set(pound, true);

        check(AbilityManager.preventDamage(player, fall, 4), "pound landing prevents the fall");
        field(GroundPoundAbility.class, "performingPound").set(pound, false);
        check(AbilityManager.preventDamage(player, fall, 4), "air jump was not spent by the pound landing");
        check(!AbilityManager.preventDamage(player, fall, 4), "air jump is spent once");
    }

    private static void verifyCooldownsSaved(MinecraftServer server) throws Exception {
        var player = join(server, "AbilCooldown");
        AbilityManager.addAbility(player, Abilities.SECOND_WIND, false);
        AbilityManager.addAbility(player, Abilities.DASH, false);
        AbilityManager.addAbility(player, Abilities.THROW_SWORDS, false);
        AbilityManager.addAbility(player, Abilities.SHIELD_BASH, false);

        check(AbilityManager.preventHealthLoss(player, player.damageSources().generic(), 1), "Second Wind saves");
        check(saved(server, player, Abilities.SECOND_WIND).has("cooldown_ticks"), "Second Wind cooldown written at once");
        ((DashAbility) AbilityManager.getAbility(player, Abilities.DASH)).dash(player);
        check(saved(server, player, Abilities.DASH).has("charges"), "spent charge written at once");
        ((ThrowSwordsAbility) AbilityManager.getAbility(player, Abilities.THROW_SWORDS)).startCooldown(player);
        check(saved(server, player, Abilities.THROW_SWORDS).has("cooldown_ticks"), "throw cooldown written at once");

        // A fake player cannot hold a raised shield, so the bash cooldown is set directly
        var bash = AbilityManager.getAbility(player, Abilities.SHIELD_BASH);
        field(ShieldBashAbility.class, "currentCooldown").set(bash, 200);
        AbilityManager.saveCooldowns(bash);
    }

    private static void verifyCooldownsRestored(MinecraftServer server) throws Exception {
        var player = join(server, "AbilCooldown");
        var dash = AbilityManager.getAbility(player, Abilities.DASH);
        var swords = AbilityManager.getAbility(player, Abilities.THROW_SWORDS);
        var bash = AbilityManager.getAbility(player, Abilities.SHIELD_BASH);

        check(!AbilityManager.preventHealthLoss(player, player.damageSources().generic(), 1),
                "restart keeps the Second Wind cooldown");
        check(field(ChargeAbility.class, "currentCharges").getInt(dash) == ChargeAbility.MAX_CHARGES - 1,
                "restart keeps spent charges");
        check(field(ThrowSwordsAbility.class, "cooldown").getInt(swords) > 0, "restart keeps the throw cooldown");
        check(field(ShieldBashAbility.class, "currentCooldown").getInt(bash) == 200, "restart keeps the bash cooldown");
    }

    private static void verifyFinalLifeCooldowns(MinecraftServer server) throws Exception {
        var player = join(server, "AbilFinal");
        var generic = player.damageSources().generic();
        AbilityManager.addAbility(player, Abilities.SECOND_WIND, false);

        check(AbilityManager.preventHealthLoss(player, generic, 1), "Final Life Second Wind saves");
        check(!AbilityManager.preventHealthLoss(player, generic, 1), "Final Life cooldown still applies");
        AbilityManager.saveStoredAbilities();
        check(!saved(server, player, Abilities.SECOND_WIND).has("cooldown_ticks"), "Final Life saves no cooldown");
    }

    private static JsonObject saved(MinecraftServer server, ServerPlayer player, Abilities kind) throws Exception {
        var root = JsonParser
                .parseString(Files.readString(abilitiesFile(server), StandardCharsets.UTF_8))
                .getAsJsonObject();

        for (var element : root.getAsJsonObject("players").getAsJsonArray(player.getUUID().toString())) {
            var json = element.getAsJsonObject();
            if (json.get("id").getAsString().equalsIgnoreCase(kind.name())) return json;
        }
        throw new AssertionError("not saved: " + kind);
    }

    private static Path abilitiesFile(MinecraftServer server) {
        return server.getWorldPath(LevelResource.ROOT).resolve("lifeseries").resolve("finallife_abilities.json");
    }

    private static Field field(Class<?> owner, String name) throws Exception {
        var field = owner.getDeclaredField(name);
        field.setAccessible(true);
        return field;
    }

    /** Grants Second Wind, Snail Protect and Parry in that order, then compares the damage prevention order. */
    private static void verifySurvivalOrder(ServerPlayer player, List<Abilities> expected) throws Exception {
        AbilityManager.addAbility(player, Abilities.SECOND_WIND, false);
        AbilityManager.addAbility(player, Abilities.SNAIL_PROTECT, false);
        AbilityManager.addAbility(player, Abilities.PARRY, false);
        var method = AbilityManager.class.getDeclaredMethod("getSurvivalAbilities", ServerPlayer.class);
        method.setAccessible(true);
        var order = new ArrayList<Abilities>();

        for (var ability : (List<?>) method.invoke(null, player)) {
            var kind = ((Ability) ability).ability();
            if (expected.contains(kind)) order.add(kind);
        }
        check(order.equals(expected), "survival order " + order);
    }

    private static void apply(MinecraftServer server, boolean secretTasks, int equipCap) throws Exception {
        var profiles = CustomLifeProfileConfig.profiles(server);
        var profile = profile(secretTasks, equipCap);
        long revision = profiles.read().map(CustomLifeProfileStore.SavedProfile::revision).orElse(0L);
        CustomLifeProfileConfig.stagedProfile(server).save(new CustomLifeProfileStore.SavedProfile(1, profile));
        server.getCommands().performPrefixedCommand(server.createCommandSourceStack(),
                "custom-life profile apply " + revision);
        check(profiles.read().orElseThrow().profile().equals(profile), "profile applied");
    }

    private static CustomLifeProfile profile(boolean secretTasks, int equipCap) {
        var selection = new HashMap<String, TwistOwnership>();
        selection.put("count_based_lives", TwistOwnership.PERSISTENT);
        selection.put(ID, TwistOwnership.PERSISTENT);
        selection.put(SECRET_TASKS, secretTasks ? TwistOwnership.PERSISTENT : TwistOwnership.DISABLED);
        selection.put("trivia_bot", TwistOwnership.PERSISTENT);

        var noVisits = Map.<String, CustomLifeProfile.SettingValue>of(
                "scheduled", new CustomLifeProfile.Flag(false),
                "nighttime", new CustomLifeProfile.Flag(false));
        return new CustomLifeProfile(1, "abilities-probe", new TwistSelection(selection),
                new CustomLifeProfile.Rotation(false, 0),
                Map.of(
                        ID, Map.of("equip_cap", new CustomLifeProfile.WholeNumber(equipCap)),
                        "trivia_bot", noVisits));
    }

    private static int heartsOf(Abilities ability) {
        return ability.getHearts() * 2;
    }

    private static int hearts(ServerPlayer player) {
        return Math.round(player.getMaxHealth()) - LifeSeries.seasonConfig.MAX_PLAYER_HEALTH.get().intValue();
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

    private static void removePlayers(MinecraftServer server) {
        for (var player : new ArrayList<>(server.getPlayerList().getPlayers())) {
            if (player.getScoreboardName().startsWith("Abil")) remove(server, player);
        }
    }

    private static void check(boolean passed, String label) {
        if (!passed) throw new AssertionError(label);
    }

    private static void after(MinecraftServer server, int ticks, Checked task) {
        TaskScheduler.schedulePriorityTask(ticks, () -> {
            try {
                task.run();
            } catch (Throwable failure) {
                System.out.println("CUSTOM_LIFE_ABILITIES_FAILED");
                failure.printStackTrace();
                removePlayers(server);
                server.halt(false);
            }
        });
    }

    private interface Checked {
        void run() throws Exception;
    }
}
