package net.mat0u5.lifeseries.seasons.season.customlife;

import net.mat0u5.lifeseries.seasons.twist.TwistIds;
import net.mat0u5.lifeseries.entity.triviabot.server.trivia.WildLifeTriviaHandler;
import net.mat0u5.lifeseries.seasons.season.finallife.FinalLife;
import net.mat0u5.lifeseries.seasons.season.finallife.inbetween.trivia.InBetweenTriviaHandler;
import net.mat0u5.lifeseries.seasons.season.finallife.inbetween.trivia.InBetweenTriviaManager;
import net.mat0u5.lifeseries.seasons.twist.Twist;
import net.mat0u5.lifeseries.seasons.twist.TwistActivationContext;
import net.mat0u5.matlib.utils.player.ScoreboardUtils;
import net.minecraft.world.scores.criteria.ObjectiveCriteria;

/** Sends players who die during the session to the In-Between. Open visits outlive this binding. */
final class CustomLifeInBetween implements Twist {
    static final String ID = TwistIds.IN_BETWEEN;
    private final CustomLife season;

    CustomLifeInBetween(CustomLife season) {
        this.season = season;
    }

    @Override public String id() {
        return ID;
    }

    @Override public void activate(TwistActivationContext activation) {
        season.inBetween = this;
        createScoreboards();
        InBetweenTriviaHandler.initializeItemSpawners();
        WildLifeTriviaHandler.initializeItemSpawner();
        InBetweenTriviaManager.initialize();
        activation.own(() -> season.inBetween = null);
    }

    static void createScoreboards() {
        ScoreboardUtils.createObjective(FinalLife.DEATHS_SCOREBOARD, FinalLife.DEATHS_SCOREBOARD, ObjectiveCriteria.DEATH_COUNT);
        ScoreboardUtils.createObjective(InBetweenTriviaManager.LAST_TRIVIA_VISIT_SCOREBOARD);
    }
}
