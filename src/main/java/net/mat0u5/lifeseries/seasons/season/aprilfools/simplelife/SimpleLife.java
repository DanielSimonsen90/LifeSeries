package net.mat0u5.lifeseries.seasons.season.aprilfools.simplelife;

import net.mat0u5.lifeseries.config.SeasonConfig;
import net.mat0u5.lifeseries.seasons.season.Seasons;
import net.mat0u5.lifeseries.seasons.season.thirdlife.ThirdLife;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;

public class SimpleLife extends ThirdLife {
    private final SimpleTraders traders = new SimpleTraders("SimpleLifeTrader", false);

    @Override public Seasons getSeason() {
        return Seasons.SIMPLE_LIFE;
    }

    @Override public SeasonConfig createConfig() {
        return new SimpleLifeConfig();
    }

    @Override public void tickSessionOn(MinecraftServer server) {
        super.tickSessionOn(server);
        traders.tick(server);
    }

    public boolean trySpawnTrader(ServerLevel level) {
        return traders.trySpawnTrader(level);
    }
}
