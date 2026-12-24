package com.hp.compat.mod_abyssalcraft_modern_compat;

import java.util.Map;
import net.minecraft.core.*;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.*;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.*;

final class CityMarkers {
    static void apply(WorldGenLevel world, RandomSource rng, String name, Rotation turn, Map<BlockPos, String> markers) {
        boolean treasure = false;
        for (var entry : markers.entrySet()) {
            BlockPos at = entry.getKey();
            String marker = entry.getValue();
            if (marker.startsWith("crate") || marker.equals("chest")) {
                world.setBlock(at, Vegetation.block("crate").defaultBlockState(), 2);
                if (world.getBlockEntity(at) instanceof Storage.Box box) {
                    String table = name;
                    if (marker.startsWith("crate")) {
                        boolean special = !treasure && world.getRandom().nextInt(5) == 0;
                        treasure |= special;
                        table = special ? "storage_treasure" : "storage_junk";
                    }
                    box.setLootTable(ResourceLocation.parse(CityLoot.key(table)), world.getRandom().nextLong());
                    box.setChanged();
                }
            } else if (marker.startsWith("statue_")) {
                Direction face = switch (marker) {
                    case "statue_left" -> Direction.EAST;
                    case "statue_right" -> Direction.WEST;
                    default -> Direction.SOUTH;
                };
                world.setBlock(at, Blocks.AIR.defaultBlockState(), 2);
                var statue = Vegetation.block(Catalog.LEGACY.get("statue/" + rng.nextInt(7)));
                world.setBlock(at.below(), statue.defaultBlockState().setValue(HorizontalDirectionalBlock.FACING,
                        turn.rotate(face)), 2);
            } else if (marker.startsWith("crystal")) {
                Block block;
                if (!rng.nextBoolean()) block = Blocks.AIR;
                else if (rng.nextInt(100) == 0) block = Vegetation.block("psdl");
                else {
                    int meta = rng.nextInt(28);
                    String key = meta < 16 ? "crystalcluster/" + meta : "crystalcluster2/" + (meta - 16);
                    block = Vegetation.block(Catalog.LEGACY.get(key));
                }
                world.setBlock(at, block.defaultBlockState(), 2);
            } else if (marker.equals("pedestal")) {
                var block = Vegetation.block(Catalog.LEGACY.get("tieredenergypedestal/" + rng.nextInt(4)));
                world.setBlock(at, block.defaultBlockState(), 2);
            } else if (marker.equals("remnant")) {
                world.setBlock(at, Blocks.AIR.defaultBlockState(), 2);
                int job = switch (name) {
                    case "bar" -> rng.nextBoolean() ? 4 : 0;
                    case "blacksmith" -> rng.nextInt(3) == 0 ? 6 : 3;
                    case "church" -> 2;
                    case "farmhouse" -> 4;
                    case "house" -> rng.nextBoolean() ? 5 : 0;
                    case "library" -> 1;
                    default -> 0;
                };
                resident(world, at, job);
            }
        }
    }

    private static void resident(WorldGenLevel world, BlockPos at, int job) {
        var type = EntityType.byString(Catalog.PREFIX + "remnant").orElse(null);
        if (type == null || !(type.create(world.getLevel()) instanceof Mob mob)) return;
        mob.moveTo(at, 0, 0);
        mob.finalizeSpawn(world, world.getCurrentDifficultyAt(at), MobSpawnType.STRUCTURE, null, null);
        var data = mob.saveWithoutId(new CompoundTag());
        data.putInt("Profession", job);
        mob.load(data);
        world.addFreshEntity(mob);
    }
}
