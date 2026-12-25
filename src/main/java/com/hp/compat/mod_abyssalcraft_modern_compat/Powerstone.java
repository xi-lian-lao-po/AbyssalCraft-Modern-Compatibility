package com.hp.compat.mod_abyssalcraft_modern_compat;

import java.util.*;
import net.minecraft.core.*;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.*;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.*;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.placement.ConcentricRingsStructurePlacement;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.saveddata.SavedDataType;
import net.minecraft.world.phys.shapes.*;

final class Powerstone extends Block {
    private static final VoxelShape SHAPE = box(3.2, 0, 3.2, 12.8, 16, 12.8);
    private static final ResourceKey<Structure> STRONGHOLD = ResourceKey.create(Registries.STRUCTURE,
            Identifier.fromNamespaceAndPath(Catalog.NS, "abyssal_stronghold"));

    Powerstone() {
        super(Materials.blockProps().mapColor(MapColor.STONE).strength(50, 3000).requiresCorrectToolForDrops().noOcclusion());
    }
    @Override public VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) { return SHAPE; }
    @Override public void animateTick(BlockState state, Level level, BlockPos pos, RandomSource random) {
        if (SurfaceOres.BLOCK_PARTICLES.get() && random.nextInt(10) == 0)
            level.addParticle(ParticleTypes.LARGE_SMOKE, pos.getX() + random.nextFloat(), pos.getY() + 1.1,
                    pos.getZ() + random.nextFloat(), 0, 0, 0);
    }
    @Override protected void affectNeighborsAfterRemoval(BlockState state, ServerLevel world, BlockPos pos, boolean moving) {
        if (!world.getBlockState(pos).is(this))
            world.registryAccess().lookupOrThrow(Registries.STRUCTURE).get(STRONGHOLD).ifPresent(entry -> {
                var start = world.structureManager().getStructureAt(pos, entry.value());
                if (start.isValid()) {
                    History history = History.get(world);
                    if (history.visited.add(start.getChunkPos().pack())) history.setDirty();
                }
            });
        super.affectNeighborsAfterRemoval(state, world, pos, moving);
    }

    // 读取当前维度生成器缓存的同心环。投掷不能增加结构引用计数，也不生成未探索区块。
    static BlockPos nearest(ServerLevel world, BlockPos from) {
        if (!world.getServer().getWorldGenSettings().options().generateStructures()) return null;
        var entry = world.registryAccess().lookupOrThrow(Registries.STRUCTURE).get(STRONGHOLD);
        if (entry.isEmpty()) return null;
        var state = world.getChunkSource().getGeneratorState();
        History history = History.get(world);
        BlockPos closest = null;
        double minimum = Double.MAX_VALUE;
        for (var placement : state.getPlacementsForStructure(entry.get())) {
            if (!(placement instanceof ConcentricRingsStructurePlacement ring)) continue;
            var positions = state.getRingPositionsFor(ring);
            if (positions == null) continue;
            for (var chunk : positions) {
                if (history.visited.contains(chunk.pack())) continue;
                BlockPos point = chunk.getMiddleBlockPosition(32);
                double distance = point.distSqr(from);
                if (distance < minimum) {
                    minimum = distance;
                    closest = point;
                }
            }
        }
        return closest;
    }

    private static final class History extends SavedData {
        private static final SavedDataType<History> TYPE = StackData.savedData(
                "abyssalcraft_explored_strongholds", History::new, History::read, History::save);
        private final Set<Long> visited = new HashSet<>();
        static History get(ServerLevel world) {
            return world.getDataStorage().computeIfAbsent(TYPE);
        }
        static History read(CompoundTag tag) {
            var data = new History();
            tag.getLongArray("Explored").ifPresent(arr -> {
                for (long chunk : arr) data.visited.add(chunk);
            });
            return data;
        }
        CompoundTag save() {
            var tag = new CompoundTag();
            tag.putLongArray("Explored", visited.stream().mapToLong(Long::longValue).toArray());
            return tag;
        }
    }
}
