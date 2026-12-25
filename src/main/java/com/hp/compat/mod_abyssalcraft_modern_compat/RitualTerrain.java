package com.hp.compat.mod_abyssalcraft_modern_compat;

import java.util.*;
import net.minecraft.core.*;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.*;
import net.minecraft.resources.*;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.*;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.saveddata.SavedDataType;
import net.minecraft.world.phys.AABB;
import net.neoforged.neoforge.common.SpecialPlantable;
import net.neoforged.neoforge.event.tick.LevelTickEvent;

final class RitualTerrain extends SavedData {
    private static final Set<String> DREAD = Set.of("abyssalcraft:dreadlands", "abyssalcraft:dreadlands_forest",
            "abyssalcraft:dreadlands_mountains", "abyssalcraft:purified_dreadlands");
    private static final Map<String, String> OPTIONS = Map.of(
            "darkstoneslab1", "darkstone_slab", "dltslab1", "darklands_oak_slab", "dltstairs", "darklands_oak_stairs",
            "dscwall", "darkstone_cobblestone_wall", "darkbrickslab1", "darkstone_brick_slab",
            "darkcobbleslab1", "darkstone_cobblestone_slab", "dbstairs", "darkstone_brick_stairs", "dcstairs", "darkstone_cobblestone_stairs");
    private static final Map<String, Block> NORMAL = Map.ofEntries(
            Map.entry("darkstone", Blocks.STONE), Map.entry("dltleaves", Blocks.OAK_LEAVES),
            Map.entry("dltlog", Blocks.OAK_LOG), Map.entry("dltlog2", Blocks.OAK_LOG),
            Map.entry("abyore", Blocks.IRON_ORE), Map.entry("darkstone_cobble", Blocks.COBBLESTONE),
            Map.entry("darkstone_brick", Blocks.STONE_BRICKS), Map.entry("cracked_darkstone_brick", Blocks.CRACKED_STONE_BRICKS),
            Map.entry("chiseled_darkstone_brick", Blocks.CHISELED_STONE_BRICKS), Map.entry("dsglow", Blocks.CHISELED_STONE_BRICKS),
            Map.entry("dscwall", Blocks.COBBLESTONE_WALL), Map.entry("darkbrickslab1", Blocks.STONE_BRICK_SLAB),
            Map.entry("darkcobbleslab1", Blocks.COBBLESTONE_SLAB), Map.entry("darkstoneslab1", Blocks.SMOOTH_STONE_SLAB),
            Map.entry("dbstairs", Blocks.STONE_BRICK_STAIRS), Map.entry("dcstairs", Blocks.COBBLESTONE_STAIRS),
            Map.entry("dltplank", Blocks.OAK_PLANKS), Map.entry("dltstairs", Blocks.OAK_STAIRS),
            Map.entry("dltslab1", Blocks.OAK_SLAB), Map.entry("dltfence", Blocks.OAK_FENCE));

    private record Job(BlockPos origin, String mode, int radius, String replacement, boolean alternate, Deque<Long> chunks) {}
    private final Map<Long, Set<Long>> infected = new HashMap<>();

    static void plague(ServerLevel world, BlockPos center) {
        String dimension = world.dimension().identifier().toString();
        if (dimension.equals("abyssalcraft:dark_realm") || dimension.equals("abyssalcraft:omothol")) return;
        var queue = get(world);
        for (int qx = QuartPos.fromBlock(center.getX()-1); qx <= QuartPos.fromBlock(center.getX()+1); qx++)
            for (int qz = QuartPos.fromBlock(center.getZ()-1); qz <= QuartPos.fromBlock(center.getZ()+1); qz++) {
                long key = ChunkPos.pack(qx >> 2, qz >> 2);
                queue.infected.computeIfAbsent(key, ignored -> new HashSet<>()).add(BlockPos.asLong(qx,0,qz));
            }
    }

