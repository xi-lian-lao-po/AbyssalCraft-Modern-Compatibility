package com.hp.compat.mod_abyssalcraft_modern_compat;

import com.mojang.serialization.MapCodec;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.core.*;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.*;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.*;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.entity.*;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.*;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.levelgen.structure.*;
import net.minecraft.world.level.levelgen.structure.pieces.StructurePieceSerializationContext;
import net.minecraft.world.level.storage.loot.LootTable;
import static com.hp.compat.mod_abyssalcraft_modern_compat.StrongholdPlan.*;

final class AbyssStronghold extends Structure {
    static final MapCodec<AbyssStronghold> CODEC = simpleCodec(AbyssStronghold::new);
    private static final ResourceKey<LootTable> CORRIDOR = ResourceKey.create(Registries.LOOT_TABLE,
            ResourceLocation.fromNamespaceAndPath(Catalog.NS, "chests/stronghold_corridor"));
    private static final ResourceKey<LootTable> CROSSING = ResourceKey.create(Registries.LOOT_TABLE,
            ResourceLocation.fromNamespaceAndPath(Catalog.NS, "chests/stronghold_crossing"));
    AbyssStronghold(StructureSettings settings) { super(settings); }
    @Override public StructureType<?> type() { return OmotholTemple.STRONGHOLD.get(); }
    @Override protected Optional<GenerationStub> findGenerationPoint(GenerationContext ctx) {
        var chunk = ctx.chunkPos();
        var start = new BlockPos(chunk.getMinBlockX() + 2, 64, chunk.getMinBlockZ() + 2);
        return Optional.of(new GenerationStub(start, builder -> {
            Random rng = new Random(ctx.seed());
            rng.setSeed(chunk.x * rng.nextLong() ^ chunk.z * rng.nextLong() ^ ctx.seed());
            rng.nextInt();
            builder.addPiece(new Network(StrongholdPlan.create(rng, start.getX(), start.getZ(), ctx.chunkGenerator().getSeaLevel())));
        }));
    }
    static final class Network extends StructurePiece {
        private final List<Room> rooms;
        Network(List<Room> rooms) {
            super(OmotholTemple.STRONGHOLD_PART.get(), 0, BoundingBox.encapsulatingBoxes(rooms.stream().map(Room::box).toList()).orElseThrow());
            this.rooms = rooms;
        }
        Network(CompoundTag tag) {
            super(OmotholTemple.STRONGHOLD_PART.get(), tag);
            var saved = tag.getList("Rooms", Tag.TAG_INT_ARRAY);
            var loaded = new ArrayList<Room>();
            for (int i=0; i<saved.size(); i++) loaded.add(Room.read(saved.getIntArray(i)));
            rooms = List.copyOf(loaded);
        }
        @Override protected void addAdditionalSaveData(StructurePieceSerializationContext ctx, CompoundTag tag) {
            ListTag saved = new ListTag();
            for (Room room : rooms) saved.add(new IntArrayTag(room.save()));
            tag.put("Rooms", saved);
        }
        @Override public void postProcess(WorldGenLevel world, StructureManager structures, ChunkGenerator generator, RandomSource random,
                BoundingBox clip, ChunkPos chunk, BlockPos reference) {
            LegacyWindow.each(world, boundingBox, clip, chunk, (area, rng) -> {
                var window = new Window(world, area, clip, rng);
                for (Room room : rooms) window.build(room);
            });
        }
    }

    private record PaletteKey(String id, String facing, String half, Direction orientation) {
        BlockState resolve() {
            Block block = BuiltInRegistries.BLOCK.getOptional(ResourceLocation.parse(id)).orElseThrow(() -> new NoSuchElementException(id));
            BlockState state = block.defaultBlockState();
            if (!facing.isEmpty()) state = state.setValue(BlockStateProperties.HORIZONTAL_FACING, Objects.requireNonNull(Direction.byName(facing)));
            if (half.equals("double")) state = state.setValue(BlockStateProperties.SLAB_TYPE, SlabType.DOUBLE);
            else if (!half.isEmpty()) state = state.setValue(BlockStateProperties.DOUBLE_BLOCK_HALF,
                    half.equals("upper") ? DoubleBlockHalf.UPPER : DoubleBlockHalf.LOWER);
            if (orientation == Direction.SOUTH || orientation == Direction.WEST) state = state.mirror(Mirror.LEFT_RIGHT);
            if (orientation.getAxis() == Direction.Axis.X) state = state.rotate(Rotation.CLOCKWISE_90);
            return state;
        }
    }
    private static final class Window extends LegacyWindow implements StrongholdTemplates.Sink {
        private static final Map<PaletteKey, BlockState> PALETTE = new ConcurrentHashMap<>();
        private final BlockState cracked = Vegetation.block("cracked_abybrick").defaultBlockState();
        private Room room;
        Window(WorldGenLevel world, BoundingBox area, BoundingBox clip, Random rng) { super(world, area, clip, rng); }
        void build(Room piece) {
            if (!area.intersects(piece.box())) return;
            if (piece.type() != Type.PortalRoom && flooded(piece.box())) return;
            room = piece;
            StrongholdTemplates.place(room, this);
            if (piece.type() == Type.PortalRoom) {
                var spawner = pos(5, 3, 6);
                if (!area.isInside(spawner)) return;
                put(spawner, Blocks.SPAWNER.defaultBlockState());
                if (clip.isInside(spawner) && world.getBlockEntity(spawner) instanceof SpawnerBlockEntity tile)
                    tile.setEntityId(AbyssalMobs.ZOMBIE.get(), RandomSource.create(spawner.asLong() ^ world.getSeed()));
            }
        }
        private BlockPos pos(int x, int y, int z) {
            var b = room.box();
            int h = b.minY() + y;
            return switch (room.facing()) {
                case WEST -> new BlockPos(b.maxX() - z, h, b.minZ() + x);
                case EAST -> new BlockPos(b.minX() + z, h, b.minZ() + x);
                case NORTH -> new BlockPos(b.minX() + x, h, b.maxZ() - z);
                default -> new BlockPos(b.minX() + x, h, b.minZ() + z);
            };
        }
        @Override public void place(StrongholdTemplates.Layer layer, int x, int y, int z) {
            for (var cell : layer.cells()) {
                var point = pos(x + cell.x(), y + cell.y(), z + cell.z());
                if (layer.existingOnly() && at(point).isAir()) continue;
                // 无条件的随机填充即使超出窗口也要先消耗边界选材的随机数。
                boolean worn = layer.random() && cell.edge() && rng.nextFloat() < .2F;
                if (!area.isInside(point)) continue;
                BlockState state = worn ? cracked : !cell.edge() ? AIR : PALETTE.computeIfAbsent(
                        new PaletteKey(cell.id(), cell.facing(), cell.half(), room.facing()), PaletteKey::resolve);
                put(point, state);
            }
        }
        @Override public void chest(int x, int y, int z) {
            var point = pos(x, y, z);
            if (!area.isInside(point) || at(point).is(Blocks.CHEST)) return;
            var table = room.type() == Type.ChestCorridor ? CORRIDOR : CROSSING;
            long seed = rng.nextLong();
            put(point, StructurePiece.reorient(world, point, Blocks.CHEST.defaultBlockState()));
            if (clip.isInside(point) && world.getBlockEntity(point) instanceof ChestBlockEntity chest) chest.setLootTable(table, seed);
        }
    }
}
