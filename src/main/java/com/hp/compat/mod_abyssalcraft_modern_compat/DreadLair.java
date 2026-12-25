package com.hp.compat.mod_abyssalcraft_modern_compat;

import com.mojang.serialization.MapCodec;
import java.util.*;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.*;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.level.levelgen.structure.templatesystem.*;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate.StructureBlockInfo;

final class DreadLair {
    private record Part(String name, int x, int y, int z) {
        String path() { return "chagarothlair/chagarothlair_" + name; }
    }
    private static final List<Part> PARTS = List.of(
            new Part("front", -8, -2, -22), new Part("middle", -8, -17, -54),
            new Part("middle_left", -24, 1, -41), new Part("middle_right", 9, 1, -41),
            new Part("back", -9, -18, -84));
    private static final int[] GEMS = {0, 1, 2, 3, 4, 5, 6, 7, 8, 11, 12, 13, 14, 15, 16, 17, 18, 19, 20, 24};

    static void generate(ServerLevel world, BlockPos altar) {
        var templates = new ArrayList<StructureTemplate>();
        for (var part : PARTS) {
            var id = ResourceLocation.fromNamespaceAndPath(Catalog.NS, part.path());
            var template = world.getServer().getStructureManager().get(id);
            if (template.isEmpty()) {
                com.mojang.logging.LogUtils.getLogger().error("Missing Cha'garoth lair component {}", id);
                return;
            }
            templates.add(template.get());
        }
        for (var viewer : world.players()) viewer.displayClientMessage(Component.literal("Cha'garoth: ")
                .append(Component.translatable("message.dreadaltartop.spawn")), false);
        for (int i = 0; i < PARTS.size(); i++) {
            var part = PARTS.get(i);
            var template = templates.get(i);
            var start = altar.offset(part.x(), part.y(), part.z());
            var cracks = new HashSet<BlockPos>();
            for (var pos : LegacyParts.bricks(part.path()))
                if (world.random.nextInt(10) <= 3) cracks.add(pos);
            var settings = new StructurePlaceSettings().setIgnoreEntities(true).setLiquidSettings(LiquidSettings.IGNORE_WATERLOGGING)
                    .addProcessor(BlockIgnoreProcessor.STRUCTURE_BLOCK).addProcessor(new Cracks(cracks));
            if (!template.placeInWorld(world, start, start, settings, RandomSource.create(start.asLong()), 2)) {
                com.mojang.logging.LogUtils.getLogger().error("Failed to place {} at {}", part.path(), start);
                return;
            }
            if (!part.name().equals("middle")) continue;
            for (var marker : template.filterBlocks(start, settings, Blocks.STRUCTURE_BLOCK)) {
                if (marker.nbt() == null || !"chest".equals(marker.nbt().getString("metadata"))) continue;
                world.removeBlock(marker.pos(), false);
                if (world.getBlockEntity(marker.pos().below()) instanceof ChestBlockEntity chest) treasure(chest, world.random);
            }
        }
    }
    private static void treasure(ChestBlockEntity chest, RandomSource random) {
        boolean egg = random.nextInt(10) == 0 && ModuleOption.enabled("foodstuff");
        var item = new ItemStack(egg ? Materials.items.get("friedegg").get() : Items.DIRT);
        item.set(DataComponents.CUSTOM_NAME, Component.literal("The Legendary Treasure of The Dreadlands").withStyle(ChatFormatting.GOLD));
        chest.setItem(13, item);
        if (random.nextInt(100) != 0) return;
        for (int i = 0; i < GEMS.length; i++) {
            String crystal = Catalog.LEGACY.get("crystal/" + GEMS[i]);
            chest.setItem(i < 13 ? i : i + 1, new ItemStack(Materials.items.get(crystal).get()));
        }
        chest.setItem(21, new ItemStack(Materials.items.get("oc").get()));
    }
    private static final class Cracks extends StructureProcessor {
        private final Set<BlockPos> cracked;
        Cracks(Set<BlockPos> cracked) { this.cracked = cracked; }
        @Override protected StructureProcessorType<Cracks> getType() { return () -> MapCodec.unit(this); }
        @Override public StructureBlockInfo process(LevelReader level, BlockPos pos, BlockPos pivot, StructureBlockInfo original,
                StructureBlockInfo current, StructurePlaceSettings settings, StructureTemplate template) {
            if (!cracked.contains(original.pos()) || !current.state().is(Vegetation.block("dreadbrick"))) return current;
            return new StructureBlockInfo(current.pos(), Vegetation.block("cracked_dreadbrick").defaultBlockState(), null);
        }
    }
}
