package net.mat0u5.lifeseries.seasons.twist;

import java.util.List;
import java.util.Objects;

/** Owns life scores in the selected store. Presets decide how to react to score changes. */
public abstract class LivesTwist implements Twist {
    public record Score(String owner, int value) {}

    public interface Scores {
        void initialize();
        Integer get(String owner);
        void set(String owner, int value);
        void remove(String owner);
        List<Score> entries();
    }

    protected final Scores scores;

    protected LivesTwist(Scores scores) {
        this.scores = Objects.requireNonNull(scores);
    }

    @Override
    public void activate() {
        scores.initialize();
    }

    public final Integer getScore(String owner) {
        return scores.get(owner);
    }

    public final void setScore(String owner, int value) {
        scores.set(owner, value);
    }

    public final void removeScore(String owner) {
        scores.remove(owner);
    }

    public final void clearScores() {
        scores.initialize();
        for (Score score : scores.entries()) scores.remove(score.owner());
    }
}