    private void flushPlague(ServerLevel world) {
        if (infected.isEmpty()) return;
        var registry = world.registryAccess().lookupOrThrow(Registries.BIOME);
        var target = registry.getOrThrow(ResourceKey.create(Registries.BIOME, Identifier.parse("abyssalcraft:dreadlands")));
        for (var entry : infected.entrySet()) {
            long key = entry.getKey();
            var chunk = world.getChunkSource().getChunkNow(ChunkPos.getX(key), ChunkPos.getZ(key));
            if (chunk == null) continue;
            Map<Long, Holder<Biome>> cells = new HashMap<>();
            for (long column : entry.getValue()) {
                var p = BlockPos.of(column);
                String biome = chunk.getNoiseBiome(p.getX(), 0, p.getZ()).unwrapKey().orElseThrow().identifier().toString();
                if (!DREAD.contains(biome) && !biome.equals("abyssalcraft:purged")) cells.put(column, target);
            }
            writeBiomes(world, chunk, cells);
        }
        infected.clear();
    }

    private final Deque<Job> jobs = new ArrayDeque<>();
    private static final SavedDataType<RitualTerrain> TYPE = StackData.savedData(
            "abyssalcraft_ritual_terrain", RitualTerrain::new, RitualTerrain::load, RitualTerrain::save);
    private static RitualTerrain get(ServerLevel level) {
        return level.getDataStorage().computeIfAbsent(TYPE);
    }
    private static RitualTerrain load(CompoundTag data) {
        RitualTerrain state = new RitualTerrain();
        for (var tag : data.getListOrEmpty("Jobs")) {
            if (!(tag instanceof CompoundTag row)) continue;
            Deque<Long> chunks = new ArrayDeque<>();
            for (long id : row.getLongArray("Chunks").orElse(new long[0])) chunks.add(id);
            if (!chunks.isEmpty()) state.jobs.add(new Job(BlockPos.of(row.getLongOr("Origin", 0L)), row.getStringOr("Mode", ""),
                    row.getIntOr("Radius", 0), row.getStringOr("Replacement", ""), row.getBooleanOr("Alternate", false), chunks));
        }
        return state;
    }
    private CompoundTag save() {
        CompoundTag data = new CompoundTag();
        ListTag entries = new ListTag();
        for (Job job : jobs) {
            var row = new CompoundTag();
            row.putLong("Origin", job.origin.asLong());
            row.putString("Mode", job.mode);
            row.putInt("Radius", job.radius);
            row.putString("Replacement", job.replacement);
            row.putBoolean("Alternate", job.alternate);
            row.putLongArray("Chunks", job.chunks.stream().mapToLong(Long::longValue).toArray());
            entries.add(row);
        }
        data.put("Jobs", entries);
        return data;
    }

    static boolean prepare(ServerLevel level, RitualNode node, String mode) {
        if ((mode.equals("purging") || mode.equals("curing")) && level.dimension().identifier().toString().equals("abyssalcraft:dreadlands")) return false;
        BlockPos origin = node.getBlockPos();
        boolean found = false;
        for (int x = -24; x <= 24; x++) for (int z = -24; z <= 24; z++) {
            var p = origin.offset(x, 0, z);
            String biome = level.getBiome(p).unwrapKey().orElseThrow().identifier().toString();
            if (!mode.equals("curing")) {
                if (replacement(mode, biome, false, "") != null) return true;
            } else if (DREAD.contains(biome)) found = true;
            else if (found && !biome.equals("abyssalcraft:purged")) {
                node.context.putString("Replacement", biome);
                return true;
            }
        }
        return false;
    }
    static void schedule(ServerLevel world, RitualNode node, String id) {
        int r = 8 * switch (id) {
            case "cleansing" -> SurfaceOres.CLEANSING_RANGE.get();
            case "corruption" -> SurfaceOres.CORRUPTION_RANGE.get();
            case "purging" -> SurfaceOres.PURGING_RANGE.get();
            case "curing" -> SurfaceOres.CURING_RANGE.get();
            default -> throw new IllegalArgumentException(id);
        };
        BlockPos p = node.getBlockPos();
        var chunks = new ArrayDeque<Long>();
        for (int x = (p.getX() - r) >> 4; x <= (p.getX() + r) >> 4; x++)
            for (int z = (p.getZ() - r) >> 4; z <= (p.getZ() + r) >> 4; z++) chunks.add(ChunkPos.pack(x, z));
        RitualTerrain queue = get(world);
        queue.jobs.add(new Job(p, id, r, node.context.getStringOr("Replacement", ""), id.equals("corruption") && world.getRandom().nextBoolean(), chunks));
        queue.setDirty();
    }

