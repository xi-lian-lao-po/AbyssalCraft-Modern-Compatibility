package com.hp.compat.mod_abyssalcraft_modern_compat;

import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.structure.templatesystem.*;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

public final class VillagePalette extends StructureProcessor {
    public static final VillagePalette INSTANCE = new VillagePalette();
    static final DeferredRegister<StructureProcessorType<?>> PROCESSORS = DeferredRegister.create(Registries.STRUCTURE_PROCESSOR, Catalog.NS);
    private static final DeferredHolder<StructureProcessorType<?>, StructureProcessorType<VillagePalette>> TYPE =
            PROCESSORS.register("darklands_village", () -> () -> MapCodec.unit(INSTANCE));

    @Override protected StructureProcessorType<?> getType() { return TYPE.get(); }

    private static String replacement(BlockState state) {
        if (state.is(BlockTags.LOGS)) return "dltlog";
        if (state.is(Blocks.COBBLESTONE)) return "darkstone_cobble";
        if (state.is(BlockTags.PLANKS)) return "dltplank";
        if (state.is(Blocks.OAK_STAIRS) && ModuleOption.enabled("darklands_oak_stairs")) return "dltstairs";
        if (state.is(Blocks.COBBLESTONE_STAIRS) && ModuleOption.enabled("darkstone_cobblestone_stairs")) return "dcstairs";
        if (state.is(Blocks.OAK_FENCE)) return "dltfence";
        if ((state.is(Blocks.STONE_SLAB) || state.is(Blocks.SMOOTH_STONE_SLAB) || state.is(Blocks.COBBLESTONE_SLAB))
                && ModuleOption.enabled("darkstone_slab")) return "darkstoneslab1";
        if (state.is(Blocks.OAK_PRESSURE_PLATE)) return "dltpplate";
        return null;
    }

    @Override public StructureTemplate.StructureBlockInfo process(LevelReader level, BlockPos origin, BlockPos pivot,
            StructureTemplate.StructureBlockInfo raw, StructureTemplate.StructureBlockInfo current,
            StructurePlaceSettings settings, StructureTemplate template) {
        var pos = current.pos();
        if (settings.getBoundingBox() != null && !settings.getBoundingBox().isInside(pos)) return current;
        String name = replacement(current.state());
        if (name == null || !level.getBiome(pos).is(DarklandsFeatures.REGION)) return current;
        var adjusted = Vegetation.block(name).withPropertiesOf(current.state());
        return new StructureTemplate.StructureBlockInfo(pos, adjusted, current.nbt());
    }
}
