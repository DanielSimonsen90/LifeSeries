package net.mat0u5.lifeseries.seasons.season.wildlife.wildcards.wildcard.sponsors;

//? if >= 1.20.5
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;

/**
 * Snapshot of what a recipient has and needs at the moment a package is generated.
 * {@code carried} is the inventory and equipment, {@code stored} is the ender chest.
 */
record PlayerState(
        List<ItemStack> carried,
        List<ItemStack> stored,
        PlayerMemory memory,
        double healthRatio,
        boolean needsWater,
        boolean nearRideable
) {
    private static final Set<String> RIDEABLE = Set.of(
            "horse",
            "donkey",
            "mule",
            "skeleton_horse",
            "zombie_horse",
            "camel",
            "pig",
            "strider"
    );

    static PlayerState capture(ServerPlayer player, PlayerMemory memory, boolean recentHazard) {
        List<ItemStack> carried = new ArrayList<>();
        for (int i = 0; i < player.getInventory().getContainerSize(); i++) carried.add(player.getInventory().getItem(i));
        for (EquipmentSlot slot : EquipmentSlot.values()) carried.add(player.getItemBySlot(slot));

        List<ItemStack> stored = new ArrayList<>();
        for (int i = 0; i < player.getEnderChestInventory().getContainerSize(); i++) stored.add(player.getEnderChestInventory().getItem(i));

        boolean lacksWaterBucket = carried
                .stream()
                .noneMatch(stack -> id(stack).equals("minecraft:water_bucket"));
        boolean nearRideable = !player
                .level()
                .getEntities(player, player.getBoundingBox().inflate(16), entity -> RIDEABLE.contains(BuiltInRegistries.ENTITY_TYPE.getKey(entity.getType()).getPath()))
                .isEmpty();

        return new PlayerState(
                carried,
                stored,
                memory,
                player.getHealth() / player.getMaxHealth(),
                recentHazard && lacksWaterBucket,
                nearRideable
        );
    }

    static String id(ItemStack stack) {
        return BuiltInRegistries.ITEM
                .getKey(stack.getItem())
                .toString();
    }

    static boolean isFood(ItemStack stack) {
        //? if >= 1.20.5 {
        return stack.has(DataComponents.FOOD);
        //?} else {
        /*return stack.getItem().isEdible();
        *///?}
    }

    boolean hasFood() {
        return carried
                .stream()
                .anyMatch(stack -> !stack.isEmpty() && isFood(stack));
    }

    boolean carries(String item) { return count(item) > 0; }

    int count(String item) {
        return carried
                .stream()
                .filter(stack -> !stack.isEmpty() && id(stack).equals(item))
                .mapToInt(ItemStack::getCount)
                .sum();
    }
}