    static void tick(LevelTickEvent.Post event) {
        if (!(event.getLevel() instanceof ServerLevel world)) return;
        var queue = get(world);
        queue.flushPlague(world);
        if ((world.getGameTime() & 1) != 0 || queue.jobs.isEmpty()) return;
        Job job = queue.jobs.removeFirst();
        // 每两刻最多处理一个区块。未加载的坐标保留在队尾，避免为仪式强制生成地形。
        for (int n = Math.min(128, job.chunks.size()); n > 0; n--) {
            long key = job.chunks.removeFirst();
            LevelChunk chunk = world.getChunkSource().getChunkNow(ChunkPos.getX(key), ChunkPos.getZ(key));
            if (chunk == null) { job.chunks.addLast(key); continue; }
            apply(world, job, chunk);
            queue.setDirty();
            break;
        }
        if (!job.chunks.isEmpty()) queue.jobs.addLast(job);
    }
    private static String replacement(String mode, String biome, boolean alternate, String cure) {
        return switch (mode) {
            case "cleansing" -> switch (biome) {
                case "abyssalcraft:darklands", "abyssalcraft:darklands_plains" -> "minecraft:plains";
                case "abyssalcraft:darklands_forest" -> "minecraft:forest";
                case "abyssalcraft:darklands_hills" -> "minecraft:windswept_hills";
                case "abyssalcraft:darklands_mountains" -> "minecraft:snowy_slopes";
                default -> null;
            };
            case "corruption" -> switch (biome) {
                case "minecraft:plains", "minecraft:sunflower_plains" -> alternate ? "abyssalcraft:darklands_plains" : "abyssalcraft:darklands";
                case "minecraft:forest", "minecraft:birch_forest", "minecraft:flower_forest", "minecraft:dark_forest", "minecraft:old_growth_birch_forest" -> "abyssalcraft:darklands_forest";
                case "minecraft:windswept_hills", "minecraft:windswept_gravelly_hills", "minecraft:windswept_forest" ->
                        alternate ? "abyssalcraft:darklands_mountains" : "abyssalcraft:darklands_hills";
                case "minecraft:snowy_slopes" -> "abyssalcraft:darklands_mountains";
                default -> null;
            };
            case "purging" -> DREAD.contains(biome) ? "abyssalcraft:purged" : null;
            case "curing" -> DREAD.contains(biome) ? cure : null;
            default -> null;
        };
    }

    private static void apply(ServerLevel world, Job job, LevelChunk chunk) {
        var registry = world.registryAccess().lookupOrThrow(Registries.BIOME);
        Map<Long, Holder<Biome>> cells = new HashMap<>();
        int x0 = chunk.getPos().getMinBlockX(), z0 = chunk.getPos().getMinBlockZ();
        for (int dx = 0; dx < 16; dx += 4) for (int dz = 0; dz < 16; dz += 4) {
            int x = x0 + dx, z = z0 + dz;
            int qx = QuartPos.fromBlock(x), qz = QuartPos.fromBlock(z);
            String current = chunk.getNoiseBiome(qx, QuartPos.fromBlock(job.origin.getY()), qz).unwrapKey().orElseThrow().identifier().toString();
            String next = replacement(job.mode, current, job.alternate, job.replacement);
            if (next == null) continue;
            var biome = registry.get(ResourceKey.create(Registries.BIOME, Identifier.parse(next)));
            if (biome.isEmpty()) continue;
            int minX = Math.max(x, job.origin.getX() - job.radius), maxX = Math.min(x + 3, job.origin.getX() + job.radius);
            int minZ = Math.max(z, job.origin.getZ() - job.radius), maxZ = Math.min(z + 3, job.origin.getZ() + job.radius);
            if (minX > maxX || minZ > maxZ) continue;
            cells.put(BlockPos.asLong(qx, 0, qz), biome.get());
            if (job.mode.equals("curing") || job.mode.equals("purging")) {
                var box = new AABB(minX, -128, minZ, maxX + 1, 129, maxZ + 1);
                boolean cure = job.mode.equals("curing");
                for (var entity : world.getEntitiesOfClass(LivingEntity.class, cure ? box.inflate(3, 0, 3) : box)) {
                    if (!entity.isAlive()) continue;
                    if (cure) {
                        if (Afflictions.listed(entity, "dread_carriers")) entity.kill(world);
                    } else if (!(entity instanceof Player)) entity.discard();
                }
                if (cure) continue;
            }
            for (int bx = minX; bx <= maxX; bx++) for (int bz = minZ; bz <= maxZ; bz++)
                changeColumn(world, chunk, bx, bz, job.mode);
        }
        writeBiomes(world, chunk, cells);
    }

