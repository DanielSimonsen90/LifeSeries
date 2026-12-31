package net.mat0u5.lifeseries.seasons.season.finallife.inbetween.ability;

import com.google.gson.JsonObject;
import net.mat0u5.lifeseries.LifeSeries;
import net.mat0u5.lifeseries.config.modifiable.ModifiableSound;
import net.mat0u5.lifeseries.config.modifiable.ModifiableText;
import net.mat0u5.lifeseries.events.Events;
import net.mat0u5.lifeseries.network.packets.simple.SimplePackets;
import net.mat0u5.lifeseries.seasons.season.Seasons;
import net.mat0u5.lifeseries.seasons.season.customlife.CustomLife;
import net.mat0u5.lifeseries.seasons.season.finallife.inbetween.InBetweenManager;
import net.mat0u5.lifeseries.seasons.season.finallife.inbetween.ability.abilities.ParryAbility;
import net.mat0u5.lifeseries.seasons.season.finallife.inbetween.ability.abilities.SmokeScreenAbility;
import net.mat0u5.lifeseries.seasons.season.finallife.inbetween.ability.abilities.SnailProtectAbility;
import net.mat0u5.lifeseries.seasons.season.finallife.inbetween.ability.abilities.SummonAbility;
import net.mat0u5.lifeseries.seasons.season.finallife.inbetween.ability.abilities.SummonVexesAbility;
import net.mat0u5.lifeseries.seasons.season.finallife.inbetween.ability.abilities.ThrowEndCrystalsAbility;
import net.mat0u5.lifeseries.seasons.season.finallife.inbetween.ability.abilities.template.ChargeAbility;
import net.mat0u5.lifeseries.seasons.subin.SubInManager;
import net.mat0u5.lifeseries.seasons.twist.TrialSource;
import net.mat0u5.lifeseries.utils.interfaces.IPlayer;
import net.mat0u5.lifeseries.utils.other.TaskScheduler;
import net.mat0u5.lifeseries.utils.player.PlayerUtils;
import net.mat0u5.matlib.utils.player.AttributeUtils;
import net.mat0u5.matlib.utils.player.PlayerReference;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import org.jetbrains.annotations.Nullable;

import java.util.*;
import java.util.function.Consumer;
import java.util.stream.Collectors;

public class AbilityManager {
	private static final AbilityGrants grants = new AbilityGrants();
	private static final Set<Abilities> disabledAbilities = EnumSet.noneOf(Abilities.class);

	// Sub-ins use the abilities of the player they are substituting
	private static UUID getOwner(ServerPlayer player) {
		return SubInManager.subOrSubout(player.getUUID());
	}

	/** Whether this season grants abilities at all, even while they are temporarily unusable. */
	public static boolean usesAbilities() {
		if (LifeSeries.isSeason(Seasons.FINAL_LIFE)) return true;
		return LifeSeries.currentSeason instanceof CustomLife custom && custom.abilitiesBound();
	}

	/** Whether equipped abilities can act right now. */
	public static boolean isAvailable() {
		if (LifeSeries.isSeason(Seasons.FINAL_LIFE)) return true;
		return LifeSeries.currentSeason instanceof CustomLife custom && custom.abilitiesUsable();
	}

	// Summon depends on the In-Between
	public static boolean isSupported(Abilities ability) {
		if (ability != Abilities.SUMMON || LifeSeries.isSeason(Seasons.FINAL_LIFE)) return true;
		return LifeSeries.currentSeason instanceof CustomLife custom && custom.usesInBetween();
	}

	public static boolean saveStoredAbilities() {
		return AbilityStorage.save(grants.all());
	}

	// Final Life keeps cooldowns in memory only
	public static boolean persistsCooldowns() {
		return !LifeSeries.isSeason(Seasons.FINAL_LIFE);
	}

	/** Call when a cooldown is spent, so a crash cannot hand it back. */
	public static void saveCooldowns(Ability spent) {
		shareCooldown(spent);
		if (persistsCooldowns()) saveStoredAbilities();
	}

