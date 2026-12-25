package com.hp.compat.mod_abyssalcraft_modern_compat;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.*;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.*;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.phys.shapes.*;

final class SolidLava extends Block {
    private static final VoxelShape COLLISION = box(0, 0, 0, 16, 14, 16);

    SolidLava() { super(Materials.blockProps().mapColor(MapColor.FIRE).strength(10, 100).requiresCorrectToolForDrops()); }

    @Override public VoxelShape getCollisionShape(BlockState state, BlockGetter world, BlockPos pos, CollisionContext context) {
        return COLLISION;
    }

    @Override public boolean isBurning(BlockState state, BlockGetter level, BlockPos pos) { return true; }

    @Override public void setPlacedBy(Level world, BlockPos pos, BlockState state, LivingEntity placer, ItemStack stack) {
        if (world.isClientSide()) return;
        world.playSound(null, pos, SoundEvents.LAVA_POP, SoundSource.BLOCKS, 0.2F + world.getRandom().nextFloat() * 0.2F,
                0.9F + world.getRandom().nextFloat() * 0.15F);
        world.scheduleTick(pos, this, 10);
    }

    @Override public void tick(BlockState state, ServerLevel world, BlockPos pos, RandomSource random) {
        if (state.is(this)) world.removeBlock(pos, false);
    }
}
