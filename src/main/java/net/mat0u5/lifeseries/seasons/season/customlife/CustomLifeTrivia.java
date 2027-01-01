package net.mat0u5.lifeseries.seasons.season.customlife;

import net.mat0u5.lifeseries.seasons.twist.TwistIds;
import com.google.gson.Gson;
import net.mat0u5.lifeseries.config.modifiable.ModifiableSound;
import net.mat0u5.lifeseries.entity.triviabot.TriviaBot;
import net.mat0u5.lifeseries.entity.triviabot.server.TriviaBotPathfinding;
import net.mat0u5.lifeseries.entity.triviabot.server.trivia.NiceLifeTriviaHandler;
import net.mat0u5.lifeseries.entity.triviabot.server.trivia.TriviaEncounter;
import net.mat0u5.lifeseries.entity.triviabot.server.trivia.WildLifeTriviaHandler;
import net.mat0u5.lifeseries.network.packets.simple.SimplePackets;
import net.mat0u5.lifeseries.seasons.season.finallife.inbetween.InBetweenManager;
import net.mat0u5.lifeseries.seasons.season.finallife.inbetween.ability.AbilityManager;
import net.mat0u5.lifeseries.seasons.season.nicelife.NiceLife;
import net.mat0u5.lifeseries.seasons.season.nicelife.NiceLifeTriviaManager;
import net.mat0u5.lifeseries.seasons.season.wildlife.wildcards.wildcard.trivia.TriviaWildcard;
import net.mat0u5.lifeseries.seasons.twist.CustomLifeProfile;
import net.mat0u5.lifeseries.seasons.twist.EncounterQueue;
import net.mat0u5.lifeseries.seasons.twist.TrialSource;
import net.mat0u5.lifeseries.seasons.twist.TriviaSchedule;
import net.mat0u5.lifeseries.seasons.twist.Twist;
import net.mat0u5.lifeseries.seasons.twist.TwistActivationContext;
import net.mat0u5.lifeseries.utils.interfaces.IPlayer;
import net.mat0u5.lifeseries.utils.other.TaskScheduler;
import net.mat0u5.lifeseries.utils.player.PlayerUtils;
import net.mat0u5.matlib.utils.other.Time;
import net.minecraft.server.level.ServerPlayer;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedList;
import java.util.List;
import java.util.Map;
import java.util.Queue;
import java.util.Set;
import java.util.UUID;

import static net.mat0u5.lifeseries.LifeSeries.currentSession;
import static net.mat0u5.lifeseries.LifeSeries.livesManager;
import static net.mat0u5.matlib.MatLib.server;

/** Scheduled and nighttime Trivia Bot visits, one active encounter per player. */
final class CustomLifeTrivia implements Twist {
    static final String ID = TwistIds.TRIVIA_BOT;
    private static final int CHECK_TICKS = 10;
    /** No scheduled visits this close to the end of the session. */
    private static final int QUIET_END_TICKS = 6000;
    /** Infinite sessions plan a new set of visits each time this much of the session has passed. */
    private static final Time INFINITE_SESSION_WINDOW = Time.hours(2);
    private static final Gson GSON = new Gson();

    private final CustomLife season;
    private final EncounterQueue<TriviaEncounter> queue = new EncounterQueue<>();
    private final Map<UUID, Queue<Integer>> visits = new HashMap<>();
    private final Set<UUID> arriving = new HashSet<>();
    private final Map<UUID, Integer> visited = new HashMap<>();
    private TwistActivationContext context;
    private boolean visitedTonight;
    private boolean nightRunning;
    private long nextCheck;
    private int activatedAt = -1;
    private int plannedWindow;

    CustomLifeTrivia(CustomLife season) {
        this.season = season;
    }

    /** Whether the profile turns the strategy on. Nighttime is opt-in, the others are opt-out. */
    static boolean strategyEnabled(CustomLifeProfile profile, String strategy) {
        var settings = profile.settings().getOrDefault(ID, Map.of());
        if (settings.get(strategy) instanceof CustomLifeProfile.Flag flag) return flag.value();
        return !CustomLifeConfig.NIGHTTIME_TRIVIA.equals(strategy);
    }

    @Override public String id() {
        return ID;
    }

    @Override public void activate(TwistActivationContext activation) {
        context = activation;
        season.trivia = this;
        if (activatedAt < 0) activatedAt = currentSession.getPassedTime().getTicks();
        WildLifeTriviaHandler.initializeItemSpawner();
        NiceLifeTriviaHandler.initializeItemSpawner();
        NiceLifeTriviaManager.initialize();
        if (nightRunning) pickNightQuestion();
        season.triviaBots.sessionStarted(trialPercent());
        context.own(() -> {
            Set.copyOf(arriving).forEach(this::releaseArriving);
            context = null;
            season.trivia = null;
            TaskScheduler.schedulePriorityTask(1, () -> {
                if (season.trivia != null || season.triviaBots.sessionEnded()) return;
                season.triviaBots.cancelAll();
                season.triviaBots.removeCurses();
            });
        });
    }

