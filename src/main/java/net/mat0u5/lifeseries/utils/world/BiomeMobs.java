package net.mat0u5.lifeseries.utils.world;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.level.biome.MobSpawnSettings;

//? if >= 26.3
import net.minecraft.world.attribute.EnvironmentAttributes;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;

//? if <= 26.1 {
/*import net.minecraft.world.entity.EntityType;
*///?} else {
import net.minecraft.world.entity.EntityTypes;
//?}

public class BiomeMobs {
    private static final List<MobCategory> PASSIVE_CATEGORIES = List.of(
            MobCategory.CREATURE,
            MobCategory.AMBIENT,
            MobCategory.AXOLOTLS,
            MobCategory.WATER_CREATURE,
            MobCategory.WATER_AMBIENT,
            MobCategory.UNDERGROUND_WATER_CREATURE
    );
    private static final Set<EntityType<?>> NEUTRAL_MONSTERS = Set.of(
            EntityTypes.ENDERMAN,
            EntityTypes.SPIDER,
            EntityTypes.CAVE_SPIDER,
            EntityTypes.PIGLIN,
            EntityTypes.ZOMBIFIED_PIGLIN
    );

    /**
     * Lists the passive and neutral mobs that naturally spawn in the biome at the given position.
     * Mobs which only come from structures, nests or other special spawning are not included.
     *
     * @param level the level to look up the biome in
     * @param pos the position whose biome is used
     * @return the distinct entity types - empty if the biome has no passive or neutral spawns
     */
    public static List<EntityType<?>> getPassiveAndNeutral(ServerLevel level, BlockPos pos) {
        List<EntityType<?>> result = new ArrayList<>();
        for (MobCategory category : PASSIVE_CATEGORIES) {
            result.addAll(getSpawns(level, pos, category));
        }
        for (EntityType<?> type : getSpawns(level, pos, MobCategory.MONSTER)) {
            if (NEUTRAL_MONSTERS.contains(type)) result.add(type);
        }
        return result
                .stream()
                .distinct()
                .toList();
    }

    private static List<EntityType<?>> getSpawns(ServerLevel level, BlockPos pos, MobCategory category) {
        List<EntityType<?>> result = new ArrayList<>();
        //? if >= 26.3 {
        MobSpawnSettings settings = level.environmentAttributes().getValue(EnvironmentAttributes.NATURAL_MOB_SPAWNS, pos);
        for (var spawn : settings.getMobsToSpawn(category).unwrap()) {
            result.add(spawn.value().type());
        }
        //?} else if >= 1.21.5 {
        /*MobSpawnSettings settings = level.getBiome(pos).value().getMobSettings();
        for (var spawn : settings.getMobs(category).unwrap()) {
            result.add(spawn.value().type());
        }
        *///?} else {
        /*MobSpawnSettings settings = level.getBiome(pos).value().getMobSettings();
        for (var spawn : settings.getMobs(category).unwrap()) {
            result.add(spawn.type);
        }
        *///?}
        return result;
    }
}
