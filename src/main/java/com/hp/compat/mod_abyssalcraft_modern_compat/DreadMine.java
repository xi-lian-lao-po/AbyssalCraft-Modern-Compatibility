package com.hp.compat.mod_abyssalcraft_modern_compat;

import com.mojang.serialization.Codec;
import java.util.*;
import net.minecraft.core.*;
import net.minecraft.nbt.*;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.vehicle.MinecartChest;
import net.minecraft.world.level.*;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.RailShape;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.levelgen.structure.*;
import net.minecraft.world.level.levelgen.structure.pieces.StructurePieceSerializationContext;
import static com.hp.compat.mod_abyssalcraft_modern_compat.MinePlan.*;

final class DreadMine extends Structure {
    static final Codec<DreadMine> CODEC = simpleCodec(DreadMine::new);
    private static final ResourceLocation LOOT = ResourceLocation.fromNamespaceAndPath(Catalog.NS, "chests/mineshaft");
    private static final BlockState AIR = Blocks.AIR.defaultBlockState();
    DreadMine(StructureSettings settings) { super(settings); }
    @Override public StructureType<?> type() { return OmotholTemple.MINE.get(); }
    @Override protected Optional<GenerationStub> findGenerationPoint(GenerationContext ctx) {
        var chunk = ctx.chunkPos();
        Random rng = new Random(ctx.seed());
        rng.setSeed(chunk.x * rng.nextLong() ^ chunk.z * rng.nextLong() ^ ctx.seed());
        // 旧版结构索引先消耗一次随机数，再询问生成器是否命中。
        rng.nextInt();
        if (rng.nextDouble() >= .004 || rng.nextInt(80) >= Math.max(Math.abs(chunk.x), Math.abs(chunk.z)))
            return Optional.empty();
        var start = new BlockPos(chunk.getMinBlockX() + 2, 50, chunk.getMinBlockZ() + 2);
        return Optional.of(new GenerationStub(start, builder -> {
            var plan = new MinePlan(rng, start.getX(), start.getZ(), ctx.chunkGenerator().getSeaLevel());
            builder.addPiece(new Network(plan.parts));
        }));
    }

