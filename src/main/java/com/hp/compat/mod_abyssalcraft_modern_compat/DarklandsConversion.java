package com.hp.compat.mod_abyssalcraft_modern_compat;

import java.util.*;
import net.minecraft.core.*;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.*;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.state.*;
import net.minecraft.world.level.chunk.*;
import net.minecraft.world.level.levelgen.Heightmap;

final class DarklandsConversion {
    private static final ResourceKey<Biome> DARKLANDS = ResourceKey.create(Registries.BIOME,
            Identifier.fromNamespaceAndPath(Catalog.NS, "darklands"));
    static final Map<Block, String> REPLACEMENTS = replacements();
    private long origin;
    private String dimension = "";
    private int retry;
    private final BitSet waiting = new BitSet(289);
    private final BitSet finished = new BitSet(289);

    private static Map<Block, String> replacements() {
        Map<Block, String> rules = new IdentityHashMap<>();
        add(rules, "darkstone", Blocks.STONE, Blocks.ANDESITE, Blocks.POLISHED_ANDESITE,
                Blocks.DIORITE, Blocks.POLISHED_DIORITE, Blocks.GRANITE, Blocks.POLISHED_GRANITE);
        add(rules, "dltleaves", Blocks.OAK_LEAVES, Blocks.BIRCH_LEAVES, Blocks.SPRUCE_LEAVES, Blocks.JUNGLE_LEAVES);
        add(rules, "dltlog", Blocks.OAK_LOG, Blocks.BIRCH_LOG, Blocks.SPRUCE_LOG, Blocks.JUNGLE_LOG,
                Blocks.OAK_WOOD, Blocks.BIRCH_WOOD, Blocks.SPRUCE_WOOD, Blocks.JUNGLE_WOOD);
        add(rules, "darkstone_cobble", Blocks.COBBLESTONE);
        add(rules, "darkstone_brick", Blocks.STONE_BRICKS, Blocks.MOSSY_STONE_BRICKS);
        add(rules, "chiseled_darkstone_brick", Blocks.CHISELED_STONE_BRICKS);
        add(rules, "cracked_darkstone_brick", Blocks.CRACKED_STONE_BRICKS);
        add(rules, "dscwall", Blocks.COBBLESTONE_WALL, Blocks.MOSSY_COBBLESTONE_WALL);
        add(rules, "darkbrickslab1", Blocks.STONE_BRICK_SLAB);
        add(rules, "darkcobbleslab1", Blocks.COBBLESTONE_SLAB);
        add(rules, "darkstoneslab1", Blocks.SMOOTH_STONE_SLAB);
        add(rules, "dbstairs", Blocks.STONE_BRICK_STAIRS);
        add(rules, "dcstairs", Blocks.COBBLESTONE_STAIRS);
        add(rules, "dltplank", Blocks.OAK_PLANKS, Blocks.SPRUCE_PLANKS, Blocks.BIRCH_PLANKS,
                Blocks.JUNGLE_PLANKS, Blocks.ACACIA_PLANKS, Blocks.DARK_OAK_PLANKS);
        add(rules, "dltstairs", Blocks.OAK_STAIRS);
        add(rules, "dltslab1", Blocks.OAK_SLAB, Blocks.SPRUCE_SLAB, Blocks.BIRCH_SLAB, Blocks.JUNGLE_SLAB,
                Blocks.ACACIA_SLAB, Blocks.DARK_OAK_SLAB);
        add(rules, "dltfence", Blocks.OAK_FENCE);
        return rules;
    }
    private static void add(Map<Block, String> map, String id, Block... sources) {
        for (Block source : sources) map.put(source, id);
    }

