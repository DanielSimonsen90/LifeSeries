package net.mat0u5.lifeseries.seasons.season.wildlife.wildcards.wildcard.sponsors;

import net.minecraft.server.level.ServerPlayer;

import java.util.Random;

record SponsorRequest(
        SponsorConfig config,
        SponsorConfig.Sponsor sponsor,
        SponsorConfig.Tier tier,
        SponsorConfig.Tier rewardTier,
        ServerPlayer player,
        PlayerState state,
        Random random,
        int lives,
        int phase,
        boolean guaranteeThemed
) {}