    // 保存拼接参数和连接口。坐标模板仅在内存中共享，不随世界存档复制。
    static final class Network extends StructurePiece {
        private final List<Section> parts;
        Network(List<Section> parts) {
            super(OmotholTemple.MINE_PART.get(), 0, BoundingBox.encapsulatingBoxes(parts.stream().map(Section::b).toList()).orElseThrow());
            this.parts = List.copyOf(parts);
        }
        Network(CompoundTag nbt) {
            super(OmotholTemple.MINE_PART.get(), nbt);
            var saved = nbt.getList("Sections", Tag.TAG_INT_ARRAY);
            var list = new ArrayList<Section>();
            for (int i = 0; i < saved.size(); i++) list.add(Section.read(saved.getIntArray(i)));
            parts = List.copyOf(list);
        }
        @Override protected void addAdditionalSaveData(StructurePieceSerializationContext ctx, CompoundTag nbt) {
            ListTag rows = new ListTag();
            for (var part : parts) rows.add(new IntArrayTag(part.data()));
            nbt.put("Sections", rows);
        }
        @Override public void postProcess(WorldGenLevel world, StructureManager structures, ChunkGenerator generator, RandomSource ignored,
                BoundingBox clip, ChunkPos chunk, BlockPos reference) {
            // 旧填充窗口向东南偏移八格。对四个窗口局部重放，仅向当前区块写入，防止跨区块重复产生矿车。
            for (int dx = -1; dx <= 0; dx++) for (int dz = -1; dz <= 0; dz++) {
                int cx = chunk.x + dx, cz = chunk.z + dz, x = cx * 16 + 8, z = cz * 16 + 8;
                if (!boundingBox.intersects(x, z, x + 15, z + 15)) continue;
                Random rng = new Random(world.getSeed());
                long a = rng.nextLong() / 2 * 2 + 1, b = rng.nextLong() / 2 * 2 + 1;
                rng.setSeed(cx * a + cz * b ^ world.getSeed());
                var area = new BoundingBox(x, clip.minY(), z, x + 15, clip.maxY(), z + 15);
                var window = new Window(world, area, clip, rng);
                for (var part : parts) window.place(part);
            }
        }
    }
    private static final class Window {
        private final WorldGenLevel world;
        private final BoundingBox area, clip;
        private final Random rng;
        private final BlockState plank = Vegetation.block("dreadplanks").defaultBlockState();
        private final BlockState fence = Vegetation.block("drtfence").defaultBlockState();
        private final BlockState grass = Vegetation.block("dreadgrass").defaultBlockState();
        private final Map<BlockPos, BlockState> staging = new HashMap<>();
        private boolean roomOpen;
        Window(WorldGenLevel world, BoundingBox area, BoundingBox clip, Random rng) {
            this.world = world;
            this.area = area;
            this.clip = clip;
            this.rng = rng;
        }
        private BlockState at(BlockPos pos) {
            if (!area.isInside(pos)) return AIR;
            var changed = staging.get(pos);
            return changed != null ? changed : world.getBlockState(pos);
        }
        private void put(BlockPos pos, BlockState state) {
            if (!area.isInside(pos)) return;
            if (!clip.isInside(pos)) {
                staging.put(pos, state);
                return;
            }
            world.setBlock(pos, state, 2);
            if (state == fence || state.is(Blocks.WALL_TORCH) || state.is(Blocks.RAIL))
                world.getChunk(pos).markPosForPostprocessing(pos);
        }
        private boolean flooded(BoundingBox b) {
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
        private BlockPos pos(Section part, int x, int y, int z) {
            var b = part.b();
            int h = b.minY() + y;
            return switch (part.direction()) {
                case WEST -> new BlockPos(b.maxX() - z, h, b.minZ() + x);
                case EAST -> new BlockPos(b.minX() + z, h, b.minZ() + x);
                case NORTH -> new BlockPos(b.minX() + x, h, b.maxZ() - z);
                default -> new BlockPos(b.minX() + x, h, b.minZ() + z);
            };
        }
        private void stamp(Section section, MineTemplates.Pattern pattern, int offset) {
            for (var cell : pattern.cells()) {
                var point = pos(section, cell.x(), cell.y(), cell.z() + offset);
                if (!area.isInside(point)) continue;
                BlockState state = switch (cell.block()) {
                    case "minecraft:air" -> AIR;
                    case "abyssalcraft:dreadgrass" -> grass;
                    case "abyssalcraft:drtfence" -> fence;
                    case "abyssalcraft:dreadplanks" -> plank;
                    default -> throw new IllegalArgumentException(cell.block());
                };
                if (state != grass || !at(point).isAir()) put(point, state);
            }
        }
        void place(Section part) {
            var b = part.b();
            if (!area.intersects(b)) return;
            if (part.kind() == Kind.ENTRY) {
                if (roomOpen) stamp(part, MineTemplates.get("door", b.getXSpan(), b.getYSpan(), b.getZSpan()), 0);
                return;
            }
            if (flooded(b)) return;
            switch (part.kind()) {
                case ROOM -> {
                    roomOpen = true;
                    stamp(part, MineTemplates.get("room", b.getXSpan(), b.getYSpan(), b.getZSpan()), 0);
                }
                case CROSS -> {
                    stamp(part, MineTemplates.get(b.getYSpan() > 3 ? "double_cross" : "cross", 5, b.getYSpan(), 5), 0);
                    floor(part, 5, 5);
                }
                case STAIRS -> stamp(part, MineTemplates.get("stairs", 3, 8, 9), 0);
                case CORRIDOR -> passage(part, Math.max(b.getXSpan(), b.getZSpan()));
                default -> throw new IllegalStateException();
            }
        }
        private void floor(Section part, int width, int length) {
            for (int x = 0; x < width; x++) for (int z = 0; z < length; z++) {
                BlockPos point = pos(part, x, -1, z);
                if (at(point).isAir()) put(point, plank);
            }
        }
        private void cart(Section part, int z) {
            if (rng.nextInt(100) != 0) return;
            BlockPos point = pos(part, 2, 0, z);
            if (!area.isInside(point) || !at(point).isAir()) return;
            boolean alongZ = rng.nextBoolean() == (part.direction().getAxis() == Direction.Axis.Z);
            put(point, rail(alongZ));
            long seed = rng.nextLong();
            if (!clip.isInside(point)) return;
            var cart = new MinecartChest(world.getLevel(), point.getX() + .5, point.getY() + .5, point.getZ() + .5);
            cart.setLootTable(LOOT, seed);
            world.addFreshEntity(cart);
        }
        private BlockState rail(boolean ns) {
            return Blocks.RAIL.defaultBlockState().setValue(RailBlock.SHAPE, ns ? RailShape.NORTH_SOUTH : RailShape.EAST_WEST);
        }
        private void passage(Section part, int length) {
            stamp(part, MineTemplates.get("passage", 3, 3, length), 0);
            for (int x = 0; x < 3; x++) for (int z = 0; z < length; z++)
                if (rng.nextFloat() <= .8F) put(pos(part, x, 2, z), AIR);
            for (int z = 2; z < length; z += 5) {
                boolean broken = rng.nextInt(4) == 0;
                stamp(part, MineTemplates.get(broken ? "short_beam" : "beam", 3, 3, 1), z);
                if (rng.nextFloat() < .05F) put(pos(part, 1, 2, z - 1),
                        Blocks.WALL_TORCH.defaultBlockState().setValue(WallTorchBlock.FACING, part.direction().getOpposite()));
                if (rng.nextFloat() < .05F) put(pos(part, 1, 2, z + 1),
                        Blocks.WALL_TORCH.defaultBlockState().setValue(WallTorchBlock.FACING, part.direction()));
                cart(part, z - 1);
                cart(part, z + 1);
            }
            floor(part, 3, length);
            if (!part.rails()) return;
            for (int z = 0; z < length; z++) {
                var below = pos(part, 1, -1, z);
                var state = at(below);
                if (!state.isAir() && state.isSolidRender(world, below) && rng.nextFloat() < .7F)
                    put(below.above(), rail(part.direction().getAxis() == Direction.Axis.Z));
            }
        }
    }
}
