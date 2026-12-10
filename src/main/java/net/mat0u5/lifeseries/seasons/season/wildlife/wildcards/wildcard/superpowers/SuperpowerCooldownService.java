package net.mat0u5.lifeseries.seasons.season.wildlife.wildcards.wildcard.superpowers;

import net.minecraft.server.MinecraftServer;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * Authoritative gameplay clock. One real server tick advances 50 logical
 * milliseconds, independent of wall time, daylight changes and dimensions.
 * All access is on the server thread. Milliseconds keep existing duration
 * configuration and HUD formatting compatible.
 */
public final class SuperpowerCooldownService {
    private record Key(UUID player, Superpowers power, String channel) {}
    private static final Map<Key, Long> deadlines = new HashMap<>();
    private static MinecraftServer server;
    private static long ticks;
    private SuperpowerCooldownService() {}

    public static void startServer(MinecraftServer current) {
        server = current;
        ticks = 1; // Zero remains the sentinel for an inactive deadline.
        deadlines.clear();
    }

    public static void tick(MinecraftServer current, boolean frozen) {
        if (server != current) startServer(current);
        if (!frozen) ticks++;
    }

    public static void stop(MinecraftServer current) {
        if (server != current) return;
        deadlines.clear();
        ticks = 0;
        server = null;
    }

    public static long now() { return ticks * 50L; }

    public static long deadline(long durationMillis) {
        if (durationMillis <= 0) return 0L;
        return now() + ((durationMillis + 49L) / 50L) * 50L;
    }

    public static long remaining(long deadline) {
        return Math.max(0L, deadline - now());
    }

    public static boolean isSyncTick() { return ticks % 10 == 0; }

    public static long start(UUID player, Superpowers power, String channel, long durationMillis) {
        long end = deadline(durationMillis);
        deadlines.put(new Key(player, power, channel), end);
        return end;
    }

    public static long getDeadline(UUID player, Superpowers power, String channel) {
        return deadlines.getOrDefault(new Key(player, power, channel), 0L);
    }

    public static void reset(UUID player, Superpowers power, String channel) {
        deadlines.remove(new Key(player, power, channel));
    }
}
