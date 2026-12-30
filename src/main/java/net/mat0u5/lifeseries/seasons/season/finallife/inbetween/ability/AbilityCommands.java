package net.mat0u5.lifeseries.seasons.season.finallife.inbetween.ability;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.StringArgumentType;
import net.mat0u5.lifeseries.LifeSeries;
import net.mat0u5.lifeseries.command.manager.CustomCommand;
import net.mat0u5.lifeseries.config.modifiable.ModifiableText;
import net.mat0u5.lifeseries.seasons.season.Seasons;
import net.mat0u5.lifeseries.seasons.season.customlife.CustomLife;
import net.mat0u5.lifeseries.seasons.season.finallife.inbetween.ability.abilities.SummonAbility;
import net.mat0u5.lifeseries.seasons.subin.SubInManager;
import net.mat0u5.lifeseries.seasons.twist.TrialSource;
import net.mat0u5.lifeseries.utils.player.PlayerUtils;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.arguments.EntityArgument;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.List;
import java.util.Locale;
import java.util.UUID;

public class AbilityCommands extends CustomCommand {
	@Override
	public boolean isAllowed() {
		return AbilityManager.usesAbilities();
	}

	@Override
	public Component getBannedText() {
		return Component.nullToEmpty("This command is only available in Final Life, or in Custom Life with Earned Abilities.");
	}

	@Override
	public List<String> getAdminCommands() {
		if (LifeSeries.isSeason(Seasons.FINAL_LIFE)) return List.of("ability", "snail textures");
		return List.of("ability");
	}

	@Override
	public List<String> getNonAdminCommands() {
		if (isCustomLife()) return List.of("ability");
		return List.of();
	}

	@Override
	public void register(CommandDispatcher<CommandSourceStack> dispatcher) {
		dispatcher.register(
				literal("ability")
						.then(literal("get")
								.requires(requireAdmin())
								.executes(context -> getAbilities(context.getSource()))
								.then(argument("player", EntityArgument.player())
										.executes(context -> getAbilities(context.getSource(), EntityArgument.getPlayer(context, "player")))
								)
						)
						.then(literal("add")
								.requires(requireAdmin())
								.then(argument("player", EntityArgument.players())
										.then(argument("ability", stringArg())
												.suggests(suggestList(AbilityCommands::getAbilityNamesSuggestion))
												.executes(context -> addAbility(context.getSource(), EntityArgument.getPlayers(context, "player"), StringArgumentType.getString(context, "ability")))
										)
								)
						)
						.then(literal("remove")
								.requires(requireAdmin())
								.then(argument("player", EntityArgument.players())
										.then(argument("ability", stringArg())
												.suggests(suggestList(AbilityCommands::getAbilityNamesSuggestion))
												.executes(context -> removeAbility(context.getSource(), EntityArgument.getPlayers(context, "player"), StringArgumentType.getString(context, "ability")))
										)
								)
						)
						.then(literal("clear")
								.requires(requireAdmin())
								.then(argument("player", EntityArgument.players())
										.executes(context -> clearAbilities(context.getSource(), EntityArgument.getPlayers(context, "player")))
								)
						)
						.then(literal("options")
								.requires(requireAdmin())
								.then(literal("summon")
										.then(literal("add")
												.then(argument("player", stringArg())
														.suggests(suggestList(() -> PlayerUtils.getAllPlayers().stream().map(ServerPlayer::getScoreboardName).toList()))
														.executes(context -> addWaitingPlayer(context.getSource(), StringArgumentType.getString(context, "player"), null))
														.then(argument("animation", stringArg())
																.suggests(suggestList(() -> Arrays.stream(SummonAbility.SummonType.values()).map(type -> type.name().toLowerCase(Locale.ROOT)).toList()))
																.executes(context -> addWaitingPlayer(context.getSource(), StringArgumentType.getString(context, "player"), StringArgumentType.getString(context, "animation")))
														)
												)
										)
										.then(literal("remove")
												.then(argument("player", stringArg())
														.suggests(suggestList(() -> SummonAbility.getAllAwaitingSummon().stream().map(SubInManager::getNameFromUUID).toList()))
														.executes(context -> removeWaitingPlayer(context.getSource(), StringArgumentType.getString(context, "player")))
												)
										)
										.then(literal("list")
												.executes(context -> listWaitingPlayers(context.getSource()))
										)
										.then(literal("clear")
												.executes(context -> clearWaitingPlayers(context.getSource()))
										)
								)
						)
						.then(literal("trial")
								.requires(requireAdminIf(this::isCustomLife))
								.then(argument("player", EntityArgument.player())
										.then(argument("source", stringArg())
												.suggests(suggestList(AbilityCommands::getTrialSourceSuggestions))
												.then(argument("ability", stringArg())
														.suggests(suggestList(AbilityCommands::getAbilityNamesSuggestion))
														.executes(context -> lendAbility(context.getSource(), EntityArgument.getPlayer(context, "player"), StringArgumentType.getString(context, "ability"), StringArgumentType.getString(context, "source")))
												)
										)
								)
						)
						.then(literal("end-trials")
								.requires(requireAdminIf(this::isCustomLife))
								.then(argument("player", EntityArgument.player())
										.then(argument("source", stringArg())
												.suggests(suggestList(AbilityCommands::getTrialSourceSuggestions))
												.executes(context -> endTrials(context.getSource(), EntityArgument.getPlayer(context, "player"), StringArgumentType.getString(context, "source")))
										)
								)
						)
						.then(literal("equip")
								.requires(requireIf(this::isCustomLife))
								.then(argument("ability", stringArg())
										.suggests(suggestList(AbilityCommands::getAbilityNamesSuggestion))
										.executes(context -> equip(context.getSource(), StringArgumentType.getString(context, "ability"), true))
								)
						)
						.then(literal("unequip")
								.requires(requireIf(this::isCustomLife))
								.then(argument("ability", stringArg())
										.suggests(suggestList(AbilityCommands::getAbilityNamesSuggestion))
										.executes(context -> equip(context.getSource(), StringArgumentType.getString(context, "ability"), false))
								)
						)
		);
	}

