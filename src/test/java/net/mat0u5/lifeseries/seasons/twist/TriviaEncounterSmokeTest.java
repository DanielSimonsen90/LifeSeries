package net.mat0u5.lifeseries.seasons.twist;

import java.util.ArrayList;
import java.util.LinkedList;
import java.util.List;
import java.util.Map;
import java.util.Queue;
import java.util.UUID;

public final class TriviaEncounterSmokeTest {
    private static final UUID FIRST = new UUID(0, 1);
    private static final UUID SECOND = new UUID(0, 2);

    public static void main(String[] args) {
        verifyQueueOrder();
        verifyStrategyRemoval();
        verifyRestore();
        verifyWaitingRemoval();
        verifyScheduleMatchesWildLife();
    }

    private static void verifyQueueOrder() {
        var queue = new EncounterQueue<String>();
        queue.add(FIRST, "scheduled");
        queue.add(FIRST, "nighttime");
        check("scheduled".equals(queue.active(FIRST)), "second encounter waits behind the first");

        queue.complete(FIRST);
        check("nighttime".equals(queue.active(FIRST)), "queued encounter keeps its strategy");
        queue.complete(FIRST);
        queue.complete(FIRST);
        check(queue.active(FIRST) == null && queue.players().isEmpty(), "finished player leaves the queue");
    }

    private static void verifyStrategyRemoval() {
        var queue = new EncounterQueue<String>();
        List.of("nighttime", "scheduled-1", "nighttime", "scheduled-2").forEach(entry -> queue.add(FIRST, entry));
        queue.add(SECOND, "scheduled-3");

        var interrupted = queue.remove(entry -> entry.equals("nighttime"));
        check(interrupted.equals(List.of(FIRST)), "only an interrupted active encounter is reported");
        check(queue.snapshot().get(FIRST).equals(List.of("scheduled-1", "scheduled-2")),
                "the other strategy keeps its order");
        check(!queue.contains("nighttime", player -> true) && queue.contains("scheduled-3", player -> true),
                "removed strategy is gone");
        check(!queue.contains("scheduled-3", FIRST::equals), "only the matching players are searched");

        check(queue.remove(entry -> true).size() == 2 && queue.players().isEmpty(), "everything can be dropped");
    }

    private static void verifyRestore() {
        var queue = new EncounterQueue<String>();
        queue.add(SECOND, "stale");
        queue.restore(Map.of(FIRST, List.of("a", "b")));

        check(queue.active(SECOND) == null, "restore replaces the queue");
        check(queue.snapshot().equals(Map.of(FIRST, List.of("a", "b"))), "restore keeps order");
    }

    private static void verifyWaitingRemoval() {
        var queue = new EncounterQueue<String>();
        List.of("nighttime", "scheduled", "nighttime").forEach(entry -> queue.add(FIRST, entry));
        queue.add(SECOND, "nighttime");

        queue.removeWaiting("nighttime", FIRST::equals);
        check(queue.snapshot().equals(Map.of(FIRST, List.of("nighttime", "scheduled"))),
                "a started encounter stays and waiting ones are dropped");
    }

    /** Compares the extracted planner with the loop it replaced in the Wild Life Trivia wildcard. */
    private static void verifyScheduleMatchesWildLife() {
        int minimumDelay = 8400;

        for (int playerCount : new int[]{1, 2, 3, 7, 20, 100}) {
            for (int visits : new int[]{1, 2, 5, 12}) {
                for (int start : new int[]{0, 1200, 30000}) {
                    for (int end : new int[]{42000, 138000, 500000}) {
                        for (int now : new int[]{0, 20000}) {
                            var players = players(playerCount);
                            var window = new TriviaSchedule.Window(start, end, minimumDelay);
                            var planned = TriviaSchedule.plan(players, visits, window, now);
                            var expected = previous(players, visits, window, now);

                            check(copy(planned).equals(expected), "schedule differs for " + playerCount
                                    + " players, " + visits + " visits, " + window + ", now " + now);
                        }
                    }
                }
            }
        }

        var none = TriviaSchedule.plan(players(2), 0, new TriviaSchedule.Window(0, 42000, minimumDelay), 0);
        check(none.values().stream().allMatch(Queue::isEmpty), "no visits configured");
    }

    private static Map<UUID, List<Integer>> previous(List<UUID> players, int visits, TriviaSchedule.Window window, int now) {
        var result = new java.util.HashMap<UUID, List<Integer>>();
        players.forEach(player -> result.put(player, new ArrayList<>()));
        int available = window.end() - window.start();
        int total = players.size() * visits;
        int interval = available / total;
        if (players.size() * interval < window.minimumDelay()) interval = window.minimumDelay() / players.size();
        int count = Math.min(total, available / interval);

        for (int i = 0; i < count; i++) {
            int time = window.start() + 100 + i * interval;
            if (time > now) result.get(players.get(i % players.size())).add(time);
        }
        return result;
    }

    private static Map<UUID, List<Integer>> copy(Map<UUID, Queue<Integer>> source) {
        var result = new java.util.HashMap<UUID, List<Integer>>();
        source.forEach((player, times) -> result.put(player, new ArrayList<>(new LinkedList<>(times))));
        return result;
    }

    private static List<UUID> players(int count) {
        var result = new ArrayList<UUID>();
        for (int i = 0; i < count; i++) result.add(new UUID(1, i));
        return result;
    }

    private static void check(boolean valid, String label) {
        if (!valid) throw new AssertionError(label);
    }
}
