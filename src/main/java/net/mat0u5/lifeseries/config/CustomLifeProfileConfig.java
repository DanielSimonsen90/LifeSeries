package net.mat0u5.lifeseries.config;

import net.mat0u5.lifeseries.LifeSeries;
import net.mat0u5.lifeseries.seasons.twist.CustomLifeProfileStore;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.storage.LevelResource;

import java.io.IOException;
import java.util.Objects;

/** Binds desired profile configuration to the currently open world. */
public final class CustomLifeProfileConfig {
    private static MinecraftServer owner;
    private static CustomLifeProfileStore store;

    private CustomLifeProfileConfig() {}

    public static void open(MinecraftServer server) {
        owner = Objects.requireNonNull(server);
        var path = server.getWorldPath(LevelResource.ROOT).resolve("lifeseries")
                .resolve("custom-life-profile.properties");
        store = new CustomLifeProfileStore(path);
        try {
            store.load();
        } catch (IOException failure) {
            LifeSeries.LOGGER.error("Could not read Custom Life profile from {}", path, failure);
        }
    }

    /** Access from the server thread. The caller owns validation and live application. */
    public static CustomLifeProfileStore store(MinecraftServer server) {
        if (store == null || owner != server) throw new IllegalStateException("No Custom Life profile store for this world");
        return store;
    }

    public static void close(MinecraftServer server) {
        if (owner == server) {
            owner = null;
            store = null;
        }
    }
}