    boolean ownsNight() {
        return context != null && context.clock().running() && season.triviaFlag("nighttime");
    }

    private int trialPercent() {
        return season.abilitiesConfigured() ? season.triviaTrialPercent() : 0;
    }

    @Override public void onSessionTick() {
        long now = context.clock().elapsedTicks();
        if (now < nextCheck) return;
        nextCheck = now + CHECK_TICKS;
        season.triviaBots.sessionStarted(trialPercent());

        boolean scheduled = season.triviaFlag("scheduled");
        boolean nighttime = season.triviaFlag("nighttime");
        cancelDisabled(scheduled, nighttime);
        if (scheduled) queueScheduled();
        if (nighttime) queueNighttime();
        for (UUID player : queue.players()) advance(player);
        if (!NiceLife.isMidnight()) queue.removeWaiting(TriviaEncounter.NIGHTTIME, this::visitStarted);
        if (nightRunning && nightVisitsOver()) finishNight();
    }

    private boolean visitStarted(UUID player) {
        return arriving.contains(player)
                || season.triviaBots.get(player) != null
                || season.triviaBots.resolved(player);
    }

    /** Offline and In-Between players are not waited for. An empty server is one that has not been joined since a restart. */
    private boolean nightVisitsOver() {
        return !PlayerUtils.getAllPlayers().isEmpty()
                && !queue.contains(TriviaEncounter.NIGHTTIME, this::canBeVisited);
    }

    private boolean canBeVisited(UUID id) {
        ServerPlayer player = PlayerUtils.getPlayer(id);
        return player != null && !InBetweenManager.isInInBetween(player);
    }

    private void cancelDisabled(boolean scheduled, boolean nighttime) {
        queue
                .remove(strategy -> strategy == TriviaEncounter.SCHEDULED ? !scheduled : !nighttime)
                .forEach(this::abandon);
        if (!scheduled) visits.clear();
        if (nighttime) return;
        nightRunning = false;
        visitedTonight = false;
    }

    private void releaseArriving(UUID id) {
        ServerPlayer player = PlayerUtils.getPlayer(id);
        if (arriving.remove(id) && player != null) season.triviaBots.releaseSleeper(player);
    }

    private void abandon(UUID player) {
        releaseArriving(player);
        season.triviaBots.cancel(player);
    }

    private void queueScheduled() {
        List<ServerPlayer> players = livesManager.getAlivePlayers();
        int now = currentSession.getPassedTime().getTicks();
        int window = currentSession.isInfiniteSession()
                ? (now - activatedAt) / INFINITE_SESSION_WINDOW.getTicks()
                : 0;
        if (window != plannedWindow) startWindow(window);

        boolean unplanned = players.stream().anyMatch(player -> !visits.containsKey(player.getUUID()));
        if (unplanned) plan(players, now);

        for (ServerPlayer player : players) {
            var times = visits.get(player.getUUID());
            if (times == null || times.isEmpty() || times.peek() > now) continue;
            times.poll();
            if (visited.merge(player.getUUID(), 1, Integer::sum) > TriviaWildcard.getBotsPerPlayer()) continue;
            queue.add(player.getUUID(), TriviaEncounter.SCHEDULED);
        }
    }

    private void startWindow(int window) {
        plannedWindow = window;
        visits.clear();
        visited.clear();
    }

    private TriviaSchedule.Window currentWindow() {
        if (!currentSession.isInfiniteSession()) {
            int end = currentSession.getSessionLength().getTicks() - QUIET_END_TICKS;
            return new TriviaSchedule.Window(activatedAt, end, TriviaWildcard.MIN_BOT_DELAY);
        }

        int length = INFINITE_SESSION_WINDOW.getTicks();
        int start = activatedAt + plannedWindow * length;
        return new TriviaSchedule.Window(start, start + length, TriviaWildcard.MIN_BOT_DELAY);
    }

    private void plan(List<ServerPlayer> players, int now) {
        var ids = players.stream()
                .map(ServerPlayer::getUUID)
                .toList();
        visits.clear();
        visits.putAll(TriviaSchedule.plan(ids, TriviaWildcard.getBotsPerPlayer(), currentWindow(), now));
    }

    private void queueNighttime() {
        if (!NiceLife.isMidnight()) {
            visitedTonight = false;
            return;
        }
        if (visitedTonight || server == null) return;
        if (!NiceLife.areEnoughSleeping(NiceLife.sleepingPercentage(), new ArrayList<>())) return;

        List<ServerPlayer> sleeping = livesManager
                .getAlivePlayers()
                .stream()
                .filter(player -> !player.isSpectator() && player.isSleeping())
                .toList();
        if (sleeping.isEmpty()) return;
        visitedTonight = true;
        nightRunning = true;
        NiceLifeTriviaManager.correctAnswers.clear();
        NiceLifeTriviaManager.incorrectAnswers.clear();
        pickNightQuestion();
        sleeping.forEach(player -> queue.add(player.getUUID(), TriviaEncounter.NIGHTTIME));
    }

