package net.mat0u5.lifeseries.seasons.season.nicelife;

import net.minecraft.server.MinecraftServer;

/** Applies and releases the preset's precipitation settings through the current Minecraft API. */
final class NiceLifeWeather {
    private NiceLifeWeather() {}

    static void apply(MinecraftServer server, boolean snowDisabled) {
        set(server, snowDisabled ? 1000 : 0, snowDisabled ? 0 : 1000, !snowDisabled);
    }

    static void clear(MinecraftServer server) {
        set(server, 96000, 0, false);
    }

    private static void set(MinecraftServer server, int clearTicks, int rainTicks, boolean raining) {
        //? if <= 1.21.11 {
        /*server.overworld().setWeatherParameters(clearTicks, rainTicks, raining, false);
        *///?} else {
        server.setWeatherParameters(clearTicks, rainTicks, raining, false);
        //?}
    }
}