	private static void shareCooldown(Ability spent) {
		if (!(LifeSeries.currentSeason instanceof CustomLife custom)) return;
		UUID soulmate = custom.sharedCooldownPartner(spent.getPlayerUUID(), spent.ability());
		if (soulmate == null) return;
		Ability held = grants.find(SubInManager.subOrSubout(soulmate), spent.ability());
		if (held == null) return;

		JsonObject cooldown = new JsonObject();
		spent.saveCooldown(cooldown);
		held.loadCooldown(cooldown);
		if (held.getPlayer() != null && isAvailable() && isEquipped(held)) held.onStart();
	}

	public static void spendSummon(UUID owner) {
		for (Ability ability : grants.forOwner(owner)) {
			if (ability instanceof SummonAbility summonAbility) summonAbility.spend();
		}
		saveStoredAbilities();
	}

	public static void loadStoredAbilities() {
		grants.all().clear();
		grants.all().putAll(AbilityStorage.load());
		disabledAbilities.clear();
		for (Abilities ability : Abilities.values()) {
			if (!ability.isEnabled()) disabledAbilities.add(ability);
		}
		grants.all().forEach((uuid, list) -> list.forEach(ability -> {
			grants.assignTriggerSlot(uuid, ability); // Older saves have no slots
			ability.bindOwner(uuid);
			if (ability.getPlayer() != null && isAvailable() && isEquipped(ability)) ability.onStart();
		}));
		sendUpdatePacket(PlayerUtils.getAllPlayers());
	}

	public static void tick() {
		checkDisabledAbilities();
		PlayerUtils.getAllPlayers().forEach(SummonAbility::setToSpectatorIfWaitingSummon);
		PlayerUtils.getAllPlayers().forEach(AbilityManager::syncTemporaryEffects);
		for (ServerPlayer player : PlayerUtils.getAllFunctioningPlayers()) {
			getActiveAbilities(player).forEach(Ability::tick);
		}
		SnailProtectAbility.updateShoulderSnails();
		SmokeScreenAbility.tickClouds();
		ParryAbility.tickDiscombobulated();
	}

	public static void checkDisabledAbilities() {
		for (Abilities ability : Abilities.values()) {
			boolean disabled = !ability.isEnabled();
			boolean storedDisabled = disabledAbilities.contains(ability);
			if (disabled == storedDisabled) continue;

			if (disabled) {
				disabledAbilities.add(ability);
			}
			else {
				disabledAbilities.remove(ability);
			}

			for (ServerPlayer player : PlayerUtils.getAllPlayers()) {
				Ability abilityInstance = getStoredAbility(player, ability);
				if (abilityInstance == null || !abilityInstance.grant().equipped() || !isAvailable()) continue;
				if (disabled) {
					abilityInstance.onEnd();
				}
				else {
					abilityInstance.onStart();
				}
				resetPlayerMaxHealth(player);
				sendUpdatePacket(player);
			}
		}
	}

	public static void onReload() {
		grants.all().values().forEach(abilityList -> abilityList.forEach(Ability::reloadHeartsChange));
		PlayerUtils.getAllPlayers().forEach(AbilityManager::resetPlayerMaxHealth);
		sendUpdatePacket(PlayerUtils.getAllPlayers());
	}

	public static void resetAllAbilities() {
		PlayerUtils.getAllPlayers().forEach(AbilityManager::clearAbilities);
		grants.all().clear();
		SummonAbility.waitingPlayers.clear();
		saveStoredAbilities();
		sendUpdatePacket(PlayerUtils.getAllPlayers());
	}

	public static void onSessionStart() {
		grants.all().values().forEach(list -> list.forEach(ability -> {
			if (ability instanceof SummonAbility summonAbility) {
				summonAbility.onSessionStart();
			}
		}));
		saveStoredAbilities();
		Events.updatePlayerListsNextTick = true;
	}

