package net.mat0u5.lifeseries.seasons.season.finallife.inbetween;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import net.mat0u5.lifeseries.LifeSeries;
import net.mat0u5.lifeseries.command.manager.CustomCommand;
import net.mat0u5.lifeseries.config.modifiable.ModifiableText;
import net.mat0u5.lifeseries.seasons.season.Seasons;
import net.mat0u5.lifeseries.seasons.season.customlife.CustomLife;
import net.mat0u5.matlib.utils.other.TextUtils;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.arguments.EntityArgument;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;

public class InBetweenCommands extends CustomCommand {
	@Override
	public boolean isAllowed() {
		return isFinalLife() || (LifeSeries.currentSeason instanceof CustomLife custom && custom.usesInBetween());
	}

	@Override
	public Component getBannedText() {
		return Component.nullToEmpty("This command is only available in Final Life, or in Custom Life with The In-Between.");
	}

	@Override
	public List<String> getAdminCommands() {
		return List.of("inbetween");
	}

	@Override
	public void register(CommandDispatcher<CommandSourceStack> dispatcher) {
		dispatcher.register(
				literal("inbetween")
						.requires(requireAdmin())
						.then(literal("enter")
								.requires(requireIf(this::isFinalLife))
								.executes(context -> enterInBetween(context.getSource()))
								.then(argument("player", EntityArgument.players())
										.executes(context -> enterInBetween(context.getSource(), EntityArgument.getPlayers(context, "player")))
								)
						)
						.then(literal("exit")
								.executes(context -> exitInBetween(context.getSource()))
								.then(argument("player", EntityArgument.players())
										.executes(context -> exitInBetween(context.getSource(), EntityArgument.getPlayers(context, "player")))
								)
						)
						.then(literal("deaths")
								.requires(requireIf(this::isFinalLife))
								.executes(context -> getDeaths(context.getSource()))
								.then(literal("get")
										.executes(context -> getDeaths(context.getSource()))
										.then(argument("player", EntityArgument.player())
												.executes(context -> getDeaths(context.getSource(), EntityArgument.getPlayer(context, "player")))
										)
								)
								.then(literal("set")
										.then(argument("player", EntityArgument.player())
												.then(argument("amount", integerArg(0))
														.executes(context -> setDeaths(context.getSource(), EntityArgument.getPlayer(context, "player"), IntegerArgumentType.getInteger(context, "amount")))
												)
										)
								)
						)
						.then(literal("cancel-trivia")
								.requires(requireIf(this::isCustomLife))
								.then(argument("player", EntityArgument.player())
										.executes(context -> cancelTrivia(context.getSource(), EntityArgument.getPlayer(context, "player")))
								)
						)
		);
	}

	private boolean isFinalLife() {
		return LifeSeries.isSeason(Seasons.FINAL_LIFE);
	}

	private boolean isCustomLife() {
		return LifeSeries.currentSeason instanceof CustomLife;
	}

	public int enterInBetween(CommandSourceStack source) {
		List<ServerPlayer> players = new ArrayList<>();
		ServerPlayer self = source.getPlayer();
		if (self != null) players.add(self);
		return enterInBetween(source, players);
	}

	public int exitInBetween(CommandSourceStack source) {
		List<ServerPlayer> players = new ArrayList<>();
		ServerPlayer self = source.getPlayer();
		if (self != null) players.add(self);
		return exitInBetween(source, players);
	}

	public int enterInBetween(CommandSourceStack source, Collection<ServerPlayer> targets) {
		if (checkBanned(source)) return -1;
		int entered = 0;
		for (ServerPlayer player : targets) {
			if (InBetweenManager.enterInBetween(player)) entered++;
		}
		sendCommandFeedback(source, ModifiableText.FINALLIFE_INBETWEEN_COMMAND_ENTER.get(entered, TextUtils.pluralize("player", entered)));
		return entered;
	}

	public int exitInBetween(CommandSourceStack source, Collection<ServerPlayer> targets) {
		if (checkBanned(source)) return -1;
		int exited = 0;
		for (ServerPlayer player : targets) {
			if (release(player)) exited++;
		}
		sendCommandFeedback(source, ModifiableText.FINALLIFE_INBETWEEN_COMMAND_EXIT.get(exited, TextUtils.pluralize("player", exited)));
		return exited;
	}

	public int getDeaths(CommandSourceStack source) {
		ServerPlayer self = source.getPlayer();
		if (self == null) return -1;
		return getDeaths(source, self);
	}

	public int getDeaths(CommandSourceStack source, ServerPlayer player) {
		if (checkBanned(source)) return -1;
		int deaths = InBetweenManager.getDeaths(player);
		sendCommandFeedbackQuiet(source, ModifiableText.FINALLIFE_INBETWEEN_COMMAND_DEATHS_GET.get(player, deaths, TextUtils.pluralize("death", deaths)));
		return deaths;
	}

	public int setDeaths(CommandSourceStack source, ServerPlayer player, int amount) {
		if (checkBanned(source)) return -1;
		InBetweenManager.setDeaths(player, amount);
		sendCommandFeedback(source, ModifiableText.FINALLIFE_INBETWEEN_COMMAND_DEATHS_SET.get(player, amount));
		return 1;
	}

	private boolean release(ServerPlayer player) {
		if (LifeSeries.currentSeason instanceof CustomLife custom) {
			if (!custom.hasVisit(player)) return false;
			custom.cancelVisit(player);
			return true;
		}

		if (!InBetweenManager.isInInBetween(player) && !InBetweenManager.hasInBetweenInstance(player)) return false;
		InBetweenManager.exitInBetween(player, null);
		return true;
	}

	private int cancelTrivia(CommandSourceStack source, ServerPlayer player) {
		if (checkBanned(source) || !(LifeSeries.currentSeason instanceof CustomLife custom)) return -1;
		try {
			custom.cancelVisitTrivia(player);
		} catch (IllegalStateException failure) {
			sendCommandFailure(source, Component.literal(failure.getMessage()));
			return -1;
		}
		sendCommandFeedback(source, Component.literal("Cancelled the Trivia Bot for " + player.getScoreboardName()));
		return 1;
	}
}
