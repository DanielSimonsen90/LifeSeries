package net.mat0u5.lifeseries.seasons.twist;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Objects;

public final class LegacyLivesSmokeTest {
    public static void main(String[] args) {
        check(CountBasedLives.applyDelta(null, 3, false), 3, "unassigned starting score");
        check(CountBasedLives.applyDelta(2, 1, false), 3, "life granted");
        check(CountBasedLives.applyDelta(1, -3, false), 0, "ordinary score floors at zero");
        check(CountBasedLives.applyDelta(1, -3, true), -2, "resurrected score can stay negative");
        check(CountBasedLives.applyDelta(-2, 0, false), 0, "no-update write floors negative scores");

        List<String> teams = List.of("watchers", "lives_4", "lives_0", "lives_2", "lives_null", "lives_admin");
        check(CountBasedLives.teamForLives(null, teams), "lives_null", "unassigned team");
        check(CountBasedLives.teamForLives(-1, teams), "lives_0", "score below lowest configured tier");
        check(CountBasedLives.teamForLives(3, teams), "lives_2", "score in a gap");
        check(CountBasedLives.teamForLives(6, teams), "lives_4", "score above highest configured tier");
        check(CountBasedLives.teamForLives(1, List.of("lives_null")), "lives_null", "no numeric teams");
        check(CountBasedLives.teamForLives(2, List.of("lives_02", "lives_2")), "lives_02", "first exact team name is retained");
        check(CountBasedLives.tierForShare(0, 10, 6), 0, "no lives left");
        check(CountBasedLives.tierForShare(1, 10, 6), 1, "last life");
        check(CountBasedLives.tierForShare(5, 10, 6), 3, "middle of ten");
        check(CountBasedLives.tierForShare(9, 10, 6), 5, "one below full");
        check(CountBasedLives.tierForShare(12, 10, 6), 6, "above full");
        check(CountBasedLives.tierForShare(4, 6, 6), 4, "six lives keep one color each");
        check(CountBasedLives.tierForShare(1, 1, 6), 6, "single life is full");

        int red = 3_600;
        int yellow = 7_200;
        int starting = 10_800;
        check(TimeBasedLives.equivalentLives(null, red, yellow, starting), null, "unassigned timer");
        check(TimeBasedLives.equivalentLives(0, red, yellow, starting), 0, "timeout");
        check(TimeBasedLives.equivalentLives(red, red, yellow, starting), 1, "inclusive red boundary");
        check(TimeBasedLives.equivalentLives(red + 1, red, yellow, starting), 2, "just above red");
        check(TimeBasedLives.equivalentLives(yellow, red, yellow, starting), 2, "inclusive yellow boundary");
        check(TimeBasedLives.equivalentLives(yellow + 1, red, yellow, starting), 3, "just above yellow");
        check(TimeBasedLives.equivalentLives(starting, red, yellow, starting), 3, "inclusive starting tier");
        check(TimeBasedLives.equivalentLives(starting + 1, red, yellow, starting), starting + 1, "overtime score");
        check(TimeBasedLives.equivalentLives(200, 300, 100, 50), 1, "red takes precedence with overlapping thresholds");

        var scores = new MemoryScores();
        var count = new CountBasedLives(scores);
        count.activate();
        count.setScore("present", 3);
        count.setScore("offline", 1);
        count.setScore("dead", 0);
        TimeBasedLives countdown = new TimeBasedLives(scores);
        for (int tick = 1; tick <= 65; tick++) {
            check(countdown.chargeSecond(), tick == 1 || tick == 21 || tick == 41 || tick == 61,
                    "charge schedule on active tick " + tick);
        }
        countdown.pause();
        String pausedAt = countdown.saveState();
        for (int tick = 0; tick < 60; tick++) check(countdown.chargeSecond(), false, "paused cadence");
        check(countdown.saveState(), pausedAt, "pause preserves remaining ticks");
        TimeBasedLives restored = new TimeBasedLives(scores);
        restored.restoreState(pausedAt);
        countdown.resume();
        for (int tick = 0; tick < 16; tick++) {
            check(restored.chargeSecond(), countdown.chargeSecond(), "restore preserves charge phase");
        }
        restored.chargeOfflinePlayers("present"::equals);
        check(count.getScore("present"), 3, "online score is charged by the normal player path");
        check(count.getScore("offline"), 0, "offline score expires");
        check(count.getScore("dead"), 0, "dead players stay at zero");
        restored.deactivate();
        check(restored.chargeSecond(), false, "deactivated timer stops charging");
        check(count.getScore("present"), 3, "score survives twist deactivation");
        count.clearScores();
        check(count.getScore("present"), null, "reset removes existing stored scores");

        Object victim = new Object();
        Object direct = new Object();
        Object recent = new Object();
        check(KillCredit.resolve(victim, direct, () -> recent, false), direct, "direct credit wins");
        check(KillCredit.resolve(victim, victim, () -> recent, false), recent, "self damage allows recent credit");
        check(KillCredit.resolve(victim, null, () -> victim, false), null, "victim cannot receive credit");
        check(KillCredit.resolve(victim, direct, () -> { throw new AssertionError("linked credit lookup"); }, true),
                null, "linked death does not repeat kill credit");
    }

    private static final class MemoryScores implements LivesTwist.Scores {
        private final LinkedHashMap<String, Integer> scores = new LinkedHashMap<>();

        public void initialize() {}
        public Integer get(String owner) { return scores.get(owner); }
        public void set(String owner, int value) { scores.put(owner, value); }
        public void remove(String owner) { scores.remove(owner); }
        public List<LivesTwist.Score> entries() {
            return scores.entrySet().stream().map(entry -> new LivesTwist.Score(entry.getKey(), entry.getValue())).toList();
        }
    }

    private static void check(Object actual, Object expected, String description) {
        if (!Objects.equals(actual, expected)) {
            throw new AssertionError(description + ": expected " + expected + ", got " + actual);
        }
    }
}
