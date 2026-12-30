package net.mat0u5.lifeseries.seasons.season.customlife;

import net.mat0u5.lifeseries.seasons.twist.TwistIds;
import net.mat0u5.lifeseries.seasons.season.finallife.FinalLifeLivesManager;
import net.mat0u5.lifeseries.seasons.twist.CountBasedLives;
import net.mat0u5.lifeseries.seasons.twist.Twist;
import net.mat0u5.lifeseries.seasons.twist.TwistActivationContext;
import net.mat0u5.lifeseries.seasons.util.LivesManager;
import net.mat0u5.matlib.utils.player.TeamUtils;

import java.util.List;

/** Adds Final Life's progression tiers while the Count-Based Lives provider owns the scores. */
public final class CustomLifeFinalProgression implements Twist {
    static final String ID = TwistIds.FINAL_LIFE_PROGRESSION;
    public static final int STARTING_LIVES = 6;
    private static final String TEAM_PREFIX = "cl_final_";
    private final CustomLife season;
    private static final List<LivesManager.LivesTeam> TIERS = new FinalLifeLivesManager().getDefaultTeams();
    private static final List<String> TEAM_NAMES = TIERS.stream().map(LivesManager.LivesTeam::name).toList();

    CustomLifeFinalProgression(CustomLife season) {
        this.season = season;
    }

    @Override public String id() {
        return ID;
    }

    @Override public void activate(TwistActivationContext context) {
        season.finalProgression = this;
        context.own(() -> {
            season.finalProgression = null;
            season.reloadAllPlayerTeams();
            TIERS.forEach(team -> TeamUtils.deleteTeam(teamName(team.name())));
        });
        for (var team : TIERS) TeamUtils.createTeam(teamName(team.name()), team.displayName(), team.color());
        season.reloadAllPlayerTeams();
    }

    private static String teamName(String normal) {
        return TEAM_PREFIX + normal.substring("lives_".length());
    }

    String teamForLives(Integer lives) {
        return teamName(CountBasedLives.teamForLives(lives, TEAM_NAMES));
    }
}
