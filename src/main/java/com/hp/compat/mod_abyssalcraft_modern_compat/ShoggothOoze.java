package com.hp.compat.mod_abyssalcraft_modern_compat;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.*;
import net.minecraft.world.level.*;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.MapColor;

final class ShoggothOoze extends SnowLayerBlock {
    ShoggothOoze() {
        super(Materials.blockProps().mapColor(MapColor.COLOR_BLACK).randomTicks().strength(1, 1).sound(SoundType.SLIME_BLOCK).noOcclusion());
    }
    @Override protected boolean canSurvive(BlockState state, LevelReader level, BlockPos pos) {
        BlockPos below = pos.below();
        BlockState support = level.getBlockState(below);
        if (support.is(Vegetation.block("monolithstone"))) return false;
        return support.is(BlockTags.LEAVES) || support.is(this) && support.getValue(LAYERS) == 8 || support.isSolidRender();
    }
    @Override protected void entityInside(BlockState state, Level level, BlockPos pos, Entity entity,
            InsideBlockEffectApplier effectApplier, boolean isPrecise) {
        if (EntityType.getKey(entity.getType()).toString().equals(Catalog.PREFIX + "lessershoggoth")) return;
        entity.setDeltaMovement(entity.getDeltaMovement().multiply(0.4, 1, 0.4));
        if (!level.isClientSide() && entity instanceof LivingEntity living) {
            if (living.tickCount % 60 == 0) corrode(living, EquipmentSlot.LEGS);
            if (living.tickCount % 40 == 0) corrode(living, EquipmentSlot.FEET);
        }
    }
    private static void corrode(LivingEntity entity, EquipmentSlot slot) {
        var item = entity.getItemBySlot(slot);
        if (!item.isEmpty() && Outfit.wearing(entity, slot) != Outfit.ETHAXIUM)
            item.hurtAndBreak(1, entity, slot);
    }
    @Override protected void randomTick(BlockState state, ServerLevel world, BlockPos pos, RandomSource random) {
        if (!SurfaceOres.OOZE_EXPIRES.get() || random.nextInt(10) != 0 || world.getMaxLocalRawBrightness(pos.above()) < 13) return;
        int layers = state.getValue(LAYERS);
        if (layers < 8) {
            world.setBlockAndUpdate(pos, layers == 1 ? Blocks.AIR.defaultBlockState() : state.setValue(LAYERS, layers - 1));
            return;
        }
        Block ground = switch (world.dimension().identifier().toString()) {
            case "abyssalcraft:abyssal_wasteland" -> Vegetation.block("abyssalsand");
            case "abyssalcraft:dreadlands" -> Vegetation.block("dreadlandsdirt");
            case "abyssalcraft:omothol" -> Vegetation.block("omotholstone");
            case "abyssalcraft:dark_realm" -> Vegetation.block("darkstone");
            case "minecraft:the_nether" -> Blocks.NETHERRACK;
            case "minecraft:the_end" -> Blocks.END_STONE;
            default -> Blocks.DIRT;
        };
        world.setBlockAndUpdate(pos, ground.defaultBlockState());
    }
}
