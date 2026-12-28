package net.mat0u5.lifeseries.seasons.twist;

import java.util.function.Supplier;

/** A death has at most one credited player, with direct damage taking precedence. */
public final class KillCredit {
    private KillCredit() {}

    public static <P> P resolve(P victim, P direct, Supplier<P> recent, boolean linkedDeath) {
        if (linkedDeath) return null;
        if (direct != null && direct != victim) return direct;
        P fallback = recent.get();
        return fallback == victim ? null : fallback;
    }
}
