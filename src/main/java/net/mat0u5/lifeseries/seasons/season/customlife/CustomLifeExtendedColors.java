package net.mat0u5.lifeseries.seasons.season.customlife;

import net.mat0u5.lifeseries.seasons.twist.TwistIds;
import net.mat0u5.lifeseries.seasons.season.finallife.FinalLifeLivesManager;
import net.mat0u5.lifeseries.seasons.twist.CountBasedLives;
import net.mat0u5.lifeseries.seasons.twist.Twist;
import net.mat0u5.lifeseries.seasons.twist.TwistActivationContext;
import net.mat0u5.lifeseries.seasons.util.LivesManager;
import net.mat0u5.matlib.utils.player.TeamUtils;

import java.util.List;

/** Colors players by their share of the starting lives, using Final Life's six name colors. */
final class CustomLifeExtendedColors implements Twist {
    static final String ID = TwistIds.FINAL_LIFE_PROGRESSION;
    private static final String TEAM_PREFIX = "cl_final_";
    private final CustomLife season;
    private static final List<LivesManager.LivesTeam> TIERS = new FinalLifeLivesManager().getDefaultTeams();
    private static final int TIER_COUNT = 6;
    private static final List<String> TEAM_NAMES = TIERS.stream().map(LivesManager.LivesTeam::name).toList();

    CustomLifeExtendedColors(CustomLife season) {
        this.season = season;
    }

    @Override public String id() {
        return ID;
    }

    @Override public void activate(TwistActivationContext context) {
        season.extendedColors = this;
        context.own(() -> {
            season.extendedColors = null;
            season.reloadAllPlayerTeams();
            TIERS.forEach(team -> TeamUtils.deleteTeam(teamName(team.name())));
        });
        for (var team : TIERS) TeamUtils.createTeam(teamName(team.name()), team.displayName(), team.color());
        season.reloadAllPlayerTeams();
    }

    private static String teamName(String normal) {
        return TEAM_PREFIX + normal.substring("lives_".length());
    }

    String teamForLives(Integer lives, int maxLives) {
        Integer tier = lives == null ? null : CountBasedLives.tierForShare(lives, maxLives, TIER_COUNT);
        return teamName(CountBasedLives.teamForLives(tier, TEAM_NAMES));
    }
}
