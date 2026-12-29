package net.mat0u5.lifeseries.seasons.season.wildlife.wildcards.wildcard.sponsors;

import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * The equipment a recipient has progressed to, from carried items, the ender chest and earlier gifts.
 * Stages: 1 leather/wood, 2 gold/stone/chainmail, 3 iron, 4 diamond, 5 netherite, 0 unranked.
 */
final class GearState {
    private static final int DIAMOND_STAGE = 4;
    private static final double WORN_DURABILITY = 0.15;

    private final Map<EquipmentSlot, SponsorRewards.ArmorGift> armor = new EnumMap<>(EquipmentSlot.class);
    private final Map<String, SponsorRewards.ToolGift> tools = new HashMap<>();
    private final Map<EquipmentSlot, SponsorRewards.ArmorGift> wornArmor = new EnumMap<>(EquipmentSlot.class);
    private final Map<String, SponsorRewards.ToolGift> wornTools = new HashMap<>();
    private int stage;

    static GearState of(PlayerState state) {
        GearState gear = new GearState();
        List<ItemStack> owned = new ArrayList<>(state.carried());
        owned.addAll(state.stored());

        owned.forEach(gear::remember);
        gear.dropCoveredWear();
        state.memory().armor
                .values()
                .forEach(gear::rememberArmor);
        state.memory().tools
                .values()
                .forEach(gear::rememberTool);
        return gear;
    }

    boolean allows(ItemStack stack) {
        SponsorRewards.ArmorGift armorGift = SponsorRewards.armorGift(stack);
        if (armorGift != null) return allowsArmor(armorGift);

        SponsorRewards.ToolGift toolGift = SponsorRewards.toolGift(stack);
        return toolGift == null || allowsTool(toolGift);
    }

    boolean replacesWorn(ItemStack stack) {
        SponsorRewards.ArmorGift armorGift = SponsorRewards.armorGift(stack);
        if (armorGift != null) return wornArmor.containsKey(armorGift.slot());

        SponsorRewards.ToolGift toolGift = SponsorRewards.toolGift(stack);
        return toolGift != null && wornTools.containsKey(toolGift.kind());
    }

    private boolean allowsArmor(SponsorRewards.ArmorGift gift) {
        if (isOutgrown(armorStage(gift))) return false;

        SponsorRewards.ArmorGift worn = wornArmor.get(gift.slot());
        if (worn == null) return gift.isUpgradeFrom(armor.get(gift.slot()));
        return armorStage(gift) >= armorStage(worn) && gift.defense() >= worn.defense();
    }

    private boolean allowsTool(SponsorRewards.ToolGift gift) {
        if (isOutgrown(toolStage(gift))) return false;

        SponsorRewards.ToolGift worn = wornTools.get(gift.kind());
        if (worn == null) return gift.isUpgradeFrom(tools.get(gift.kind()));
        return gift.rank() >= worn.rank();
    }

    private boolean isOutgrown(int giftStage) {
        return giftStage > 0 && giftStage < Math.min(stage, DIAMOND_STAGE);
    }

    private void remember(ItemStack stack) {
        boolean worn = stack.isDamageableItem()
                && stack.getMaxDamage() - stack.getDamageValue() <= stack.getMaxDamage() * WORN_DURABILITY;
        SponsorRewards.ArmorGift armorGift = SponsorRewards.armorGift(stack);
        SponsorRewards.ToolGift toolGift = SponsorRewards.toolGift(stack);

        if (!worn) {
            if (armorGift != null) rememberArmor(armorGift);
            if (toolGift != null) rememberTool(toolGift);
            return;
        }

        if (armorGift != null) {
            wornArmor.merge(armorGift.slot(), armorGift, (previous, next) -> next.isUpgradeFrom(previous) ? next : previous);
            stage = Math.max(stage, armorStage(armorGift));
        }
        if (toolGift != null) {
            wornTools.merge(toolGift.kind(), toolGift, (previous, next) -> next.isUpgradeFrom(previous) ? next : previous);
            stage = Math.max(stage, toolStage(toolGift));
        }
    }

    private void dropCoveredWear() {
        wornArmor
                .entrySet()
                .removeIf(entry -> armor.containsKey(entry.getKey()) && armorStage(armor.get(entry.getKey())) >= armorStage(entry.getValue()));
        wornTools
                .entrySet()
                .removeIf(entry -> tools.containsKey(entry.getKey()) && tools.get(entry.getKey()).rank() >= entry.getValue().rank());
    }

    private void rememberArmor(SponsorRewards.ArmorGift gift) {
        if (gift.isUpgradeFrom(armor.get(gift.slot()))) armor.put(gift.slot(), gift);
        stage = Math.max(stage, armorStage(gift));
    }

    private void rememberTool(SponsorRewards.ToolGift gift) {
        if (gift.isUpgradeFrom(tools.get(gift.kind()))) tools.put(gift.kind(), gift);
        stage = Math.max(stage, toolStage(gift));
    }

    private static int armorStage(SponsorRewards.ArmorGift gift) {
        switch (gift.material()) {
            case 1: return 1;
            case 2: return 2;
            case 3: return 2;
            case 4: return 3;
            case 5: return 4;
            case 6: return 5;
            default: return 0;
        }
    }

    // Bows, shields and tridents have no material, so they never count towards the stage
    private static int toolStage(SponsorRewards.ToolGift gift) {
        return gift.kind().contains(":") ? 0 : gift.rank();
    }
}
