package net.mat0u5.lifeseries.seasons.season;

import net.minecraft.server.level.ServerPlayer;

import java.util.Map;
import java.util.UUID;

/** Manual control over the soulmate pairs of whatever currently runs the soulmate bond. */
public interface SoulmateControl {
    boolean hasSoulmate(ServerPlayer player);
    UUID getSoulmateUUID(UUID player);
    /** Every pair once. */
    Map<UUID, UUID> orderedSoulmates();
    void setSoulmate(ServerPlayer first, ServerPlayer second);
    void forceSoulmates(ServerPlayer first, ServerPlayer second);
    void preventSoulmates(ServerPlayer first, ServerPlayer second);
    void resetSoulmate(ServerPlayer player);
    void resetAllSoulmates();
    void rollSoulmates();
    void saveSoulmates();
}
