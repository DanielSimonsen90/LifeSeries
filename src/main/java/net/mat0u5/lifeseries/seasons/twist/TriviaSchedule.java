package net.mat0u5.lifeseries.seasons.twist;

import java.util.LinkedHashMap;
import java.util.LinkedList;
import java.util.List;
import java.util.Map;
import java.util.Queue;
import java.util.UUID;

/** Spreads scheduled Trivia Bot visits evenly between the players over the available session time. */
public final class TriviaSchedule {
    private TriviaSchedule() {}

    /**
     * Times are in ticks. Visits at or before {@code now} are left out.
     * The order of {@code players} decides who is visited first.
     */
    public static Map<UUID, Queue<Integer>> plan(List<UUID> players, int visitsPerPlayer, Window window, int now) {
        Map<UUID, Queue<Integer>> visits = new LinkedHashMap<>();
        players.forEach(player -> visits.put(player, new LinkedList<>()));
        int total = players.size() * visitsPerPlayer;
        if (total <= 0) return visits;

        int available = window.end() - window.start();
        int interval = available / total;
        if (players.size() * interval < window.minimumDelay()) interval = window.minimumDelay() / players.size();
        interval = Math.max(1, interval);
        int count = Math.min(total, available / interval);
        for (int i = 0; i < count; i++) {
            int time = window.start() + 100 + i * interval;
            if (time > now) visits.get(players.get(i % players.size())).offer(time);
        }
        return visits;
    }

    /** The minimum delay is the shortest time between two visits to the same player. */
    public record Window(int start, int end, int minimumDelay) {}
}