    private static void pickNightQuestion() {
        NiceLifeTriviaManager.currentQuestion = NiceLifeTriviaManager.getQuestion();
    }

    private void advance(UUID id) {
        var bots = season.triviaBots;
        ServerPlayer player = PlayerUtils.getPlayer(id);

        if (player == null) {
            if (bots.resolved(id)) queue.complete(id);
            arriving.remove(id);
            bots.cancel(id);
            return;
        }
        if (((IPlayer) player).ls$isDead()) {
            queue.remove(id);
            abandon(id);
            return;
        }
        if (bots.takeFinished(id)) {
            queue.complete(id);
            return;
        }
        if (InBetweenManager.isInInBetween(player)) {
            if (bots.get(id) != null && !bots.resolved(id)) bots.cancel(id);
            arriving.remove(id);
            return;
        }
        if (bots.get(id) != null || arriving.contains(id)) return;

        if (queue.active(id) == TriviaEncounter.NIGHTTIME) visitSleeper(player);
        else visit(player);
    }

    void visit(ServerPlayer player) {
        AbilityManager.endTrials(player, TrialSource.TRIVIA_BOT);
        var position = TriviaBotPathfinding.getBlockPosNearPlayer(player, player.blockPosition().offset(0, 50, 0), 10);
        TriviaWildcard.resetPlayerPunishments(player);
        TriviaWildcard.killTriviaSnailFor(player);
        season.triviaBots.spawn(player, position);
        ModifiableSound.WILDLIFE_TRIVIA_BOT_SPAWN.play(player, 0.5f, 1);
        SimplePackets.FAKE_THUNDER.sendToClient(7, player);
    }

    private void visitSleeper(ServerPlayer player) {
        if (!NiceLife.isMidnight()) {
            queue.complete(player.getUUID());
            return;
        }
        if (!player.isSleeping()) return;
        var spawn = NiceLifeTriviaManager.findSpawn(player, false);
        if (spawn == null) {
            queue.complete(player.getUUID());
            return;
        }

        AbilityManager.endTrials(player, TrialSource.TRIVIA_BOT);
        UUID id = player.getUUID();
        var activation = context;
        int height = NiceLifeTriviaManager.rnd.nextInt(15, 30);
        arriving.add(id);
        SimplePackets.HIDE_SLEEP_DARKNESS.sendToClient(true, player);
        SimplePackets.EMPTY_SCREEN.sendToClient(true, player);
        ModifiableSound.NICELIFE_SANTABOT_INTRODUCTION_SHORT.play(player);
        NiceLifeTriviaManager.clearBotPath(player, spawn, 71, height);
        TaskScheduler.scheduleTask(71, () -> {
            if (!activation.valid() || !arriving.remove(id)) return;
            ServerPlayer sleeper = PlayerUtils.getPlayer(id);
            if (sleeper == null) return;
            TriviaBot bot = NiceLifeTriviaManager.spawnBot(sleeper, spawn, 0, height);
            if (bot != null) season.triviaBots.put(id, bot);
        });
    }

    private void finishNight() {
        nightRunning = false;
        boolean allWrong = NiceLifeTriviaManager.correctAnswers.isEmpty()
                && !NiceLifeTriviaManager.incorrectAnswers.isEmpty();
        if (allWrong) TaskScheduler.scheduleTask(100, NiceLifeTriviaManager::allWrong);

        if (NiceLife.isTimeBetween(18000, 24000)) NiceLife.skipNight();
        else NiceLife.wakeUpAllPlayers();
    }

    @Override public String saveState() {
        var pending = queue.snapshot();
        pending.forEach((player, entries) -> {
            if (season.triviaBots.resolved(player)) entries.remove(0);
        });
        pending.values().removeIf(List::isEmpty);
        return GSON.toJson(new State(activatedAt, plannedWindow, nextCheck, visitedTonight, nightRunning, pending, asLists(visits), visited));
    }

    @Override public void restoreState(String data) {
        State saved = GSON.fromJson(data, State.class);
        activatedAt = saved.activatedAt();
        plannedWindow = saved.plannedWindow();
        nextCheck = saved.nextCheck();
        visitedTonight = saved.visitedTonight();
        nightRunning = saved.nightRunning();
        queue.restore(saved.queue());
        visits.clear();
        saved.visits().forEach((player, times) -> visits.put(player, new LinkedList<>(times)));
        visited.clear();
        visited.putAll(saved.visited());
    }

    private static Map<UUID, List<Integer>> asLists(Map<UUID, Queue<Integer>> source) {
        Map<UUID, List<Integer>> copy = new HashMap<>();
        source.forEach((player, times) -> copy.put(player, List.copyOf(times)));
        return copy;
    }

    private record State(
            int activatedAt,
            int plannedWindow,
            long nextCheck,
            boolean visitedTonight,
            boolean nightRunning,
            Map<UUID, List<TriviaEncounter>> queue,
            Map<UUID, List<Integer>> visits,
            Map<UUID, Integer> visited
    ) {}
}
