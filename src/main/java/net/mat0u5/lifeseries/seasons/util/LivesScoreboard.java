package net.mat0u5.lifeseries.seasons.util;

import net.mat0u5.lifeseries.seasons.twist.LivesTwist;
import net.mat0u5.matlib.utils.player.ScoreboardUtils;

import java.util.List;

/** Compatibility store for existing worlds, commands and datapacks. */
final class LivesScoreboard implements LivesTwist.Scores {
    @Override
    public void initialize() {
        ScoreboardUtils.createObjective(LivesManager.SCOREBOARD_NAME);
    }

    @Override
    public Integer get(String owner) {
        return ScoreboardUtils.getScore(owner, LivesManager.SCOREBOARD_NAME);
    }

    @Override
    public void set(String owner, int value) {
        ScoreboardUtils.setScore(owner, LivesManager.SCOREBOARD_NAME, value);
    }

    @Override
    public void remove(String owner) {
        ScoreboardUtils.resetScore(owner, LivesManager.SCOREBOARD_NAME);
    }

    @Override
    public List<LivesTwist.Score> entries() {
        return ScoreboardUtils.getScores(LivesManager.SCOREBOARD_NAME).stream()
                //? if <= 1.20.2 {
                /*.map(score -> new LivesTwist.Score(score.getOwner(), score.getScore()))
                *///?} else {
                .map(score -> new LivesTwist.Score(score.owner(), score.value()))
                //?}
                .toList();
    }
}
