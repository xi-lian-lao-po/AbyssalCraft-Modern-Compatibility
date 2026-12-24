package com.hp.compat.mod_abyssalcraft_modern_compat;

import java.util.LinkedHashMap;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.feature.*;
import net.minecraft.world.level.levelgen.feature.configurations.NoneFeatureConfiguration;
import static com.hp.compat.mod_abyssalcraft_modern_compat.Vegetation.block;

final class BranchingTree extends Feature<NoneFeatureConfiguration> {
    private final boolean dread;
    BranchingTree(boolean dread) {
        super(NoneFeatureConfiguration.CODEC);
        this.dread = dread;
    }
    private BlockState timber(RandomSource random, boolean branch) {
        Block log = block(dread ? "dreadlog" : random.nextInt(10) == 0 ? "dltlog2" : "dltlog");
        return log.defaultBlockState().setValue(Construction.BARK, branch);
    }

    @Override public boolean place(FeaturePlaceContext<NoneFeatureConfiguration> context) {
        WorldGenLevel world = context.level();
        BlockPos root = context.origin();
        RandomSource random = context.random();
        int height = random.nextInt(3) + 9;
        int drop = random.nextInt(3);
        int branches = random.nextInt(8) + 4;
        if (root.getY() + height + 2 >= world.getMaxBuildHeight() || root.getY() <= world.getMinBuildHeight()) return false;
        BlockState soil = world.getBlockState(root.below());
        boolean red = soil.is(block("dreadgrass")) || soil.is(block("dreadlandsdirt")) || soil.is(block("dreadstone"));
        if (!(dread && red) && !soil.is(Blocks.DIRT) && !soil.is(Blocks.GRASS_BLOCK)
                && !soil.is(Blocks.PODZOL) && !soil.is(Blocks.COARSE_DIRT) && !soil.is(Blocks.MYCELIUM)) return false;
        BlockState leaf = block(dread ? "dreadleaves" : "dltleaves").defaultBlockState().setValue(LeavesBlock.DISTANCE, 1);
        Map<BlockPos, BlockState> tree = new LinkedHashMap<>();
        for (int y = 0; y < height; y++) tree.put(root.above(y), timber(random, false));
        tree.put(root.above(height), leaf);
        for (BlockPos offset : new BlockPos[]{root.east(), root.south(), root.west(), root.north()}) {
            int top = random.nextInt(3);
            for (int y = top; y >= 0; y--) tree.put(offset.above(y), timber(random, y == top));
        }
        int step = 360 / branches;
        int angle = random.nextInt(step);
        for (int n = 0; n < branches; n++) {
            float base = height - random.nextFloat() * drop - 2;
            double radians = Math.toRadians(angle += step);
            float dx = (float)Math.cos(radians), dz = (float)Math.sin(radians);
            for (int distance = 1; distance <= 6; distance++) {
                BlockPos pos = root.offset((int)(distance * dx), (int)(base + distance * 0.5F), (int)(distance * dz));
                tree.put(pos, timber(random, true));
                tree.putIfAbsent(pos.above(), leaf);
            }
        }
        // 先验证完整树冠和支根。生长失败时由树苗生长器还原原树苗。
        for (BlockPos pos : tree.keySet()) {
            if (!world.hasChunkAt(pos) || !world.ensureCanWrite(pos)) return false;
            BlockState here = world.getBlockState(pos);
            if (!here.isAir() && !here.is(BlockTags.REPLACEABLE_BY_TREES)) return false;
        }
        world.setBlock(root.below(), dread && red ? block("dreadlandsdirt").defaultBlockState() : Blocks.DIRT.defaultBlockState(), 3);
        tree.forEach((pos, state) -> {
            if (state != leaf || world.isEmptyBlock(pos)) world.setBlock(pos, state, 3);
        });
        return true;
    }
}
