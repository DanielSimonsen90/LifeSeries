package net.mat0u5.lifeseries.seasons.season.customlife;

import net.minecraft.server.level.ServerPlayer;
import net.mat0u5.lifeseries.seasons.season.wildlife.wildcards.wildcard.superpowers.SuperpowerEvents;
import net.mat0u5.lifeseries.seasons.season.limitedlife.LimitedLifeLivesManager;
import net.mat0u5.lifeseries.seasons.twist.Twist;
import net.mat0u5.lifeseries.utils.interfaces.IPlayer;

/** Time scores never reuse the count-life scoreboard. */
final class CustomTimeLivesManager extends LimitedLifeLivesManager {
    @Override
    public void onPlayerLivesChanged(ServerPlayer player) {
        super.onPlayerLivesChanged(player);
        SuperpowerEvents.onPlayerLivesChanged(player);
    }

    CustomTimeLivesManager() {
        super("custom_life_time");
    }

    @Override
    public int getAddLivesResult(net.minecraft.server.level.ServerPlayer player, int amount) {
        Integer lives = getPlayerLives(player);
        if (lives != null && (long) lives + amount > Integer.MAX_VALUE) return Integer.MAX_VALUE;
        return super.getAddLivesResult(player, amount);
    }

    @Override
    protected int giftSeconds() {
        return ((CustomLife) net.mat0u5.lifeseries.LifeSeries.currentSeason).giftLifeAmount();
    }

    Twist binding(java.util.function.BooleanSupplier tickOffline) {
        var time = timeLives();
        time.restoreState("0");
        return new Twist() {
            @Override public String id() { return time.id(); }
            @Override public void activate() { time.activate(); }
            @Override public void deactivate() { time.deactivate(); }
            @Override public void pause() { time.pause(); }
            @Override public void resume() { time.resume(); }
            @Override public String saveState() { return time.saveState(); }
            @Override public void restoreState(String state) { time.restoreState(state); }

            @Override
            public void onSessionTick() {
                if (!LIVES_SYSTEM_DISABLED.get() && time.chargeSecond()) {
                    getAlivePlayers().forEach(player -> ((IPlayer) player).ls$removeLife());
                    if (tickOffline.getAsBoolean()) chargeOfflinePlayers();
                }
            }
        };
    }
}
