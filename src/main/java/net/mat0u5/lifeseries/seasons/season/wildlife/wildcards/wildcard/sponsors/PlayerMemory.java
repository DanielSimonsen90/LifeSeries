package net.mat0u5.lifeseries.seasons.season.wildlife.wildcards.wildcard.sponsors;

import net.minecraft.world.entity.EquipmentSlot;

import java.util.HashMap;
import java.util.Map;

final class PlayerMemory {
    public final Map<String, Integer> beliefs = new HashMap<>();
    public final Map<EquipmentSlot, SponsorRewards.ArmorGift> armor = new HashMap<>();
    public final Map<String, SponsorRewards.ToolGift> tools = new HashMap<>();
    public final Map<String, Integer> placedBlocks = new HashMap<>();
    public boolean usesRedstone;
}
