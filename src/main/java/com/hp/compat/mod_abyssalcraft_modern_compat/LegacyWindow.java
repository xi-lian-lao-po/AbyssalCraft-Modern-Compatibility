package com.hp.compat.mod_abyssalcraft_modern_compat;

import java.util.*;
import java.util.function.BiConsumer;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.*;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.structure.BoundingBox;

abstract class LegacyWindow {
    static final BlockState AIR = Blocks.AIR.defaultBlockState();
    static void each(WorldGenLevel world, BoundingBox boundingBox, BoundingBox clip, ChunkPos chunk, BiConsumer<BoundingBox, Random> action) {
        // 旧填充窗口向东南偏移八格。对四个窗口局部重放，仅向当前区块写入，防止跨区块重复产生矿车。
        for (int dx = -1; dx <= 0; dx++) for (int dz = -1; dz <= 0; dz++) {
            int cx = chunk.x() + dx, cz = chunk.z() + dz, x = cx * 16 + 8, z = cz * 16 + 8;
            if (!boundingBox.intersects(x, z, x + 15, z + 15)) continue;
            Random rng = new Random(world.getSeed());
            long a = rng.nextLong() / 2 * 2 + 1, b = rng.nextLong() / 2 * 2 + 1;
            rng.setSeed(cx * a + cz * b ^ world.getSeed());
            var area = new BoundingBox(x, clip.minY(), z, x + 15, clip.maxY(), z + 15);
            action.accept(area, rng);
        }
    }
    final WorldGenLevel world;
    final BoundingBox area, clip;
    final Random rng;
    final Map<BlockPos, BlockState> staging = new HashMap<>();
    LegacyWindow(WorldGenLevel world, BoundingBox area, BoundingBox clip, Random rng) {
        this.world = world;
        this.area = area;
        this.clip = clip;
        this.rng = rng;
    }
    final BlockState at(BlockPos pos) {
        if (!area.isInside(pos)) return AIR;
        var changed = staging.get(pos);
        return changed != null ? changed : world.getBlockState(pos);
    }
    final void put(BlockPos pos, BlockState state) {
        if (!area.isInside(pos)) return;
        if (!clip.isInside(pos)) {
            staging.put(pos, state);
            return;
        }
        world.setBlock(pos, state, 2);
        var fluid = state.getFluidState();
        if (!fluid.isEmpty()) world.scheduleTick(pos, fluid.getType(), 0);
        if (state.getBlock() instanceof FenceBlock || state.getBlock() instanceof StairBlock
                || state.is(Blocks.WALL_TORCH) || state.is(Blocks.RAIL))
            world.getChunk(pos).markPosForPostprocessing(pos);
    }
    final boolean flooded(BoundingBox b) {
        int x0 = Math.max(area.minX(), b.minX() - 1), x1 = Math.min(area.maxX(), b.maxX() + 1);
        int z0 = Math.max(area.minZ(), b.minZ() - 1), z1 = Math.min(area.maxZ(), b.maxZ() + 1);
        int y0 = Math.max(area.minY(), b.minY() - 1), y1 = Math.min(area.maxY(), b.maxY() + 1);
        var pos = new BlockPos.MutableBlockPos();
        for (int x = x0; x <= x1; x++) for (int z = z0; z <= z1; z++) for (int y = y0; y <= y1; y++) {
            if (x != x0 && x != x1 && y != y0 && y != y1 && z != z0 && z != z1) continue;
            if (!at(pos.set(x, y, z)).getFluidState().isEmpty()) return true;
        }
        return false;
    }
}
