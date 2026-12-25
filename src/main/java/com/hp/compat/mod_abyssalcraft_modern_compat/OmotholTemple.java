package com.hp.compat.mod_abyssalcraft_modern_compat;

import com.mojang.serialization.MapCodec;
import java.util.List;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.ServerLevelAccessor;
import net.minecraft.world.level.levelgen.structure.*;
import net.minecraft.world.level.levelgen.structure.pieces.StructurePieceType;
import net.minecraft.world.level.levelgen.structure.templatesystem.*;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

final class OmotholTemple extends Structure {
    private static final MapCodec<OmotholTemple> CODEC = simpleCodec(OmotholTemple::new);
    private static final DeferredRegister<StructureType<?>> TYPES = DeferredRegister.create(Registries.STRUCTURE_TYPE, Catalog.NS);
    private static final DeferredRegister<StructurePieceType> PIECES = DeferredRegister.create(Registries.STRUCTURE_PIECE, Catalog.NS);
    private static final DeferredHolder<StructureType<?>, StructureType<OmotholTemple>> TYPE = TYPES.register("jzahar_temple", () -> () -> CODEC);
    private static final DeferredHolder<StructurePieceType, StructurePieceType> PIECE = PIECES.register("temple_part",
            () -> (StructurePieceType.StructureTemplateType) Part::new);

    static final DeferredHolder<StructureType<?>, StructureType<DreadMine>> MINE = TYPES.register("dreadlands_mineshaft", () -> () -> DreadMine.CODEC);
    static final DeferredHolder<StructurePieceType, StructurePieceType> MINE_PART = PIECES.register("dreadlands_mine_network",
            () -> (StructurePieceType.ContextlessType) DreadMine.Network::new);

    static final DeferredHolder<StructureType<?>, StructureType<AbyssStronghold>> STRONGHOLD = TYPES.register("abyssal_stronghold", () -> () -> AbyssStronghold.CODEC);
    static final DeferredHolder<StructurePieceType, StructurePieceType> STRONGHOLD_PART = PIECES.register("abyssal_stronghold_network",
            () -> (StructurePieceType.ContextlessType) AbyssStronghold.Network::new);

    static void register(IEventBus bus) {
        TYPES.register(bus);
        PIECES.register(bus);
    }

    private record Segment(String name, int x, int z) {
        ResourceLocation id() {
            return ResourceLocation.fromNamespaceAndPath(Catalog.NS, "temple/jzahartemple_" + name);
        }
    }

    private static final List<Segment> LAYOUT = List.of(
            new Segment("front_right", -32, 0), new Segment("front_middle", 0, 0), new Segment("front_left", 32, 0),
            new Segment("middle_right", -32, 32), new Segment("middle_middle", 0, 32), new Segment("middle_left", 32, 32),
            new Segment("back", -9, 64));

    OmotholTemple(StructureSettings settings) { super(settings); }
    @Override public StructureType<?> type() { return TYPE.get(); }

    @Override protected Optional<GenerationStub> findGenerationPoint(GenerationContext ctx) {
        if (ctx.chunkPos().x != 0 || ctx.chunkPos().z != 0) return Optional.empty();
        var column = ctx.chunkGenerator().getBaseColumn(4, 7, ctx.heightAccessor(), ctx.randomState());
        int y = 54;
        while (y > 2 && column.getBlock(y).isAir()) y--;
        if (column.getBlock(y).isAir()) return Optional.empty();
        var start = new BlockPos(0, y-2, 6);
        var manager = ctx.structureTemplateManager();
        for (var part : LAYOUT) {
            if (manager.get(part.id()).isEmpty()) throw new IllegalStateException("Missing temple part " + part.id());
        }
        // 旧版只在原点建立神殿。每个区块单独裁剪七个部件，避免写入未加载的相邻区块。
        return Optional.of(new GenerationStub(start, builder -> {
            for (var part : LAYOUT)
                builder.addPiece(new Part(manager, part.id(), start.offset(part.x(), 0, part.z())));
        }));
    }

    static void restore(net.minecraft.server.level.ServerLevel world, net.minecraft.server.level.ServerPlayer player) {
        var anchor = new BlockPos(4, 53, 7);
        while (anchor.getY() > 2 && world.isEmptyBlock(anchor)) anchor = anchor.below();
        var start = anchor.offset(-4, -2, -1);
        var manager = world.getStructureManager();
        for (var part : LAYOUT) if (manager.get(part.id()).isEmpty()) return;
        for (var part : LAYOUT) {
            var pos = start.offset(part.x(), 0, part.z());
            manager.get(part.id()).orElseThrow().placeInWorld(world, pos, pos, Part.settings(), world.random, 2);
        }
        RitualBlock.form(world, new BlockPos(4, 54, 85), 4, player);
        for (var target : world.players()) target.displayClientMessage(net.minecraft.network.chat.Component.literal("J'zahar: ")
                .append(net.minecraft.network.chat.Component.translatable("message.jzahar.respawn", player.getName())), false);
    }

    private static final class Part extends TemplateStructurePiece {
        private static StructurePlaceSettings settings() {
            return new StructurePlaceSettings().setIgnoreEntities(true).setLiquidSettings(LiquidSettings.IGNORE_WATERLOGGING)
                    .addProcessor(BlockIgnoreProcessor.STRUCTURE_BLOCK);
        }
        Part(StructureTemplateManager manager, ResourceLocation key, BlockPos origin) {
            super(PIECE.get(), 0, manager, key, key.toString(), settings(), origin);
        }
        Part(StructureTemplateManager manager, CompoundTag tag) {
            super(PIECE.get(), tag, manager, key -> settings());
        }
        @Override protected void handleDataMarker(String marker, BlockPos pos, ServerLevelAccessor world,
                RandomSource random, BoundingBox bounds) {
            throw new IllegalStateException("Unexpected temple marker " + marker + " at " + pos);
        }
    }
}
