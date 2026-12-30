package net.mat0u5.lifeseries.utils.world;

import net.mat0u5.lifeseries.seasons.twist.TickRateArbiter;
import net.mat0u5.lifeseries.utils.other.TaskScheduler;
import net.minecraft.server.MinecraftServer;

import static net.mat0u5.matlib.MatLib.server;

/** Shared access to the vanilla server rate for Wild Life and its powers. */
public final class WorldTickRate {
    private static MinecraftServer owner;
    private static TickRateArbiter arbiter;

    private WorldTickRate() {}

    public static float current() {
        //? if >= 1.20.3 {
        if (server != null) return server.tickRateManager().tickrate();
        //?}
        return 20;
    }

    public static float baseline() {
        TickRateArbiter control = arbiterForServer();
        return control == null ? current() : (float) control.baseline();
    }

    private static TickRateArbiter arbiterForServer() {
        if (server == null) return null;
        if (owner != server) {
            MinecraftServer runningServer = server;
            owner = runningServer;
            arbiter = new TickRateArbiter(WorldTickRate::current, rate -> {
                //? if >= 1.20.3 {
                if (server == runningServer) runningServer.tickRateManager().setTickRate((float) rate);
                //?}
            }, (delay, callback) -> TaskScheduler.scheduleTask(delay, () -> {
                if (server == runningServer) callback.run();
            }));
        }
        return arbiter;
    }

    public static void set(float rate) {
        TickRateArbiter control = arbiterForServer();
        if (control != null) control.setBaseline(rate);
    }

    public static void rampTo(float rate, int ticks) {
        TickRateArbiter control = arbiterForServer();
        if (control != null) control.rampBaseline(rate, ticks);
    }

    public static void temporarilySet(float rate, int rampTicks, int duration, Runnable onReturn) {
        TickRateArbiter control = arbiterForServer();
        if (control != null) control.temporarilySet(rate, rampTicks, duration, onReturn);
    }

    public static void endTemporarySpeed() {
        if (owner == server && arbiter != null) arbiter.endOverrides();
    }

    public static boolean hasTemporarySpeed() {
        return owner == server && arbiter != null && arbiter.hasTemporarySpeed();
    }

    public static void reset() {
        if (owner == server && arbiter != null) arbiter.reset(20);
        owner = null;
        arbiter = null;
    }
}
