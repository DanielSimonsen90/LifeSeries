package net.mat0u5.lifeseries.utils.world;

import net.mat0u5.lifeseries.utils.other.TaskScheduler;

import static net.mat0u5.matlib.MatLib.server;

/** Shared access to the vanilla server rate for Wild Life and its powers. */
public final class WorldTickRate {
    private WorldTickRate() {}

    public static float current() {
        //? if >= 1.20.3 {
        if (server != null) return server.tickRateManager().tickrate();
        //?}
        return 20;
    }

    public static void set(float rate) {
        //? if >= 1.20.3 {
        if (server != null) server.tickRateManager().setTickRate(rate);
        //?}
    }

    public static void rampTo(float rate, int ticks) {
        //? if >= 1.20.3 {
        if (server == null) return;
        var rateManager = server.tickRateManager();
        float start = rateManager.tickrate();
        float step = (rate - start) / ticks;
        for (int tick = 0; tick < ticks; tick++) {
            float nextRate = start + step * tick;
            TaskScheduler.scheduleTask(tick, () -> rateManager.setTickRate(nextRate));
        }
        TaskScheduler.scheduleTask(ticks + 1, () -> rateManager.setTickRate(rate));
        //?}
    }
}