	/** Sends every summoned player back to waiting and returns who they are, usable abilities or not. */
	public static List<UUID> releaseSummons() {
		List<UUID> summoned = grants
				.all()
				.values()
				.stream()
				.flatMap(List::stream)
				.map(ability -> ability instanceof SummonAbility summon ? summon.summonedUUID() : null)
				.filter(Objects::nonNull)
				.toList();
		onSessionStart();
		return summoned;
	}

	public static void onPlayerJoin(ServerPlayer player) {
		SummonAbility.setToSpectatorIfWaitingSummon(player);
		Events.updatePlayerListsNextTick = true;
		sendUpdatePacket(player);
		PlayerReference ref = PlayerReference.of(player);
		TaskScheduler.schedulePriorityTask(1, () -> {
			ServerPlayer joined = ref.get();
			if (joined == null) return;
			getActiveAbilities(joined).forEach(Ability::onStart);
			syncTemporaryEffects(joined);
		});
	}

	public static void onPlayerDisconnect(ServerPlayer player) {
		getActiveAbilities(player).forEach(Ability::onEnd);
	}

	public static void preSubIn(ServerPlayer player) {
		getActiveAbilities(player).forEach(Ability::onEnd);
	}

	public static void postSubIn(ServerPlayer player) {
		resetPlayerMaxHealth(player);
		getActiveAbilities(player).forEach(Ability::onStart);
		sendUpdatePacket(PlayerUtils.getAllPlayers());
		Events.updatePlayerListsNextTick = true;
	}

	public static float modifyDamage(ServerPlayer player, DamageSource source, float amount) {
		for (Ability ability : getActiveAbilities(player)) {
			amount = ability.modifyDamage(source, amount);
		}
		return amount;
	}

	public static boolean ignoresArmor(DamageSource source) {
		return SnailProtectAbility.ignoresArmor(source) || SummonVexesAbility.ignoresArmor(source);
	}

	public static float capDamageAfterArmor(DamageSource source, float amount) {
		float cap1 = ThrowEndCrystalsAbility.capCrystalDamage(source, amount);
		float cap2 = ParryAbility.capCounterDamage(source, cap1);
		return cap2;
	}

	public static boolean preventDamage(ServerPlayer player, DamageSource source, float amount) {
		for (Ability ability : getSurvivalAbilities(player)) {
			if (ability.preventDamage(source, amount)) return true;
		}
		return false;
	}

	// This runs after all the damage calculation, when we know at what health the player will end up at.
	public static boolean preventHealthLoss(ServerPlayer player, DamageSource source, float newHealth) {
		for (Ability ability : getSurvivalAbilities(player)) {
			if (ability.preventHealthLoss(source, newHealth)) return true;
		}
		return false;
	}

	// Final Life keeps the order the abilities were granted in
	private static List<Ability> getSurvivalAbilities(ServerPlayer player) {
		List<Ability> active = getActiveAbilities(player);
		if (LifeSeries.isSeason(Seasons.FINAL_LIFE)) return active;
		return SurvivalPriority.sort(active);
	}

	public static void onPlayerDamage(ServerPlayer player, DamageSource source, float amount) {
		getActiveAbilities(player).forEach(ability -> ability.onDamaged(source, amount));
		if (source.getEntity() instanceof ServerPlayer attacker && attacker != player) {
			onAttackEntity(attacker, player);
		}
	}

	public static void onAttackEntity(ServerPlayer player, Entity target) {
		getActiveAbilities(player).forEach(ability -> ability.onAttack(target));
	}

	public static void onChosen(ServerPlayer player, InBetweenChoice choice) {
		if (choice.isEmpty()) return;
		Ability abilityInstance = choice.ability();
		addAbility(player, abilityInstance, true);
	}

	public static void addAbility(ServerPlayer player, Abilities ability, boolean delayedMessage) {
		addAbility(player, ability.createAbility(), delayedMessage);
	}

