package net.mat0u5.lifeseries.entity.triviabot.server.trivia;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;

/** Where a Trivia Bot reward leaves from and who it is thrown to. */
public record RewardDrop(
        ServerLevel level,
        Vec3 position,
        Vec3 velocity,
        ServerPlayer recipient
) {}
