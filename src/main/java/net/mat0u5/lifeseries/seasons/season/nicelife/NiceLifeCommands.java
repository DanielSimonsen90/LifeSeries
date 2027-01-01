package net.mat0u5.lifeseries.seasons.season.nicelife;

import net.minecraft.server.level.ServerLevel;
import net.mat0u5.lifeseries.seasons.twist.TwistIds;
import com.mojang.brigadier.CommandDispatcher;
import net.mat0u5.lifeseries.LifeSeries;
import net.mat0u5.lifeseries.command.manager.CustomCommand;
import net.mat0u5.lifeseries.config.modifiable.ModifiableText;
import net.mat0u5.lifeseries.network.packets.simple.SimplePackets;
import net.mat0u5.lifeseries.seasons.season.Seasons;
import net.mat0u5.lifeseries.utils.player.PlayerUtils;
import net.mat0u5.matlib.utils.player.PermissionManager;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.arguments.EntityArgument;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;

import java.util.*;

import static net.mat0u5.lifeseries.LifeSeries.currentSeason;

public class NiceLifeCommands extends CustomCommand {
    @Override
    public boolean isAllowed() {
        return LifeSeries.currentSeason.hasNighttimeTrivia() || LifeSeries.currentSeason.hasTwist(TwistIds.NICE_NAUGHTY_VOTING);
    }

    @Override
    public Component getBannedText() {
        return Component.nullToEmpty("This command requires nighttime trivia or voting.");
    }

    public List<String> getAdminCommands() {
        return List.of("nicelife", "nicelist", "naughtylist");
    }

    @Override
    public void register(CommandDispatcher<CommandSourceStack> dispatcher) {
        dispatcher.register(
                literal("nicelife")
                        .requires(requireAdmin())
                        .then(literal("wakeUp")
                                        .executes(context -> wakeup(context.getSource()))
                                        .then(argument("players", EntityArgument.players())
                                                .executes(context -> wakeup(context.getSource(), EntityArgument.getPlayers(context, "players")))
                                        )
                        )
                        .then(literal("skipNight")
                                .executes(context -> skipNight(context.getSource()))
                        )
                        .then(literal("forceSleep")
                                .executes(context -> forceSleep(context.getSource()))
                        )
        );
        dispatcher.register(
                literal("nicelist")
                        .requires(requireAdmin())
                        .then(literal("end")
                                .executes(context -> niceListEnd(
                                        context.getSource()
                                ))
                        )
                        .then(literal("list")
                                .executes(context -> niceList(
                                        context.getSource()
                                ))
                        )
                        .then(literal("add")
                                .then(argument("player", EntityArgument.players())
                                        .executes(context -> niceListAdd(context.getSource(), EntityArgument.getPlayers(context, "player")))
                                )
                        )
                        .then(literal("remove")
                                .then(argument("player", EntityArgument.players())
                                        .executes(context -> niceListRemove(context.getSource(), EntityArgument.getPlayers(context, "player")))
                                )
                        )
        );
        dispatcher.register(
                literal("naughtylist")
                        .requires(requireAdmin())
                        .then(literal("end")
                                .executes(context -> naughtyListEnd(
                                        context.getSource()
                                ))
                        )
                        .then(literal("list")
                                .executes(context -> naughtyList(
                                        context.getSource()
                                ))
                        )
                        .then(literal("add")
                                .then(argument("player", EntityArgument.players())
                                        .executes(context -> naughtyListAdd(context.getSource(), EntityArgument.getPlayers(context, "player")))
                                )
                        )
                        .then(literal("remove")
                                .then(argument("player", EntityArgument.players())
                                        .executes(context -> naughtyListRemove(context.getSource(), EntityArgument.getPlayers(context, "player")))
                                )
                        )
        );

    }

    private int niceListEnd(CommandSourceStack source) {
        if (checkMissingVoting(source)) return -1;
        if (!currentSeason.voteLists().niceListOpen()) {
            sendCommandFailure(source, ModifiableText.NICELIFE_NICELIST_ERROR.get());
            return -1;
        }
        currentSeason.voteLists().endNiceList();
        return 1;
    }

