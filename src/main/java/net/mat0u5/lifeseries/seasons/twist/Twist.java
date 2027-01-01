package net.mat0u5.lifeseries.seasons.twist;

/**
 * Season-independent lifecycle contract. Implementations must make cleanup idempotent.
 * Existing season mechanics are migrated incrementally behind adapters.
 */
public interface Twist {
    String id();

    default void activate() {}
    default void activate(TwistActivationContext context) { activate(); }

    /** Logical state used both for a fresh activation and for rollback. */
    default String saveState() { return ""; }
    default void restoreState(String state) {}
    default void pause() {}
    default void resume() {}
    default void onSessionTick() {}
    default void deactivate() {}
}