    private static void writeBiomes(ServerLevel world, LevelChunk chunk, Map<Long, Holder<Biome>> cells) {
        if (cells.isEmpty()) return;
        var source = world.getChunkSource();
        chunk.fillBiomesFromNoise((x, y, z, sampler) -> {
            var changed = cells.get(BlockPos.asLong(x, 0, z));
            return changed == null ? chunk.getNoiseBiome(x, y, z) : changed;
        }, source.randomState().sampler());
        chunk.markUnsaved();
        source.chunkMap.resendBiomesForChunks(List.of(chunk));
    }

    private static void changeColumn(ServerLevel world, LevelChunk chunk, int x, int z, String mode) {
        var pos = new BlockPos.MutableBlockPos(x, 0, z);
        boolean purge = mode.equals("purging");
        var sections = chunk.getSections();
        for (int i = 0; i < sections.length; i++) {
            int index = purge ? sections.length - 1 - i : i;
            if (sections[index].hasOnlyAir()) continue;
            int bottom = SectionPos.sectionToBlockCoord(world.getSectionYFromSectionIndex(index));
            for (int k = 0; k < 16; k++) {
                pos.setY(bottom + (purge ? 15 - k : k));
                var state = chunk.getBlockState(pos);
                if (state.isAir()) continue;
                BlockState out;
                if (purge) {
                    if (state.hasBlockEntity() || state.getDestroySpeed(world, pos) < 0) continue;
                    var block = state.getBlock();
                    boolean plant = block instanceof VegetationBlock || block instanceof SpecialPlantable
                            || block instanceof SugarCaneBlock || block instanceof CactusBlock
                            || block instanceof BambooStalkBlock || block instanceof NetherWartBlock;
                    out = (plant || !state.isCollisionShapeFullBlock(world, pos)
                            ? Blocks.AIR : Vegetation.block("calcifiedstone")).defaultBlockState();
                } else out = convert(world, state, mode.equals("corruption"));
                if (out != null && out != state) world.setBlock(pos, out, Block.UPDATE_CLIENTS);
            }
        }
    }
    private static BlockState convert(ServerLevel world, BlockState state, boolean corrupt) {
        if (state.getBlock() instanceof RitualBlock) {
            var stone = state.getValue(RitualBlock.MATERIAL);
            if (stone.ordinal() != (corrupt ? 0 : 1)) return null;
            return state.setValue(RitualBlock.MATERIAL, corrupt ? RitualBlock.Stone.DARKSTONE_COBBLESTONE : RitualBlock.Stone.COBBLESTONE);
        }
        if (state.hasBlockEntity()) return null;
        if (corrupt) {
            if (state.is(Blocks.STONE)) return null;
            String key = DarklandsConversion.REPLACEMENTS.get(state.getBlock());
            if (key == null || OPTIONS.containsKey(key) && !ModuleOption.enabled(OPTIONS.get(key))) return null;
            if (key.equals("dltlog") && world.getRandom().nextInt(10) == 0) key = "dltlog2";
            var output = Vegetation.block(key).withPropertiesOf(state);
            if (output.hasProperty(Construction.BARK) && (state.is(Blocks.OAK_WOOD) || state.is(Blocks.BIRCH_WOOD)
                    || state.is(Blocks.JUNGLE_WOOD) || state.is(Blocks.SPRUCE_WOOD))) output = output.setValue(Construction.BARK, true);
            return output;
        }
        var key = BuiltInRegistries.BLOCK.getKey(state.getBlock());
        if (key == null || !key.getNamespace().equals(Catalog.NS)) return null;
        Block target = NORMAL.get(key.getPath());
        if (target == null) return null;
        if (target == Blocks.OAK_LOG && state.hasProperty(Construction.BARK) && state.getValue(Construction.BARK)) target = Blocks.OAK_WOOD;
        return target.withPropertiesOf(state);
    }
}
