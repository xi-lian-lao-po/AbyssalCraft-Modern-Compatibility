package com.hp.compat.mod_abyssalcraft_modern_compat;

import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.*;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.feature.*;
import net.minecraft.world.level.levelgen.feature.configurations.NoneFeatureConfiguration;

final class CoralSwamp extends Feature<NoneFeatureConfiguration> {
    private static final ResourceLocation SWAMP = ResourceLocation.fromNamespaceAndPath(Catalog.NS, "coralium_infested_swamp");
    CoralSwamp() { super(NoneFeatureConfiguration.CODEC); }

    @Override public boolean place(FeaturePlaceContext<NoneFeatureConfiguration> context) {
        var level = context.level();
        var origin = context.origin();
        var center = level.getHeightmapPos(Heightmap.Types.WORLD_SURFACE_WG, origin.offset(8, 0, 8));
        if (!level.getBiome(center).unwrapKey().map(key -> key.location().equals(SWAMP)).orElse(false)) return false;
        var random = context.random();
        boolean placed = false;
        int attempts = 3 + random.nextInt(6);
        if (SurfaceOres.CORALIUM.get()) {
            var ore = Vegetation.block("coraliumore").defaultBlockState();
            for (int i = 0; i < attempts; i++) {
                var pos = new BlockPos(origin.getX() + random.nextInt(16), 4 + random.nextInt(28), origin.getZ() + random.nextInt(16));
                var state = level.getBlockState(pos);
                if (state.is(Blocks.IRON_ORE) || state.is(Blocks.COAL_ORE)) placed |= level.setBlock(pos, ore, 2);
            }
            for (int i = 0; i < 9; i++) {
                var vein = SurfaceOres.ore("coraliumore", 4 + random.nextInt(2));
                var pos = new BlockPos(origin.getX() + random.nextInt(16), random.nextInt(63), origin.getZ() + random.nextInt(16));
                placed |= Feature.ORE.place(vein, level, context.chunkGenerator(), random, pos);
            }
        }
        if (SurfaceOres.LAKES.get()) {
            var corner = new BlockPos(origin.getX() + random.nextInt(16), random.nextInt(60), origin.getZ() + random.nextInt(16));
            if (random.nextInt(10) == 0) placed |= lake(level, random, corner, "antiwater");
        }
        return placed;
    }

    static boolean lake(WorldGenLevel level, RandomSource random, BlockPos corner, String fill) {
        while (corner.getY() > 5 && level.isEmptyBlock(corner)) corner = corner.below();
        if (corner.getY() <= 4) return false;
        corner = corner.below(4);
        var liquid = Vegetation.block(fill);
        boolean wasteland = !fill.equals("antiwater");
        boolean[] cavity = new boolean[2048];
        int lobes = 4 + random.nextInt(4);
        for (int n = 0; n < lobes; n++) {
            double sx = random.nextDouble() * 6 + 3;
            double sy = random.nextDouble() * 4 + 2;
            double sz = random.nextDouble() * 6 + 3;
            double cx = random.nextDouble() * (14 - sx) + 1 + sx / 2;
            double cy = random.nextDouble() * (4 - sy) + 2 + sy / 2;
            double cz = random.nextDouble() * (14 - sz) + 1 + sz / 2;
            for (int x = 1; x < 15; x++) for (int z = 1; z < 15; z++) for (int y = 1; y < 7; y++) {
                double dx = (x - cx) / (sx / 2), dy = (y - cy) / (sy / 2), dz = (z - cz) / (sz / 2);
                if (dx * dx + dy * dy + dz * dz < 1) cavity[x * 128 + z * 8 + y] = true;
            }
        }
        // 按完整湖壁判定渗漏，所有检查都在第一次挖空之前完成。
        for (int i = 0; i < cavity.length; i++) {
            int x = i >> 7, z = i >> 3 & 15, y = i & 7;
            if (cavity[i] || !(x < 15 && cavity[i + 128] || x > 0 && cavity[i - 128]
                    || z < 15 && cavity[i + 8] || z > 0 && cavity[i - 8]
                    || y < 7 && cavity[i + 1] || y > 0 && cavity[i - 1])) continue;
            var state = level.getBlockState(corner.offset(x, y, z));
            if (y >= 4 ? !state.getFluidState().isEmpty() : !state.isSolid() && (wasteland || !state.is(liquid))) return false;
        }
        for (int i = 0; i < cavity.length; i++) if (cavity[i]) {
            var pos = corner.offset(i >> 7, i & 7, i >> 3 & 15);
            level.setBlock(pos, (i & 7) >= 4 ? Blocks.AIR.defaultBlockState() : liquid.defaultBlockState(), 2);
        }
        for (int i = 0; i < cavity.length; i++) if (cavity[i] && (i & 7) >= 4) {
            var pos = corner.offset(i >> 7, i & 7, i >> 3 & 15);
            if (wasteland) {
                if (corner.getY() <= 32 && level.getBlockState(pos.below()).is(Vegetation.block("abystone")) && level.canSeeSky(pos))
                    level.setBlock(pos.below(), Vegetation.block("abylcorore").defaultBlockState(), 2);
            } else if (level.getBlockState(pos.below()).is(Blocks.DIRT) && level.canSeeSky(pos))
                level.setBlock(pos.below(), (level.getBiome(pos.below()).is(net.minecraft.world.level.biome.Biomes.MUSHROOM_FIELDS)
                        ? Blocks.MYCELIUM : Blocks.GRASS_BLOCK).defaultBlockState(), 2);
        }
        return true;
    }
}
