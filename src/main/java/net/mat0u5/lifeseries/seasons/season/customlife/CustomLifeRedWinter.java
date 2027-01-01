package net.mat0u5.lifeseries.seasons.season.customlife;

import net.mat0u5.lifeseries.seasons.twist.TwistIds;
import net.mat0u5.lifeseries.seasons.season.Season;
import net.mat0u5.lifeseries.seasons.season.nicelife.NiceLife;
import net.mat0u5.lifeseries.seasons.twist.Twist;
import net.mat0u5.lifeseries.seasons.twist.TwistActivationContext;
import net.mat0u5.lifeseries.utils.player.PlayerUtils;
import net.minecraft.world.phys.Vec3;

/** Applies the Red Winter visual and snowfall rules while every remaining player is red. */
final class CustomLifeRedWinter implements Twist {
    static final String ID = TwistIds.RED_WINTER;
    private final CustomLife season;
    private Sky previous;

    CustomLifeRedWinter(CustomLife season) {
        this.season = season;
    }

    @Override public String id() { return ID; }

    @Override public void activate(TwistActivationContext context) {
        season.redWinter = this;
        context.own(() -> {
            pause();
            season.redWinter = null;
        });
    }

    @Override public void onSessionTick() {
        var players = PlayerUtils.getAllFunctioningPlayers().stream()
                .filter(player -> season.livesManager.getPlayerLives(player) != null && season.livesManager.isAlive(player))
                .toList();
        boolean allRed = !players.isEmpty() && players.stream().allMatch(player -> season.livesManager.isOnLastLife(player, false));
        if (allRed && !active()) {
            previous = new Sky(Season.skyColor, Season.skyColorSetMode, Season.fogColor, Season.fogColorSetMode,
                    Season.cloudColor, Season.cloudColorSetMode);
            new Sky(NiceLife.RED_WINTER_SKY, false, NiceLife.RED_WINTER_FOG, false,
                    NiceLife.RED_WINTER_CLOUDS, true).apply();
        } else if (!allRed) {
            pause();
        }
    }

    @Override public void pause() {
        if (previous != null) {
            previous.apply();
            previous = null;
        }
    }

    boolean active() { return previous != null; }

    private record Sky(Vec3 sky, boolean skyMode, Vec3 fog, boolean fogMode, Vec3 cloud, boolean cloudMode) {
        void apply() {
            Season.setSkyColor(sky, skyMode);
            Season.setFogColor(fog, fogMode);
            Season.setCloudColor(cloud, cloudMode);
        }
    }
}