	public static void addAbility(ServerPlayer player, Ability abilityInstance, boolean delayedMessage) {
		if (!abilityInstance.ability().isEnabled() || !isSupported(abilityInstance.ability())) return;
		Ability held = getStoredAbility(player, abilityInstance.ability());

		if (held != null) {
			if (!held.grant().owned() && abilityInstance.grant().owned()) ownTrial(player, held);
			return;
		}
		if (!hasRoomFor(player, abilityInstance.ability())) abilityInstance.grant().equip(false);
		abilityInstance.reloadHeartsChange();

		UUID owner = getOwner(player);
		grants.add(owner, abilityInstance);
		saveStoredAbilities();
		resetPlayerMaxHealth(player);
		player.heal(abilityInstance.getHeartsChange()*2);
		abilityInstance.bindOwner(owner);
		if (isAvailable() && abilityInstance.grant().equipped()) abilityInstance.onStart();
		sendUpdatePacket(player);

		Abilities ability = abilityInstance.ability();
		TrialSource lentBy = abilityInstance.grant().owned()
				? null
				: abilityInstance.grant().trials().stream().findFirst().orElse(null);

		if (delayedMessage) {
			PlayerReference ref = PlayerReference.of(player);
			TaskScheduler.schedulePriorityTask(100, () -> {
				ServerPlayer target = ref.get();
				if (target != null) addAbilityMessage(target, ability, lentBy);
			});
		}
		else {
			addAbilityMessage(player, ability, lentBy);
		}
	}

	private static void ownTrial(ServerPlayer player, Ability held) {
		held.grant().own();
		held.reloadHeartsChange();
		saveStoredAbilities();
		resetPlayerMaxHealth(player);
		player.heal(held.getHeartsChange()*2);
		sendUpdatePacket(player);
	}

	/** Lends an ability until the player's next trigger of the same source. Trials cost no hearts. */
	public static boolean grantTrial(ServerPlayer player, Abilities ability, TrialSource source) {
		if (!ability.isEnabled() || !isSupported(ability)) return false;
		Ability held = getStoredAbility(player, ability);

		if (held == null) {
			Ability trial = ability.createAbility();
			trial.grant().trialOnly(source);
			addAbility(player, trial, false);
			return true;
		}
		held.grant().addTrial(source);
		saveStoredAbilities();
		return true;
	}

	/** Rolls the chance for a trial of a random ability the player does not already hold. */
	public static void rollTrial(ServerPlayer player, TrialSource source, int percent) {
		if (player.getRandom().nextInt(100) >= percent) return;
		List<Abilities> available = Arrays
				.stream(Abilities.values())
				.filter(ability -> ability != Abilities.EMPTY && ability != Abilities.SUMMON)
				.filter(ability -> ability.isEnabled() && ability.isUsableBy(player) && getStoredAbility(player, ability) == null)
				.toList();
		if (available.isEmpty()) return;
		grantTrial(player, available.get(player.getRandom().nextInt(available.size())), source);
	}

	public static void endTrials(ServerPlayer player, TrialSource source) {
		endTrials(getOwner(player), source);
	}

	/**
	 * Ends every trial whose source is no longer enabled, including those of offline players.
	 * Returns an action that hands the ended trials back, for a profile change that fails afterwards.
	 */
	public static Runnable retainTrialSources(Set<TrialSource> retained) {
		List<Runnable> restores = new ArrayList<>();
		for (UUID owner : List.copyOf(grants.all().keySet())) {
			for (TrialSource source : TrialSource.values()) {
				if (!retained.contains(source)) restores.add(endTrials(owner, source));
			}
		}
		return () -> restores.forEach(Runnable::run);
	}