    private int niceList(CommandSourceStack source) {
        if (checkMissingVoting(source)) return -1;

        if (!currentSeason.voteLists().niceListOpen()) {
            sendCommandFailure(source, ModifiableText.NICELIFE_NICELIST_ERROR.get());
            return -1;
        }

        List<ServerPlayer> niceListPlayers = new ArrayList<>();
        for (UUID uuid : currentSeason.voteLists().niceMembers()) {
            ServerPlayer player = PlayerUtils.getPlayer(uuid);
            if (player != null) {
                niceListPlayers.add(player);
            }
        }
        if (niceListPlayers.isEmpty()) {
            sendCommandFeedbackQuiet(source, ModifiableText.NICELIFE_NICELIST_EMPTY.get());
            return 1;
        }
        sendCommandFeedbackQuiet(source, ModifiableText.NICELIFE_NICELIST_LIST.get(niceListPlayers));
        return 1;
    }

    private int niceListAdd(CommandSourceStack source, Collection<ServerPlayer> targets) {
        if (checkMissingVoting(source)) return -1;

        if (!currentSeason.voteLists().niceListOpen()) {
            sendCommandFailure(source, ModifiableText.NICELIFE_NICELIST_ERROR.get());
            return -1;
        }

        for (ServerPlayer player : targets) {
            currentSeason.voteLists().addNice(player);
        }

        if (targets.size() == 1) {
            sendCommandFeedback(source, ModifiableText.NICELIFE_NICELIST_ADD_SINGLE.get(targets.iterator().next()));
        }
        else {
            sendCommandFeedback(source, ModifiableText.NICELIFE_NICELIST_ADD_MULTIPLE.get(targets.size()));
        }

        return 1;
    }

    private int niceListRemove(CommandSourceStack source, Collection<ServerPlayer> targets) {
        if (checkMissingVoting(source)) return -1;

        if (!currentSeason.voteLists().niceListOpen()) {
            sendCommandFailure(source, ModifiableText.NICELIFE_NICELIST_ERROR.get());
            return -1;
        }

        for (ServerPlayer player : targets) {
            currentSeason.voteLists().removeNice(player);
        }

        if (targets.size() == 1) {
            sendCommandFeedback(source, ModifiableText.NICELIFE_NICELIST_REMOVE_SINGLE.get(targets.iterator().next()));
        }
        else {
            sendCommandFeedback(source, ModifiableText.NICELIFE_NICELIST_REMOVE_MULTIPLE.get(targets.size()));
        }

        return 1;
    }

    private int naughtyListEnd(CommandSourceStack source) {
        if (checkMissingVoting(source)) return -1;
        currentSeason.voteLists().endNaughtyList();
        return 1;
    }

    private int naughtyList(CommandSourceStack source) {
        if (checkMissingVoting(source)) return -1;

        List<ServerPlayer> naughtyListPlayers = new ArrayList<>();
        for (UUID uuid : currentSeason.voteLists().naughtyMembers()) {
            ServerPlayer player = PlayerUtils.getPlayer(uuid);
            if (player != null) {
                naughtyListPlayers.add(player);
            }
        }
        if (naughtyListPlayers.isEmpty()) {
            sendCommandFeedbackQuiet(source, ModifiableText.NICELIFE_NAUGHTYLIST_EMPTY.get());
            return 1;
        }
        sendCommandFeedbackQuiet(source, ModifiableText.NICELIFE_NAUGHTYLIST_LIST.get(naughtyListPlayers));
        return 1;
    }