    boolean pending() { return !waiting.isEmpty() || !finished.isEmpty(); }
    void read(CompoundTag tag) {
        waiting.clear();
        finished.clear();
        retry = 0;
        if (!tag.contains("AreaOrigin") || !tag.contains("AreaDimension")) return;
        origin = tag.getLongOr("AreaOrigin", 0L);
        dimension = tag.getStringOr("AreaDimension", "");
        tag.getIntArray("Conversion").ifPresent(arr -> {
            for (int index : arr) if (index >= 0 && index < 289) waiting.set(index);
        });
        tag.getIntArray("Converted").ifPresent(arr -> {
            for (int index : arr) if (index >= 0 && index < 289) finished.set(index);
        });
    }
    void write(CompoundTag tag) {
        if (!pending()) return;
        tag.putLong("AreaOrigin", origin);
        tag.putString("AreaDimension", dimension);
        if (!waiting.isEmpty()) tag.putIntArray("Conversion", waiting.stream().toArray());
        if (!finished.isEmpty()) tag.putIntArray("Converted", finished.stream().toArray());
    }
    private static BlockPos column(BlockPos pos, int index) {
        return pos.offset(index / 17 - 8, 0, index % 17 - 8);
    }
    float start(ServerLevel world, BlockPos pos) {
        origin = pos.asLong();
        dimension = world.dimension().identifier().toString();
        retry = 0;
        int dark = 0;
        for (int i = 0; i < 289; i++) {
            BlockPos point = column(pos, i);
            if (!world.hasChunkAt(point)) continue;
            if (world.getBiome(world.getHeightmapPos(Heightmap.Types.WORLD_SURFACE, point)).is(DarklandsFeatures.REGION)) dark++;
            else waiting.set(i);
        }
        for (int i = waiting.nextSetBit(0); i >= 0; i = waiting.nextSetBit(i + 1)) {
            if (world.getRandom().nextInt(289) > dark) waiting.clear(i);
            else dark++;
        }
        return dark / 289F;
    }

    boolean step(ServerLevel world, BlockPos pos) {
        // 未完成的地形转换只在最初的位置续作，搬迁设备不能转移任务。
        if (origin != pos.asLong() || !dimension.equals(world.dimension().identifier().toString())) {
            waiting.clear();
            finished.clear();
            return true;
        }
        if (retry > 0) {
            retry--;
            return false;
        }
        int finishedBefore = finished.cardinality();
        // 每刻最多处理四列，跳过无方块的区段和未加载的区块。
        int budget = 4;
        for (int i = waiting.nextSetBit(0); i >= 0 && budget > 0; i = waiting.nextSetBit(i + 1)) {
            BlockPos point = column(pos, i);
            if (!world.hasChunkAt(point)) continue;
            var chunk = world.getChunkAt(point);
            var cursor = point.mutable();
            LevelChunkSection[] sections = chunk.getSections();
            for (int section = 0; section < sections.length; section++) {
                if (sections[section].hasOnlyAir()) continue;
                int bottom = SectionPos.sectionToBlockCoord(world.getSectionYFromSectionIndex(section));
                for (int y = bottom; y < bottom + 16; y++) {
                    cursor.setY(y);
                    BlockState previous = chunk.getBlockState(cursor);
                    String id = REPLACEMENTS.get(previous.getBlock());
                    if (id == null || previous.hasBlockEntity()) continue;
                    BlockState replacement = Vegetation.block(id).withPropertiesOf(previous);
                    if (id.equals("dltlog") && (previous.is(Blocks.OAK_WOOD) || previous.is(Blocks.BIRCH_WOOD)
                            || previous.is(Blocks.SPRUCE_WOOD) || previous.is(Blocks.JUNGLE_WOOD)))
                        replacement = replacement.setValue(Construction.BARK, true);
                    world.setBlock(cursor, replacement, Block.UPDATE_CLIENTS);
                }
            }
            waiting.clear(i);
            finished.set(i);
            budget--;
        }
        if (waiting.isEmpty() && !finished.isEmpty()) applyBiomes(world, pos);
        if (budget < 4 || finished.cardinality() != finishedBefore) return true;
        retry = 19;
        return false;
    }

    private void applyBiomes(ServerLevel world, BlockPos pos) {
        var dark = world.registryAccess().lookupOrThrow(Registries.BIOME).getOrThrow(DARKLANDS);
        Set<Long> cells = new HashSet<>();
        Set<ChunkAccess> chunks = new LinkedHashSet<>();
        for (int i = finished.nextSetBit(0); i >= 0; i = finished.nextSetBit(i + 1)) {
            BlockPos point = column(pos, i);
            if (!world.hasChunkAt(point)) continue;
            cells.add(BlockPos.asLong(QuartPos.fromBlock(point.getX()), 0, QuartPos.fromBlock(point.getZ())));
            chunks.add(world.getChunkAt(point));
            finished.clear(i);
        }
        if (chunks.isEmpty()) return;
        var source = world.getChunkSource();
        for (var chunk : chunks) {
            chunk.fillBiomesFromNoise((x, y, z, sampler) -> cells.contains(BlockPos.asLong(x, 0, z)) ? dark : chunk.getNoiseBiome(x, y, z),
                    source.randomState().sampler());
            chunk.markUnsaved();
        }
        source.chunkMap.resendBiomesForChunks(new ArrayList<>(chunks));
    }
}