	private static Runnable endTrials(UUID owner, TrialSource source) {
		List<Ability> ended = new ArrayList<>();
		for (Ability ability : List.copyOf(grants.forOwner(owner))) {
			if (!ability.grant().endTrial(source)) continue;
			ended.add(ability);

			if (ability.grant().held()) continue;
			if (ability.getPlayer() != null && isAvailable() && isEquipped(ability)) ability.onEnd();
			grants.remove(owner, ability);
		}
		if (ended.isEmpty()) return () -> {};

		saveAndRefresh(owner);
		return () -> restoreTrials(owner, source, ended);
	}

	private static void restoreTrials(UUID owner, TrialSource source, List<Ability> ended) {
		for (Ability ability : ended) {
			boolean dropped = !ability.grant().held();
			ability.grant().addTrial(source);

			if (!dropped) continue;
			grants.add(owner, ability);
			if (ability.getPlayer() != null && isAvailable() && isEquipped(ability)) ability.onStart();
		}
		saveAndRefresh(owner);
	}

	private static void saveAndRefresh(UUID owner) {
		saveStoredAbilities();
		ServerPlayer player = PlayerUtils.getPlayer(SubInManager.subOrSubout(owner));
		if (player == null) return;
		resetPlayerMaxHealth(player);
		sendUpdatePacket(player);
	}

	/** Returns false when the ability is not held or the equip cap leaves no room. */
	public static boolean setEquipped(ServerPlayer player, Abilities kind, boolean equipped) {
		Ability ability = getStoredAbility(player, kind);
		if (ability == null || !isSupported(kind)) return false;
		else if (ability.grant().equipped() == equipped) return true;
		else if (equipped && !hasRoomFor(player, kind)) return false;

		boolean wasEquipped = isEquipped(ability);
		ability.grant().equip(equipped);
		if (equipped) grants.assignTriggerSlot(getOwner(player), ability);

		if (isAvailable()) {
			if (isEquipped(ability)) ability.onStart();
			else if (wasEquipped) ability.onEnd();
		}
		if (!equipped) ability.setTriggerSlot(-1);
		saveStoredAbilities();
		sendUpdatePacket(player);
		return true;
	}

	// One superpower at a time, counting disabled ones since they act again once re-enabled
	private static boolean hasRoomFor(ServerPlayer player, Abilities ability) {
		if (equipCapReached(player)) return false;
		else if (ability.superpower() == null) return true;
		return grants
				.forOwner(getOwner(player))
				.stream()
				.noneMatch(held -> held.grant().equipped() && held.ability().superpower() != null);
	}

	/** Saves and shares the cooldown of the earned superpower the player just used. */
	public static void onSuperpowerUsed(ServerPlayer player) {
		getActiveAbilities(player)
				.stream()
				.filter(ability -> ability.ability().superpower() != null)
				.forEach(AbilityManager::saveCooldowns);
	}

	public static boolean equipCapReached(ServerPlayer player) {
		if (!(LifeSeries.currentSeason instanceof CustomLife custom)) return false;
		int cap = custom.abilityEquipCap();
		return cap > 0 && getEquippedAbilities(getOwner(player)).size() >= cap;
	}

	public static void startEquippedAbilities() {
		forEachOnlineEquipped(Ability::onStart);
	}

	public static void endEquippedAbilities() {
		forEachOnlineEquipped(Ability::onEnd);
	}

	private static void forEachOnlineEquipped(Consumer<Ability> action) {
		for (ServerPlayer player : PlayerUtils.getAllPlayers()) {
			getEquippedAbilities(getOwner(player)).forEach(action);
		}
	}

	public static void refreshPlayers() {
		PlayerUtils.getAllPlayers().forEach(AbilityManager::resetPlayerMaxHealth);
		PlayerUtils.getAllPlayers().forEach(AbilityManager::syncTemporaryEffects);
		sendUpdatePacket(PlayerUtils.getAllPlayers());
		Events.updatePlayerListsNextTick = true;
	}

	public static void clearAbilities(ServerPlayer player) {
		boolean hadAbilities = !getPlayerAbilities(player).isEmpty();
		getActiveAbilities(player).forEach(Ability::onEnd);
		grants.clear(getOwner(player));
		saveStoredAbilities();
		resetPlayerMaxHealth(player);
		sendUpdatePacket(player);
		if (hadAbilities) removeAbilityMessage(player);
	}

