package net.mat0u5.lifeseries.seasons.season.nicelife;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.StringArgumentType;
import net.mat0u5.lifeseries.LifeSeries;
import net.mat0u5.lifeseries.command.manager.CustomCommand;
import net.mat0u5.lifeseries.config.modifiable.ModifiableText;
import net.mat0u5.lifeseries.seasons.season.Seasons;
import net.mat0u5.lifeseries.seasons.season.customlife.CustomLife;
import net.mat0u5.lifeseries.utils.interfaces.IPlayer;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.arguments.EntityArgument;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;

import java.util.List;
import java.util.Optional;

public class VoteCommands extends CustomCommand {
    @Override
    public boolean isAllowed() {
        return isNiceLife() || (LifeSeries.currentSeason instanceof CustomLife custom && custom.votingActive());
    }

    @Override
    public Component getBannedText() {
        return Component.nullToEmpty("This command is only available in Nice Life, or in Custom Life with Nice/Naughty voting.");
    }

    @Override
    public List<String> getAdminCommands() {
        return List.of("vote");
    }

    @Override
    public List<String> getNonAdminCommands() {
        return List.of("vote");
    }

    @Override
    public void register(CommandDispatcher<CommandSourceStack> dispatcher) {
        dispatcher.register(
                literal("vote")
                        .executes(context -> vote(context.getSource()))
                        .then(literal("forceNext")
                                .requires(requireAdminIf(this::isNiceLife))
                                .then(argument("type", stringArg())
                                        .suggests(suggestList(List.of("none", "nicelist", "naughtylist")))
                                        .executes(context -> forceNextVote(context.getSource(), StringArgumentType.getString(context, "type")))
                                )
                        )
                        .then(literal("start")
                                .requires(requireAdminIf(this::isCustomLife))
                                .then(literal("nicelist")
                                        .executes(context -> startVote(context.getSource(), true))
                                )
                                .then(literal("naughtylist")
                                        .executes(context -> startVote(context.getSource(), false))
                                )
                        )
                        .then(argument("player", EntityArgument.player())
                                .requires(requireIf(this::isCustomLife))
                                .executes(context -> submitVote(context.getSource(), EntityArgument.getPlayer(context, "player")))
                        )
        );
    }

    private boolean isNiceLife() {
        return LifeSeries.isSeason(Seasons.NICE_LIFE);
    }

    private boolean isCustomLife() {
        return LifeSeries.currentSeason instanceof CustomLife;
    }

    private int forceNextVote(CommandSourceStack source, String type) {
        if (checkBanned(source)) return -1;

        switch (type) {
            case "none":
                NiceLifeVotingManager.forcedTriviaVote = Optional.of(NiceLifeVotingManager.VoteType.NONE);
                break;
            case "nicelist":
                NiceLifeVotingManager.forcedTriviaVote = Optional.of(NiceLifeVotingManager.VoteType.NICE_LIST);
                break;
            case "naughtylist":
                NiceLifeVotingManager.forcedTriviaVote = Optional.of(NiceLifeVotingManager.VoteType.NAUGHTY_LIST);
                break;
            default:
                sendCommandFailure(source, ModifiableText.NICELIFE_VOTE_ERROR_UNKNOWN.get());
                return -1;
        }

        sendCommandFeedback(source, ModifiableText.NICELIFE_VOTE_SET.get(type));
        return 1;
    }

    private int vote(CommandSourceStack source) {
        if (checkBanned(source)) return -1;
        ServerPlayer self = source.getPlayer();
        if (self == null) return -1;

        if (LifeSeries.currentSeason instanceof CustomLife custom) {
            if (custom.openVote(self)) return 1;
            return rejectVote(source);
        }

        if (!NiceLifeVotingManager.niceListMembers.contains(self.getUUID())) {
            sendCommandFailure(source, ModifiableText.NICELIFE_VOTE_ERROR_NICELIST_MISSING.get());
            return -1;
        }
        if (NiceLifeVotingManager.voteType != NiceLifeVotingManager.VoteType.NICE_LIST_LIFE) {
            sendCommandFailure(source, ModifiableText.NICELIFE_VOTE_ERROR_NICELIST_PROGRESS.get());
            return -1;
        }
        if (((IPlayer) self).ls$isDead()) {
            sendCommandFailure(source, ModifiableText.NICELIFE_VOTE_ERROR_DEAD.get());
            return -1;
        }
        if (((IPlayer) self).ls$isWatcher()) {
            sendCommandFailure(source, ModifiableText.NICELIFE_VOTE_ERROR_WATCHER.get());
            return -1;
        }

        boolean success = NiceLifeVotingManager.openNiceListLifeVote(self);

        if (!success) {
            sendCommandFailure(source, ModifiableText.NICELIFE_VOTE_ERROR_TARGET.get());
            return -1;
        }

        return 1;
    }

    private int submitVote(CommandSourceStack source, ServerPlayer target) {
        ServerPlayer self = source.getPlayer();
        if (checkBanned(source) || self == null || !(LifeSeries.currentSeason instanceof CustomLife custom)) return -1;
        else if (!custom.submitVote(self, target)) return rejectVote(source);

        sendCommandFeedbackQuiet(source, Component.literal("Vote submitted"));
        return 1;
    }

    private int startVote(CommandSourceStack source, boolean nice) {
        if (checkBanned(source) || !(LifeSeries.currentSeason instanceof CustomLife custom)) return -1;
        try {
            custom.startVote(nice);
        } catch (IllegalStateException failure) {
            sendCommandFailure(source, Component.literal(failure.getMessage()));
            return -1;
        }
        sendCommandFeedback(source, Component.literal("Vote started"));
        return 1;
    }

    private int rejectVote(CommandSourceStack source) {
        sendCommandFailure(source, Component.literal("You cannot cast that vote right now"));
        return -1;
    }
}