	private boolean isCustomLife() {
		return LifeSeries.currentSeason instanceof CustomLife;
	}

	private static List<String> getAbilityNamesSuggestion() {
		List<String> names = new ArrayList<>();
		for (Abilities ability : Abilities.values()) {
			if (ability != Abilities.EMPTY && AbilityManager.isSupported(ability)) names.add(ability.name().toLowerCase(Locale.ROOT));
		}
		return names;
	}

	@Nullable
	private static Abilities parseAbility(CommandSourceStack source, String name) {
		for (Abilities ability : Abilities.values()) {
			if (ability != Abilities.EMPTY && ability.name().equalsIgnoreCase(name)) return ability;
		}
		sendCommandFailure(source, ModifiableText.FINALLIFE_ABILITIES_COMMAND_UNKNOWN.get(name));
		return null;
	}

	public int getAbilities(CommandSourceStack source) {
		ServerPlayer self = source.getPlayer();
		if (self == null) return -1;
		return getAbilities(source, self);
	}

	public int getAbilities(CommandSourceStack source, ServerPlayer player) {
		if (checkBanned(source)) return -1;
		List<Ability> abilities = AbilityManager.getPlayerAbilities(player);
		if (abilities.isEmpty()) {
			sendCommandFeedbackQuiet(source, ModifiableText.FINALLIFE_ABILITIES_COMMAND_GET_NONE.get(player));
			return 1;
		}
		List<String> titles = new ArrayList<>();
		for (Ability ability : abilities) {
			titles.add(ability.ability().title() + (ability.ability().isEnabled() ? "" : " (disabled)"));
		}
		sendCommandFeedbackQuiet(source, ModifiableText.FINALLIFE_ABILITIES_COMMAND_GET.get(player, String.join(", ", titles)));
		return 1;
	}

	public int addAbility(CommandSourceStack source, Collection<ServerPlayer> targets, String name) {
		if (checkBanned(source)) return -1;
		Abilities ability = parseAbility(source, name);
		if (ability == null) return -1;
		if (checkUngrantable(source, ability)) return -1;

		if (targets.size() == 1) {
			ServerPlayer player = targets.iterator().next();
			if (AbilityManager.ownsAbility(player, ability)) {
				sendCommandFailure(source, ModifiableText.FINALLIFE_ABILITIES_COMMAND_ADD_ALREADY.get(player, ability.title()));
				return -1;
			}
		}

		int added = 0;
		for (ServerPlayer player : targets) {
			if (AbilityManager.ownsAbility(player, ability)) continue;
			AbilityManager.addAbility(player, ability, false);
			added++;
		}
		if (targets.size() == 1) {
			sendCommandFeedback(source, ModifiableText.FINALLIFE_ABILITIES_COMMAND_ADD_SINGLE.get(targets.iterator().next(), ability.title()));
		}
		else {
			sendCommandFeedback(source, ModifiableText.FINALLIFE_ABILITIES_COMMAND_ADD_MULTIPLE.get(added, ability.title()));
		}
		return 1;
	}

