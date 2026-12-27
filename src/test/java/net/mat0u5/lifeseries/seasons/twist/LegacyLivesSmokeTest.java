package net.mat0u5.lifeseries.seasons.twist;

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

        TimeBasedLives countdown = new TimeBasedLives();
        for (int tick = 1; tick <= 65; tick++) {
            check(countdown.chargeSecond(), tick == 1 || tick == 21 || tick == 41 || tick == 61,
                    "charge schedule on active tick " + tick);
        }
    }

    private static void check(Object actual, Object expected, String description) {
        if (!Objects.equals(actual, expected)) {
            throw new AssertionError(description + ": expected " + expected + ", got " + actual);
        }
    }
}
