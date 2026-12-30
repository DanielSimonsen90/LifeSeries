package net.mat0u5.lifeseries.seasons.twist;

/** Callback's accelerated cadence and finale, within the Custom Life concurrency limit. */
public final class CallbackRotation {
    public static final String ID = TwistIds.CALLBACK;
    private static final int INITIAL_INTERVAL = 6000;
    private static final int ROTATING = 0;
    private static final int HOLD = 1;
    private static final int FINALE = 2;
    private static final int ENDED = 3;

    private long start = -1;
    private long next;
    private int phase;

    public void start(long elapsedTicks) {
        if (start >= 0) return;
        start = elapsedTicks;
        next = elapsedTicks + INITIAL_INTERVAL;
    }

    /** Returns -1 if the existing composition should stay in place. */
    public int tick(long elapsed, int sessionTicks, double turnOff, int cap) {
        start(elapsed);
        if (phase == ENDED) return -1;
        double progress = (double) (elapsed - start) / Math.max(1, sessionTicks - start);
        if (progress >= turnOff) {
            phase = ENDED;
            return 0;
        }
        double finale = WildcardRotation.allWildcardsThreshold(turnOff, sessionTicks);
        if (progress >= finale) {
            if (phase == FINALE) return -1;
            phase = FINALE;
            return cap;
        }
        if (progress >= WildcardRotation.finalRotationThreshold(turnOff, sessionTicks)) {
            phase = HOLD;
            return -1;
        }
        if (elapsed < next) return -1;
        next = elapsed + WildcardRotation.activationInterval(INITIAL_INTERVAL, progress);
        return Math.min(cap, WildcardRotation.activeTarget(progress, finale));
    }

    public int activeLimit(int cap, int previousCount) {
        if (phase == ENDED) return 0;
        if (phase == FINALE) return cap;
        return Math.max(1, Math.min(cap, previousCount));
    }

    public String save() {
        return start + ":" + next + ":" + phase;
    }

    public void restore(String state) {
        String[] parts = state.split(":", -1);
        if (parts.length != 3) throw new IllegalArgumentException("Invalid Callback checkpoint");
        long restoredStart = Long.parseLong(parts[0]);
        long restoredNext = Long.parseLong(parts[1]);
        int restoredPhase = Integer.parseInt(parts[2]);
        if (restoredStart < 0 || restoredNext < restoredStart || restoredPhase < ROTATING || restoredPhase > ENDED) {
            throw new IllegalArgumentException("Invalid Callback clock state");
        }
        start = restoredStart;
        next = restoredNext;
        phase = restoredPhase;
    }

    static boolean ended(String state) {
        if (state == null) return false;
        var schedule = new CallbackRotation();
        schedule.restore(state);
        return schedule.phase == ENDED;
    }
}
