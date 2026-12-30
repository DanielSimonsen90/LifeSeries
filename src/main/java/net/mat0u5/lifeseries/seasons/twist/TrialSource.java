package net.mat0u5.lifeseries.seasons.twist;

/** What can hand out a trial ability. The next trigger of the same source ends the trial. */
public enum TrialSource {
    TRIVIA_BOT("trivia bot"),
    SECRET_TASK("secret task");

    private final String trigger;

    TrialSource(String trigger) {
        this.trigger = trigger;
    }

    /** The name of what ends the trial, such as "trivia bot". */
    public String trigger() {
        return trigger;
    }
}