    private int naughtyListAdd(CommandSourceStack source, Collection<ServerPlayer> targets) {
        if (checkMissingVoting(source)) return -1;

        for (ServerPlayer player : targets) {
            currentSeason.voteLists().addNaughty(player);
        }

        if (targets.size() == 1) {
            sendCommandFeedback(source, ModifiableText.NICELIFE_NAUGHTYLIST_ADD_SINGLE.get(targets.iterator().next()));
        }
        else {
            sendCommandFeedback(source, ModifiableText.NICELIFE_NAUGHTYLIST_ADD_MULTIPLE.get(targets.size()));
        }

        return 1;
    }

    private int naughtyListRemove(CommandSourceStack source, Collection<ServerPlayer> targets) {
        if (checkMissingVoting(source)) return -1;

        for (ServerPlayer player : targets) {
            currentSeason.voteLists().removeNaughty(player);
        }

        if (targets.size() == 1) {
            sendCommandFeedback(source, ModifiableText.NICELIFE_NAUGHTYLIST_REMOVE_SINGLE.get(targets.iterator().next()));
        }
        else {
            sendCommandFeedback(source, ModifiableText.NICELIFE_NAUGHTYLIST_REMOVE_MULTIPLE.get(targets.size()));
        }

        return 1;
    }

    private int wakeup(CommandSourceStack source) {
        if (checkMissingNighttime(source)) return -1;
        ServerPlayer self = source.getPlayer();
        if (self == null) return -1;

        if (self.isSleeping()) {
            self.stopSleepInBed(false, true);
            sendCommandFeedback(source, ModifiableText.NICELIFE_WAKEUP_SINGLE.get(self));
        }
        else {
            sendCommandFailure(source, ModifiableText.NICELIFE_NOTSLEEPING.get());
            return -1;
        }
        SimplePackets.REMOVE_SLEEP_SCREENS.sendToClient(self);

        return 1;
    }

    private int wakeup(CommandSourceStack source, Collection<ServerPlayer> targets) {
        if (checkMissingNighttime(source)) return -1;
        for (ServerPlayer player : targets) {
            if (player.isSleeping()) {
                player.stopSleepInBed(false, true);
            }
            SimplePackets.REMOVE_SLEEP_SCREENS.sendToClient(player);
        }


        if (targets.size() == 1) {
            sendCommandFeedback(source, ModifiableText.NICELIFE_WAKEUP_SINGLE.get(targets.iterator().next()));
        }
        else {
            sendCommandFeedback(source, ModifiableText.NICELIFE_WAKEUP_MULTIPLE.get(targets.size()));
        }

        return 1;
    }

    private int skipNight(CommandSourceStack source) {
        if (checkMissingNighttime(source)) return -1;
        ServerLevel overworld = source.getServer().overworld();
        //? if <= 1.21.4 {
        /*if (!overworld.isNight()) {
        *///?} else {
        if (!overworld.isDarkOutside()) {
        //?}
            sendCommandFailure(source, ModifiableText.NICELIFE_NOT_NIGHT.get());
            return -1;
        }
        currentSeason.sleepThroughNight();
        return 1;
    }

    private int forceSleep(CommandSourceStack source) {
        if (checkMissingNighttime(source)) return -1;
        ServerLevel overworld = source.getServer().overworld();
        //? if <= 1.21.4 {
        /*if (!overworld.isNight()) {
         *///?} else {
        if (!overworld.isDarkOutside()) {
            //?}
            sendCommandFailure(source, ModifiableText.NICELIFE_NOT_NIGHT.get());
            return -1;
        }

        NiceLife.forceSleepTicks = 5;
        return 1;
    }

    private boolean checkMissingNighttime(CommandSourceStack source) {
        if (checkBanned(source)) return true;
        else if (currentSeason.hasNighttimeTrivia()) return false;

        sendCommandFailure(source, Component.literal("This command requires nighttime trivia."));
        return true;
    }

    private boolean checkMissingVoting(CommandSourceStack source) {
        if (checkMissingTwist(source, TwistIds.NICE_NAUGHTY_VOTING)) return true;
        else if (currentSeason.voteLists() != null) return false;

        sendCommandFailure(source, Component.literal("The lists can only be changed while a session is running."));
        return true;
    }
}
