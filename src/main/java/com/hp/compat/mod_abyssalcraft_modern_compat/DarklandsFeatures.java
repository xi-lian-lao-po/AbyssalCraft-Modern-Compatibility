package com.hp.compat.mod_abyssalcraft_modern_compat;

import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.feature.*;
import net.minecraft.world.level.levelgen.feature.configurations.NoneFeatureConfiguration;

final class DarklandsFeatures extends Feature<NoneFeatureConfiguration> {
    static final TagKey<Biome> REGION = TagKey.create(Registries.BIOME, ResourceLocation.fromNamespaceAndPath(Catalog.NS, "darklands"));
    private final boolean forest;
    private final BranchingTree oak = new BranchingTree(false);
    DarklandsFeatures(boolean forest) {
        super(NoneFeatureConfiguration.CODEC);
        this.forest = forest;
    }

    @Override public boolean place(FeaturePlaceContext<NoneFeatureConfiguration> context) {
        var level = context.level();
        var random = context.random();
        BlockPos origin = context.origin();
        var center = level.getHeightmapPos(Heightmap.Types.WORLD_SURFACE_WG, origin.offset(8, 0, 8));
        var biome = level.getBiome(center);
        if (!biome.is(REGION)) return false;
        String id = biome.unwrapKey().orElseThrow().location().getPath();
        if (forest) {
            if (id.equals("darklands_mountains")) return false;
            int tries = switch (id) {
                case "darklands_forest" -> 10;
                case "darklands" -> 3;
                default -> 1;
            };
            boolean placed = false;
            for (int i = 0; i < tries; i++) {
                boolean generate = switch (id) {
                    case "darklands_forest" -> true;
                    case "darklands" -> random.nextInt(3) != 0 && random.nextInt(5) == 0;
                    default -> random.nextInt(5) != 0 && random.nextInt(10) == 0;
                };
                if (!generate) continue;
                BlockPos root = level.getHeightmapPos(Heightmap.Types.WORLD_SURFACE_WG,
                        origin.offset(random.nextInt(16), 0, random.nextInt(16)));
                if (level.getBiome(root).is(REGION))
                    placed |= oak.place(NoneFeatureConfiguration.INSTANCE, level, context.chunkGenerator(), random, root);
            }
            return placed;
        }
        boolean placed = false;
        if (SurfaceOres.ABYSSALNITE.get()) {
            int veins = 3 + random.nextInt(6);
            for (int i = 0; i < veins; i++) {
                var ore = SurfaceOres.ore("abyore", 1 + random.nextInt(3));
                var pos = new BlockPos(origin.getX() + random.nextInt(16), 4 + random.nextInt(28), origin.getZ() + random.nextInt(16));
                placed |= Feature.ORE.place(ore, level, context.chunkGenerator(), random, pos);
            }
        }
        if (id.equals("darklands_mountains")) {
            // 旧区段以 16 对齐，段底不低于 60 的第一个区段从 Y=64 起。
            var chunk = level.getChunk(origin);
            var stone = Vegetation.block("darkstone").defaultBlockState();
            var mountain = biome.unwrapKey().orElseThrow();
            boolean[] columns = new boolean[256];
            for (int x = 0; x < 16; x++) for (int z = 0; z < 16; z++) {
                var top = level.getHeightmapPos(Heightmap.Types.WORLD_SURFACE_WG, origin.offset(x, 0, z)).below();
                columns[x * 16 + z] = level.getBiome(top).is(mountain);
            }
            for (int sy = Math.max(4, chunk.getMinSection()); sy < chunk.getMaxSection(); sy++) {
                var section = chunk.getSection(chunk.getSectionIndexFromSectionY(sy));
                if (!section.maybeHas(state -> state.is(Blocks.STONE))) continue;
                for (int x = 0; x < 16; x++) for (int z = 0; z < 16; z++) {
                    if (!columns[x * 16 + z]) continue;
                    for (int y = 0; y < 16; y++) if (section.getBlockState(x, y, z).is(Blocks.STONE)) {
                        section.setBlockState(x, y, z, stone);
                        placed = true;
                    }
                }
            }
            for (int x = 0; x < 16; x++) for (int z = 0; z < 16; z++) {
                var surface = level.getHeightmapPos(Heightmap.Types.WORLD_SURFACE_WG, origin.offset(x, 0, z)).below();
                if (!columns[x * 16 + z]) continue;
                for (int depth = 0; depth < 4; depth++) {
                    BlockPos pos = surface.below(depth);
                    var state = level.getBlockState(pos);
                    if (!state.is(Blocks.GRASS_BLOCK) && !state.is(Blocks.DIRT) && !state.is(Blocks.STONE) && !state.is(stone.getBlock())) break;
                    level.setBlock(pos, Vegetation.block("darkstone").defaultBlockState(), 2);
                    placed = true;
                }
            }
        } else {
            int size = id.equals("darklands") || id.equals("darklands_forest") ? 20 : 32;
            var vein = SurfaceOres.ore("darkstone", size);
            for (int i = 0; i < 7; i++) {
                BlockPos pos = new BlockPos(origin.getX() + random.nextInt(16), random.nextInt(64), origin.getZ() + random.nextInt(16));
                placed |= Feature.ORE.place(vein, level, context.chunkGenerator(), random, pos);
            }
        }
        return placed;
    }
}