	public int removeAbility(CommandSourceStack source, Collection<ServerPlayer> targets, String name) {
		if (checkBanned(source)) return -1;
		Abilities ability = parseAbility(source, name);
		if (ability == null) return -1;
		if (targets.size() == 1) {
			ServerPlayer player = targets.iterator().next();
			if (!AbilityManager.hasStoredAbility(player, ability)) {
				sendCommandFailure(source, ModifiableText.FINALLIFE_ABILITIES_COMMAND_REMOVE_MISSING.get(player, ability.title()));
				return -1;
			}
		}

		int removed = 0;
		for (ServerPlayer player : targets) {
			if (!AbilityManager.hasStoredAbility(player, ability)) continue;
			AbilityManager.removeAbility(player, ability);
			removed++;
		}
		if (targets.size() == 1) {
			sendCommandFeedback(source, ModifiableText.FINALLIFE_ABILITIES_COMMAND_REMOVE_SINGLE.get(ability.title(), targets.iterator().next()));
		}
		else {
			sendCommandFeedback(source, ModifiableText.FINALLIFE_ABILITIES_COMMAND_REMOVE_MULTIPLE.get(ability.title(), removed));
		}
		return 1;
	}

	public int clearAbilities(CommandSourceStack source, Collection<ServerPlayer> targets) {
		if (checkBanned(source)) return -1;
		if (targets.size() == 1) {
			ServerPlayer player = targets.iterator().next();
			if (AbilityManager.getPlayerAbilities(player).isEmpty()) {
				sendCommandFailure(source, ModifiableText.FINALLIFE_ABILITIES_COMMAND_GET_NONE.get(player));
				return -1;
			}
		}

		int cleared = 0;
		for (ServerPlayer player : targets) {
			if (AbilityManager.getPlayerAbilities(player).isEmpty()) continue;
			AbilityManager.clearAbilities(player);
			cleared++;
		}
		if (targets.size() == 1) {
			sendCommandFeedback(source, ModifiableText.FINALLIFE_ABILITIES_COMMAND_CLEAR_SINGLE.get(targets.iterator().next()));
		}
		else {
			sendCommandFeedback(source, ModifiableText.FINALLIFE_ABILITIES_COMMAND_CLEAR_MULTIPLE.get(cleared));
		}
		return 1;
	}

	@Nullable
	private static UUID parsePlayer(CommandSourceStack source, String name) {
		UUID uuid = SubInManager.getUUIDFromNameOrUUID(name);
		if (uuid == null) {
			sendCommandFailure(source, ModifiableText.FINALLIFE_ABILITIES_SUMMON_UNKNOWN.get(name));
		}
		return uuid;
	}

	public int addWaitingPlayer(CommandSourceStack source, String name, @Nullable String animation) {
		if (checkBanned(source)) return -1;
		UUID uuid = parsePlayer(source, name);
		if (uuid == null) return -1;

		if (LifeSeries.currentSeason instanceof CustomLife custom && !custom.usesInBetween()) {
			sendCommandFailure(source, Component.literal("Enable The In-Between in Custom Life first"));
			return -1;
		}

		SummonAbility.SummonType forcedType = null;
		if (animation != null) {
			try {
				forcedType = SummonAbility.SummonType.valueOf(animation.toUpperCase(Locale.ROOT));
			}
			catch (Exception ignored) {
				sendCommandFailure(source, ModifiableText.FINALLIFE_ABILITIES_SUMMON_COMMAND_UNKNOWN_ANIMATION.get(animation));
				return -1;
			}
		}
		if ((SummonAbility.waitingPlayers.contains(uuid) && forcedType == null) || SummonAbility.isSummoned(SubInManager.subOrSubout(uuid))) {
			sendCommandFailure(source, ModifiableText.FINALLIFE_ABILITIES_SUMMON_COMMAND_ADD_ALREADY.get(name));
			return -1;
		}
		SummonAbility.addWaitingPlayer(uuid, forcedType);
		if (forcedType == null) {
			sendCommandFeedbackQuiet(source, ModifiableText.FINALLIFE_ABILITIES_SUMMON_COMMAND_ADD.get(name));
		}
		else {
			sendCommandFeedbackQuiet(source, ModifiableText.FINALLIFE_ABILITIES_SUMMON_COMMAND_ADD_ANIMATION.get(name, forcedType.name().toLowerCase(Locale.ROOT)));
		}
		return 1;
	}

	public int removeWaitingPlayer(CommandSourceStack source, String name) {
		if (checkBanned(source)) return -1;
		UUID uuid = parsePlayer(source, name);
		if (uuid == null) return -1;

		if (!SummonAbility.getAllAwaitingSummon().contains(uuid)) {
			sendCommandFailure(source, ModifiableText.FINALLIFE_ABILITIES_SUMMON_COMMAND_REMOVE_MISSING.get(name));
			return -1;
		}
		SummonAbility.removeWaitingPlayer(uuid);
		sendCommandFeedbackQuiet(source, ModifiableText.FINALLIFE_ABILITIES_SUMMON_COMMAND_REMOVE.get(name));
		return 1;
	}

