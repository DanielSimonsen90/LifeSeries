package net.mat0u5.lifeseries.seasons.twist;

/** Objective lifecycle shared by presets with their own order of announcements and session actions. */
public interface SessionObjective extends Twist {
    void resetForSession();
    void addSessionActions();
    void sessionEnd();

    @Override
    default void activate() {
        resetForSession();
        addSessionActions();
    }

    @Override
    default void deactivate() {
        sessionEnd();
    }
}
