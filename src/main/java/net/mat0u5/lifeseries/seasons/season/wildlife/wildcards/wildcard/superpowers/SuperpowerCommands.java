package net.mat0u5.lifeseries.seasons.season.wildlife.wildcards.wildcard.superpowers;

import net.mat0u5.lifeseries.LifeSeries;
import net.mat0u5.lifeseries.seasons.twist.TwistIds;
import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.StringArgumentType;
import net.mat0u5.lifeseries.command.manager.CustomCommand;
import net.mat0u5.lifeseries.seasons.season.wildlife.wildcards.wildcard.superpowers.superpower.DungeonMaster;
import net.mat0u5.lifeseries.seasons.season.wildlife.wildcards.wildcard.superpowers.superpower.Egguh;
import net.mat0u5.lifeseries.seasons.season.wildlife.wildcards.wildcard.superpowers.superpower.LifeLink;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;

import java.util.List;
import java.util.function.ToIntFunction;

//? if <= 26.3 {
/*import net.minecraft.commands.SharedSuggestionProvider;
*///?} else {
import net.minecraft.commands.suggestions.SuggestionContext;
//?}

/** The commands players use for their superpowers, available wherever superpowers are handed out. */
public class SuperpowerCommands extends CustomCommand {
    @Override
    public boolean isAllowed() {
        return LifeSeries.currentSeason.hasTwist(TwistIds.SUPERPOWERS);
    }

    @Override
    public Component getBannedText() {
        return Component.nullToEmpty("This command requires the superpowers twist.");
    }

    @Override
    public List<String> getNonAdminCommands() {
        return List.of("superpower");
    }

    private List<String> dungeonSuggestions(CommandSourceStack source) {
        DungeonMaster dungeonMaster = getDungeonMaster(source);
        return dungeonMaster == null ? List.of() : dungeonMaster.commandSuggestions();
    }

    private DungeonMaster getDungeonMaster(CommandSourceStack source) {
        ServerPlayer player = source.getPlayer();
        if (!isAllowed() || player == null) return null;
        return SuperpowersWildcard.getAssignedSuperpowerInstance(player) instanceof DungeonMaster dungeonMaster ? dungeonMaster : null;
    }

    private int asDungeonMaster(CommandSourceStack source, ToIntFunction<DungeonMaster> action) {
        if (checkBanned(source)) return 0;

        DungeonMaster dungeonMaster = getDungeonMaster(source);
        if (dungeonMaster != null) return action.applyAsInt(dungeonMaster);

        sendCommandFailure(source, Component.literal("Only a Dungeon Master can use this command."));
        return 0;
    }

    private int asPlayer(CommandSourceStack source, ToIntFunction<ServerPlayer> action) {
        if (checkBanned(source)) return 0;

        ServerPlayer player = source.getPlayer();
        if (player != null) return action.applyAsInt(player);

        sendCommandFailure(source, Component.literal("Only a player can use this command."));
        return 0;
    }

    private int reunite(ServerPlayer player, String token) {
        if (LifeLink.tryReunion(player, token)) return 1;

        player.sendSystemMessage(Component.literal("This reunion invitation is no longer available."));
        return 0;
    }

    private int destroyLastHeartBook(ServerPlayer player) {
        boolean isRemoved = SuperpowersWildcard.getAssignedSuperpowerInstance(player) instanceof LifeLink link
                && link.destroyLastHeartBook(player);

        player.sendSystemMessage(Component.literal(isRemoved ? "Your guide has been destroyed." : "Your guide was not found in your inventory."));
        return isRemoved ? 1 : 0;
    }

    @Override
    public void register(CommandDispatcher<CommandSourceStack> dispatcher) {
        dispatcher.register(literal("dungeon")
                .requires(requireIf(this::isAllowed))
                .then(literal("list")
                        .executes(context -> asDungeonMaster(context.getSource(), DungeonMaster::commandList)))
                .then(literal("dismiss")
                        .executes(context -> asDungeonMaster(context.getSource(), DungeonMaster::commandDismiss)))
                .then(literal("summon")
                        .then(argument("mob", stringArg())
                                //? if <= 26.3 {
                                /*.suggests((context, builder) -> SharedSuggestionProvider.suggest(
                                        dungeonSuggestions(context.getSource()), builder))
                                *///?} else {
                                .suggests(net.minecraft.commands.suggestions.SuggestionProviders.serverOnly((server, context, builder) -> {
                                    if (context.getSource().entity() instanceof ServerPlayer player
                                            && SuperpowersWildcard.getAssignedSuperpowerInstance(player) instanceof DungeonMaster dungeonMaster) {
                                        return SuggestionContext.suggest(dungeonMaster.commandSuggestions(), builder);
                                    }
                                    return builder.buildFuture();
                                }))
                                //?}
                                .executes(context -> asDungeonMaster(
                                        context.getSource(),
                                        dungeonMaster -> dungeonMaster.commandSummon(StringArgumentType.getString(context, "mob")))))));
        dispatcher.register(literal("egguh")
                .requires(requireIf(this::isAllowed))
                .then(literal("approve")
                        .then(argument("request", stringArg())
                                .executes(context -> asPlayer(
                                        context.getSource(),
                                        player -> Egguh.respondToRequest(player, StringArgumentType.getString(context, "request"), true)))))
                .then(literal("deny")
                        .then(argument("request", stringArg())
                                .executes(context -> asPlayer(
                                        context.getSource(),
                                        player -> Egguh.respondToRequest(player, StringArgumentType.getString(context, "request"), false))))));
        dispatcher.register(literal("superpower")
                .then(literal("reunion")
                        .requires(requireIf(this::isAllowed))
                        .then(argument("token", stringArg())
                                .executes(context -> asPlayer(
                                        context.getSource(),
                                        player -> reunite(player, StringArgumentType.getString(context, "token"))))))
                .then(literal("lastheart")
                        .requires(requireIf(this::isAllowed))
                        .executes(context -> asPlayer(context.getSource(), SuperpowerGuides::claimLastHeart))
                        .then(literal("destroy")
                                .executes(context -> asPlayer(context.getSource(), this::destroyLastHeartBook))))
                .then(literal("guide")
                        .requires(requireIf(this::isAllowed))
                        .executes(context -> asPlayer(context.getSource(), SuperpowerGuides::claim))));
    }
}