	public static void removeAbility(ServerPlayer player, Abilities ability) {
		Ability abilityInstance = getStoredAbility(player, ability);
		if (abilityInstance == null) return; // Does not have this ability
		if (ability.isEnabled()) abilityInstance.onEnd();
		grants.remove(getOwner(player), abilityInstance);
		saveStoredAbilities();
		resetPlayerMaxHealth(player);
		sendUpdatePacket(player);
		removeAbilityMessage(player);
	}

	private static void syncTemporaryEffects(ServerPlayer player) {
		Set<Abilities> lent = getActiveAbilities(player)
				.stream()
				.filter(ability -> !ability.grant().owned())
				.map(Ability::ability)
				.collect(Collectors.toSet());
		TemporaryAbilityEffects.sync(player, lent);
	}

	private static void addAbilityMessage(ServerPlayer player, Abilities ability, @Nullable TrialSource lentBy) {
		String message = lentBy == null ? ability.name() : ability.name() + ";" + lentBy.name();
		SimplePackets.ABILITY_GAIN_MESSAGE.sendToClient(message, player);
		ModifiableSound.FINALLIFE_ABILITY_GAIN.play(player);
	}

	private static void removeAbilityMessage(ServerPlayer player) {
		ModifiableSound.FINALLIFE_ABILITY_LOSE.play(player);
	}

	public static int ownedAbilityCount(ServerPlayer player) {
		return (int) getPlayerAbilities(player)
				.stream()
				.filter(ability -> ability.grant().owned())
				.count();
	}

	// Includes disabled abilities
	public static List<Ability> getPlayerAbilities(ServerPlayer player) {
		return grants.forOwner(getOwner(player));
	}

	public static List<Ability> getActiveAbilities(ServerPlayer player) {
		return getActiveAbilities(getOwner(player));
	}

	private static List<Ability> getActiveAbilities(UUID owner) {
		return isAvailable() ? getEquippedAbilities(owner) : List.of();
	}

	private static List<Ability> getEquippedAbilities(UUID owner) {
		return grants
				.forOwner(owner)
				.stream()
				.filter(AbilityManager::isEquipped)
				.toList();
	}

	private static boolean isEquipped(Ability ability) {
		return ability.grant().equipped() && ability.ability().isEnabled() && isSupported(ability.ability());
	}

	public static boolean hasAbility(ServerPlayer player, Abilities ability) {
		Ability abilityInstance = getAbility(player, ability);
		return abilityInstance != null;
	}

	// Only returns if the ability is enabled
	public static Ability getAbility(ServerPlayer player, Abilities ability) {
		if (!ability.isEnabled() || !isAvailable()) return null;
		Ability stored = getStoredAbility(player, ability);
		return stored != null && isEquipped(stored) ? stored : null;
	}

	/** Whether the player keeps this ability, which a trial alone does not count as. */
	public static boolean ownsAbility(ServerPlayer player, Abilities ability) {
		Ability stored = getStoredAbility(player, ability);
		return stored != null && stored.grant().owned();
	}

	public static boolean hasStoredAbility(ServerPlayer player, Abilities ability) {
		return getStoredAbility(player, ability) != null;
	}

	private static Ability getStoredAbility(ServerPlayer player, Abilities ability) {
		return grants.find(getOwner(player), ability);
	}

	public static List<SummonAbility> getSummonAbilities() {
		List<SummonAbility> result = new ArrayList<>();
		for (UUID owner : grants.all().keySet()) {
			for (Ability ability : getActiveAbilities(owner)) {
				if (ability instanceof SummonAbility summonAbility) result.add(summonAbility);
			}
		}
		return result;
	}

