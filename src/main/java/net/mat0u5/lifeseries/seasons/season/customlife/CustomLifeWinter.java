package net.mat0u5.lifeseries.seasons.season.customlife;

import net.mat0u5.lifeseries.seasons.twist.TwistIds;
import com.google.gson.Gson;
import net.mat0u5.lifeseries.seasons.season.nicelife.NiceLifeConfig;
import net.mat0u5.lifeseries.network.packets.simple.SimplePackets;
import net.mat0u5.lifeseries.seasons.season.nicelife.NiceLife;
import net.mat0u5.lifeseries.seasons.twist.SnowfallRules;
import net.mat0u5.lifeseries.seasons.twist.Twist;
import net.mat0u5.lifeseries.seasons.twist.TwistActivationContext;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;

import static net.mat0u5.matlib.MatLib.server;

/** Owns precipitation while the session runs and keeps accumulation on the session clock. */
final class CustomLifeWinter implements Twist {
    static final String ID = TwistIds.WINTER_PROGRESSION;
    private static final Gson GSON = new Gson();
    private final CustomLife season;
    private TwistActivationContext context;
    private long startedAt = -1;
    private int interval;
    private SnowfallRules.Sampling sampling;
    private Weather previous;

    CustomLifeWinter(CustomLife season) {
        this.season = season;
    }

    @Override public String id() { return ID; }

    @Override public void activate(TwistActivationContext activation) {
        context = activation;
        season.winter = this;
        context.own(() -> {
            pause();
            season.winter = null;
        });
        if (startedAt < 0) startedAt = context.clock().elapsedTicks();
        interval = interval();
        updateSampling(context.clock().elapsedTicks() - startedAt);
        resume();
    }

    @Override public void resume() {
        if (previous == null) previous = Weather.capture(server);
        new Weather(0, 1000, 1000, true, false).apply(server);
        SimplePackets.CUSTOM_LIFE_WINTER.sendToAllClients(true);
    }

    @Override public void pause() {
        if (previous == null) return;
        previous.apply(server);
        previous = null;
        SimplePackets.CUSTOM_LIFE_WINTER.sendToAllClients(false);
    }

    @Override public void onSessionTick() {
        long elapsed = context.clock().elapsedTicks() - startedAt;
        updateSampling(elapsed);
        if (elapsed % 200 == 0) new Weather(0, 1000, 1000, true, false).apply(server);
    }

    boolean active() { return previous != null; }

    void tickChunk(ServerLevel level, ChunkPos chunk, int randomTicks) {
        if (!active() || level.dimension() != Level.OVERWORLD) return;
        int layerLimit = layerLimit(context.clock().elapsedTicks() - startedAt);
        for (int i = 0; i < randomTicks; i++) {
            for (int attempt = 0; attempt < sampling.attempts(); attempt++) {
                if (level.getRandom().nextDouble() <= sampling.chancePerAttempt()) {
                    var pos = level.getBlockRandomPos(chunk.getMinBlockX(), 0, chunk.getMinBlockZ(), 15);
                    NiceLife.applyPrecipitation(level, pos, layerLimit, NiceLife.LIGHT_MELTS_SNOW.get());
                }
            }
        }
    }

    private void updateSampling(long elapsed) {
        sampling = SnowfallRules.sample(280.0 / interval, season.redWinterActive(), layerLimit(elapsed));
    }

    private int layerLimit(long elapsed) {
        return 1 + (int) (Math.max(0, elapsed) / interval % 8);
    }

    private static int interval() {
        long ticks = 20L * NiceLifeConfig.get().SNOW_LAYER_INCREMENT_DELAY.get();
        return (int) Math.max(1, Math.min(ticks, Integer.MAX_VALUE));
    }

    @Override public String saveState() { return GSON.toJson(new State(startedAt, previous)); }

    @Override public void restoreState(String data) {
        var saved = GSON.fromJson(data, State.class);
        startedAt = saved.startedAt();
        previous = saved.weather();
    }

    private record State(long startedAt, Weather weather) {}

    private record Weather(int clear, int rain, int thunder, boolean raining, boolean thundering) {
        static Weather capture(MinecraftServer server) {
            //? if <= 1.21.11 {
            /*var weather = server.getWorldData().overworldData();
            *///?} else {
            var weather = server.getWeatherData();
            //?}
            return new Weather(weather.getClearWeatherTime(), weather.getRainTime(), weather.getThunderTime(),
                    weather.isRaining(), weather.isThundering());
        }

        void apply(MinecraftServer server) {
            //? if <= 1.21.11 {
            /*var weather = server.getWorldData().overworldData();
            *///?} else {
            var weather = server.getWeatherData();
            //?}
            weather.setClearWeatherTime(clear);
            weather.setRainTime(rain);
            weather.setThunderTime(thunder);
            weather.setRaining(raining);
            weather.setThundering(thundering);
        }
    }
}
