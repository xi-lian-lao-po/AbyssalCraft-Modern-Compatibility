package com.hp.compat.mod_abyssalcraft_modern_compat;

import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.*;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.feature.*;
import net.minecraft.world.level.levelgen.feature.configurations.NoneFeatureConfiguration;
import net.minecraftforge.common.ForgeConfigSpec;

final class DarklandsRuins extends Feature<NoneFeatureConfiguration> {
    private static final int[][] POOLS = {{5,6,8,9},{4,7},{0,1},{2,3},{0,1,2,3,4,5,6,7,8,9}};
    private static ForgeConfigSpec.BooleanValue enabled;
    private static ForgeConfigSpec.ConfigValue<List<? extends String>> excluded;
    private final BranchingTree tree = new BranchingTree(false);
    DarklandsRuins() { super(NoneFeatureConfiguration.CODEC); }
    static void configure(ForgeConfigSpec.Builder cfg) {
        enabled = cfg.define("generateDarklandsStructures", true);
        excluded = cfg.defineListAllowEmpty("structureDimensionBlacklist",List.<String>of(),
                e -> e instanceof String name && ResourceLocation.tryParse(name) != null);
    }
    private boolean matches(WorldGenLevel world, BlockPos center, int distance, BlockState expected) {
        return world.getBlockState(center) == expected && world.getBlockState(center.north(distance)) == expected
                && world.getBlockState(center.south(distance)) == expected && world.getBlockState(center.west(distance)) == expected
                && world.getBlockState(center.east(distance)) == expected;
    }
    @Override public boolean place(FeaturePlaceContext<NoneFeatureConfiguration> context) {
        var world = context.level();
        var rng = context.random();
        var origin = context.origin();
        if (!enabled.get() || !world.getLevel().dimensionType().natural()
                || excluded.get().contains(world.getLevel().dimension().location().toString())
                || !world.getBiome(origin.atY(0)).is(DarklandsFeatures.REGION)) return false;
        boolean placed = false;
        for (int n = 0; n < POOLS.length; n++) {
            var pool = POOLS[n];
            var at = world.getHeightmapPos(Heightmap.Types.WORLD_SURFACE_WG, origin.offset(rng.nextInt(16)+8,0,rng.nextInt(16)+8));
            int id = pool[rng.nextInt(pool.length)];
            while (at.getY()>2 && world.isEmptyBlock(at)) at = at.below();
            int distance = n==2 ? 5 : 3;
            if (!(n==3 && matches(world,at,distance,Vegetation.block("darkstone").defaultBlockState()))
                    && !matches(world,at,distance,Blocks.GRASS_BLOCK.defaultBlockState())) continue;
            if (rng.nextFloat() >= .03F) continue;
            DarklandsPattern.generate(id,world,rng,at);
            if (id==2 && rng.nextFloat() < .1) {
                world.setBlock(at.above(4),Blocks.DIRT.defaultBlockState(),2);
                tree.place(NoneFeatureConfiguration.INSTANCE,world,context.chunkGenerator(),rng,at.above(5));
            }
            placed = true;
        }
        return placed;
    }
}