	// Gets the summon ability, uuid can be both the summoner and summoned player.
	@Nullable
	public static SummonAbility getSummonAbility(UUID uuid) {
		for (UUID owner : grants.all().keySet()) {
			for (Ability ability : getActiveAbilities(owner)) {
				if (!(ability instanceof SummonAbility summonAbility)) continue;
				if (summonAbility.getSoulmateUUID() == null) continue;
				if (summonAbility.getPlayerUUID().equals(uuid) || summonAbility.getSoulmateUUID().equals(uuid)) {
					return summonAbility;
				}
			}
		}
		return null;
	}

	public static SummonAbility.SummonType pickSummonType() {
		List<SummonAbility.SummonType> types = Arrays.asList(SummonAbility.SummonType.values());
		Collections.shuffle(types);

		SummonAbility.SummonType leastUsed = null;
		int leastUses = 0;
		for (SummonAbility.SummonType type : types) {
			int uses = countSummonType(type);
			if (leastUsed == null || uses < leastUses) {
				leastUsed = type;
				leastUses = uses;
			}
		}
		return leastUsed;
	}

	private static int countSummonType(SummonAbility.SummonType type) {
		int count = 0;
		for (List<Ability> list : grants.all().values()) {
			for (Ability ability : list) {
				if (ability instanceof SummonAbility summonAbility && summonAbility.getType() == type) {
					count++;
				}
			}
		}
		return count;
	}

	public static void resetPlayerMaxHealth(ServerPlayer player) {
		UUID healthOwner = SubInManager.subOrSubout(SummonAbility.getUUIDOrSummonerUUID(player.getUUID()));
		double health = LifeSeries.seasonConfig.MAX_PLAYER_HEALTH.get();
		// Hearts follow ownership, so they stay applied while unequipped or paused
		if (usesAbilities()) {
			for (Ability ability : grants.forOwner(healthOwner)) {
				if (ability.ability().isEnabled() && isSupported(ability.ability())) health += ability.getHeartsChange()*2;
			}
		}
		AttributeUtils.MAX_HEALTH.of(player).set(health);
		ServerPlayer soulmate = SummonAbility.getSoulmate(player.getUUID());
		if (soulmate != null) {
			AttributeUtils.MAX_HEALTH.of(soulmate).set(health);
		}
	}

	public static void sendUpdatePacket(ServerPlayer player) {
		sendUpdatePacket(List.of(player));
	}

	public static void sendUpdatePacket(List<ServerPlayer> players) {
		if (!usesAbilities()) {
			SimplePackets.ACTIVE_ABILITIES.sendToClient(List.of(), players);
			SimplePackets.SHOULDER_SNAILS_INFO.sendToClient(List.of(), players);
			return;
		}
		SnailProtectAbility.sendShoulderSnailPackets(players);
		for (ServerPlayer player : players) {
			List<String> abilities = new ArrayList<>();
			for (Ability ability : getActiveAbilities(player)) {
				String extraInfo = "";
				if (ability instanceof SummonAbility summonAbility) {
					extraInfo = summonAbility.getInfoForPacket();
				}
				abilities.add(ability.ability().name() + ";" + ability.getHeartsChange() + ";" + ability.getTriggerSlot() + ";" + extraInfo);
			}
			SimplePackets.ACTIVE_ABILITIES.sendToClient(abilities, player);
		}
	}

	public static void onTriggerAbilityPacket(ServerPlayer player, int slot) {
		if (InBetweenManager.isInInBetween(player)) return;
		for (Ability ability : getActiveAbilities(player)) {
			if (!ability.hasKeyTrigger() || ability.getTriggerSlot() != slot) continue;
			if (ability instanceof ChargeAbility chargeAbility && chargeAbility.isOnCooldown()) {
				chargeAbility.sendChargesPacket(player);
				((IPlayer) player).ls$message(ModifiableText.FINALLIFE_ABILITIES_ON_COOLDOWN.get(ability.ability().title()), true);
				return;
			}
			ability.trigger(player);
			return;
		}
	}
}
