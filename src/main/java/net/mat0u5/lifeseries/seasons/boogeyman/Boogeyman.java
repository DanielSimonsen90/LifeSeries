package net.mat0u5.lifeseries.seasons.boogeyman;

import net.mat0u5.lifeseries.utils.player.PlayerUtils;
import net.mat0u5.matlib.utils.other.Time;
import net.minecraft.server.level.ServerPlayer;

import java.util.UUID;

import static net.mat0u5.lifeseries.LifeSeries.seasonConfig;

public class Boogeyman {
    public UUID uuid;
    public String name;
    public boolean cured = false;
    public boolean failed = false;
    public boolean died = false;
    public Time timeBoogeyman = Time.zero();
    public int killsNeeded;
    public long gardenDeadline=-1;
    public boolean gardenWarned;

    public Boogeyman(ServerPlayer player) {
        this(player.getUUID(), player.getScoreboardName());
    }

    public Boogeyman(UUID uuid, String name) {
        this.uuid = uuid;
        this.name = name;
        resetKills();
    }

    public ServerPlayer getPlayer() {
        return PlayerUtils.getPlayer(uuid);
    }

    public void tick() {
        timeBoogeyman.tick();
    }

    public void onKill() {
        killsNeeded--;
    }
    public void resetKills() {
        killsNeeded = Math.abs(seasonConfig.BOOGEYMAN_KILLS_NEEDED.get());
    }
    public boolean shouldCure() {
        return killsNeeded <= 0;
    }
}