	public int listWaitingPlayers(CommandSourceStack source) {
		if (checkBanned(source)) return -1;
		List<UUID> waitingPlayers = SummonAbility.getAllAwaitingSummon();
		if (waitingPlayers.isEmpty()) {
			sendCommandFailure(source, ModifiableText.FINALLIFE_ABILITIES_SUMMON_COMMAND_NONE.get());
			return -1;
		}

		List<String> names = waitingPlayers.stream().map(uuid -> {
			SummonAbility.SummonType forcedType = SummonAbility.forcedTypes.get(uuid);
			return SubInManager.getNameFromUUID(uuid) + (forcedType == null ? "" : " (" + forcedType.name().toLowerCase(Locale.ROOT) + ")");
		}).toList();
		sendCommandFeedbackQuiet(source, ModifiableText.FINALLIFE_ABILITIES_SUMMON_COMMAND_LIST.get(String.join(", ", names)));
		return 1;
	}

	public int clearWaitingPlayers(CommandSourceStack source) {
		if (checkBanned(source)) return -1;
		List<UUID> waitingPlayers = SummonAbility.getAllAwaitingSummon();
		if (waitingPlayers.isEmpty()) {
			sendCommandFailure(source, ModifiableText.FINALLIFE_ABILITIES_SUMMON_COMMAND_NONE.get());
			return -1;
		}

		waitingPlayers.forEach(SummonAbility::removeWaitingPlayer);
		sendCommandFeedbackQuiet(source, ModifiableText.FINALLIFE_ABILITIES_SUMMON_COMMAND_CLEAR.get());
		return 1;
	}

	private boolean checkUngrantable(CommandSourceStack source, Abilities ability) {
		if (!ability.isEnabled()) {
			sendCommandFailure(source, ModifiableText.FINALLIFE_ABILITIES_COMMAND_DISABLED.get(ability.title()));
			return true;
		}

		if (!AbilityManager.isAvailable()) {
			sendCommandFailure(source, Component.literal("Run a Custom Life session with Earned Abilities enabled first"));
			return true;
		}

		if (!AbilityManager.isSupported(ability)) {
			sendCommandFailure(source, Component.literal("The " + ability.title() + " ability is unavailable"));
			return true;
		}
		return false;
	}

	private int lendAbility(CommandSourceStack source, ServerPlayer player, String name, String sourceName) {
		if (checkBanned(source)) return -1;
		Abilities ability = parseAbility(source, name);
		TrialSource trialSource = parseTrialSource(source, sourceName);
		if (ability == null || trialSource == null) return -1;
		else if (checkUngrantable(source, ability)) return -1;

		if (!AbilityManager.grantTrial(player, ability, trialSource)) {
			sendCommandFailure(source, Component.literal("That ability is unavailable"));
			return -1;
		}
		sendCommandFeedback(source, Component.literal("Lent " + ability.title() + " to " + player.getScoreboardName()));
		return 1;
	}

	private int endTrials(CommandSourceStack source, ServerPlayer player, String sourceName) {
		if (checkBanned(source)) return -1;
		TrialSource trialSource = parseTrialSource(source, sourceName);
		if (trialSource == null) return -1;

		AbilityManager.endTrials(player, trialSource);
		sendCommandFeedback(source, Component.literal("Ended " + sourceName + " trials for " + player.getScoreboardName()));
		return 1;
	}

	private int equip(CommandSourceStack source, String name, boolean equipped) {
		ServerPlayer player = source.getPlayer();
		if (checkBanned(source) || player == null) return -1;
		Abilities ability = parseAbility(source, name);
		if (ability == null) return -1;

		if (!AbilityManager.isAvailable() || !AbilityManager.setEquipped(player, ability, equipped)) {
			sendCommandFailure(source, Component.literal("You cannot change that ability right now"));
			return -1;
		}
		sendCommandFeedbackQuiet(source, Component.literal((equipped ? "Equipped " : "Unequipped ") + ability.title()));
		return 1;
	}

	@Nullable
	private static TrialSource parseTrialSource(CommandSourceStack source, String name) {
		for (TrialSource trialSource : TrialSource.values()) {
			if (trialSource.name().equalsIgnoreCase(name)) return trialSource;
		}
		sendCommandFailure(source, Component.literal("Unknown trial source '" + name + "'"));
		return null;
	}

	private static List<String> getTrialSourceSuggestions() {
		return Arrays
				.stream(TrialSource.values())
				.map(trialSource -> trialSource.name().toLowerCase(Locale.ROOT))
				.toList();
	}
}
