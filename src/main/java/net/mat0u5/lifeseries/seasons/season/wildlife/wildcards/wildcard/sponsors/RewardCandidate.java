package net.mat0u5.lifeseries.seasons.season.wildlife.wildcards.wildcard.sponsors;

import net.minecraft.world.item.ItemStack;

record RewardCandidate(
        SponsorConfig.Reward reward,
        ItemStack sample,
        double weight,
        boolean themed,
        boolean gear
) {}
