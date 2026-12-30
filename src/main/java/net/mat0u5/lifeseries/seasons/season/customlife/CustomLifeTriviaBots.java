package net.mat0u5.lifeseries.seasons.season.customlife;

import net.mat0u5.lifeseries.LifeSeries;
import net.mat0u5.lifeseries.entity.triviabot.TriviaBot;
import net.mat0u5.lifeseries.entity.triviabot.server.trivia.WildLifeTriviaHandler;
import net.mat0u5.lifeseries.network.packets.simple.SimplePackets;
import net.mat0u5.lifeseries.seasons.season.finallife.inbetween.ability.AbilityManager;
import net.mat0u5.lifeseries.seasons.season.wildlife.wildcards.wildcard.trivia.TriviaWildcard;
import net.mat0u5.lifeseries.seasons.twist.TrialSource;
import net.mat0u5.lifeseries.utils.other.TaskScheduler;
import net.mat0u5.lifeseries.utils.player.PlayerUtils;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * The Custom Life Trivia Bots in the world, one per player.
 * Owned by the season so that an opened question can finish after the session has ended.
 */
public final class CustomLifeTriviaBots {
    /** Long enough for the answer to be revealed before the trial is announced. */
    private static final int TRIAL_DELAY_TICKS = 220;

    private final Map<UUID, TriviaBot> bots = new HashMap<>();
    private final Set<UUID> finished = new HashSet<>();
    /** Still open when their session ended, so they no longer count towards any queue. */
    private final Set<TriviaBot> leftover = new HashSet<>();
    private int trialPercent;
    private boolean sessionEnded;
    /** Counts deactivations, so that a trial queued before one is dropped. */
    private int activation;

    /** The running season's bots, or null outside Custom Life. */
    public static CustomLifeTriviaBots current() {
        return LifeSeries.currentSeason instanceof CustomLife custom ? custom.triviaBots : null;
    }

    public void put(UUID player, TriviaBot bot) {
        finished.remove(player);
        bots.put(player, bot);
    }

    public TriviaBot get(UUID player) {
        TriviaBot bot = bots.get(player);
        return bot == null || bot.isRemoved() ? null : bot;
    }

    public boolean owns(TriviaBot bot) {
        return bots.containsValue(bot);
    }

    /** A bot that despawns while its player is online has run its course. */
    public void onDespawn(TriviaBot bot) {
        UUID player = bot.serverData.getBoundPlayerUUID();
        if (player == null || !bots.remove(player, bot)) return;
        boolean wasLeftover = leftover.remove(bot);
        ServerPlayer online = PlayerUtils.getPlayer(player);
        if (online == null) return;

        if (!wasLeftover) finished.add(player);
        else if (bot.santaBot()) releaseSleeper(online);
    }

    /** False for a cancelled bot and for one left over from an ended session, which only gives rewards. */
    public boolean allowsPenalty(TriviaBot bot) {
        return owns(bot) && !leftover.contains(bot);
    }

    /** True once the player's encounter can no longer be replayed. */
    boolean resolved(UUID player) {
        TriviaBot bot = bots.get(player);
        return finished.contains(player)
                || bot != null && !leftover.contains(bot) && (bot.submittedAnswer() || bot.ranOutOfTime());
    }

    boolean takeFinished(UUID player) {
        return finished.remove(player);
    }

    /** Removes the player's bot without a reward. */
    void cancel(UUID player) {
        finished.remove(player);
        TriviaBot bot = bots.remove(player);
        if (bot == null) return;
        leftover.remove(bot);
        bot.serverData.despawn();

        ServerPlayer online = PlayerUtils.getPlayer(player);
        if (online == null) return;
        if (bot.santaBot()) releaseSleeper(online);
        TriviaWildcard.killTriviaSnailFor(online);
        TriviaWildcard.resetPlayerPunishments(online);
        SimplePackets.STOP_TRIVIA_SOUNDS.sendToClient(online);
        SimplePackets.RESET_TRIVIA.sendToClient(online);
    }

    /** Gives a sleeping player their screen back when their visit is called off. */
    void releaseSleeper(ServerPlayer player) {
        SimplePackets.HIDE_SLEEP_DARKNESS.sendToClient(false, player);
        SimplePackets.REMOVE_SLEEP_SCREENS.sendToClient(player);
    }

    void cancelAll() {
        Set.copyOf(bots.keySet()).forEach(this::cancel);
        finished.clear();
        activation++;
    }

    /** Drops the trials queued so far, and returns what brings them back. */
    Runnable dropQueuedTrials() {
        int previous = activation;
        activation++;
        return () -> activation = previous;
    }

    void sessionStarted(int chance) {
        sessionEnded = false;
        trialPercent = chance;
    }

    void finishSession() {
        sessionEnded = true;
        Map.copyOf(bots).forEach((player, bot) -> {
            if (!bot.interactedWith()) cancel(player);
        });
        leftover.addAll(bots.values());
        finished.clear();
        removeCurses();
    }

    boolean sessionEnded() {
        return sessionEnded;
    }

    public void handleAnswer(ServerPlayer player, int answer) {
        TriviaBot bot = get(player.getUUID());
        if (bot == null) return;
        bot.triviaHandler.handleAnswer(answer);
        LifeSeries.currentSession.saveTwistsNow();
    }

    public boolean isAnswering(UUID player) {
        TriviaBot bot = get(player);
        return bot != null && bot.interactedWith() && !bot.submittedAnswer();
    }

    /** Spawns a scheduled bot, also to replace one that lost its way to the player. */
    public TriviaBot spawn(ServerPlayer player, BlockPos position) {
        TriviaBot bot = TriviaWildcard.createBot(player, position);
        if (bot != null) put(player.getUUID(), bot);
        return bot;
    }

    public void onCorrectAnswer(TriviaBot bot) {
        if (!owns(bot) || trialPercent <= 0) return;
        UUID player = bot.serverData.getBoundPlayerUUID();
        int chance = trialPercent;
        int queuedIn = activation;
        TaskScheduler.scheduleTask(TRIAL_DELAY_TICKS, () -> {
            ServerPlayer online = PlayerUtils.getPlayer(player);
            if (queuedIn != activation || online == null) return;
            else if (!(LifeSeries.currentSeason instanceof CustomLife custom)) return;
            else if (!custom.offersTrials(TrialSource.TRIVIA_BOT)) return;
            AbilityManager.rollTrial(online, TrialSource.TRIVIA_BOT, chance);
        });
    }

    void removeCurses() {
        for (ServerPlayer player : PlayerUtils.getAllPlayers()) {
            TriviaWildcard.killTriviaSnailFor(player);
            TriviaWildcard.resetPlayerPunishments(player);
        }
        WildLifeTriviaHandler.cursedSliding.clear();
        WildLifeTriviaHandler.cursedRoboticVoicePlayers.clear();
    }
}
