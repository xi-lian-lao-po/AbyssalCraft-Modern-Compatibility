package com.hp.compat.mod_abyssalcraft_modern_compat;

import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.*;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.*;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.*;

final class DreadAltar extends Block {
    private static final VoxelShape TOP = box(3.2, 0, 3.2, 12.8, 11.2, 12.8);
    private final boolean top;
    DreadAltar(boolean top) {
        super(Materials.blockProps().mapColor(MapColor.STONE).strength(30, 300).noOcclusion().requiresCorrectToolForDrops());
        this.top = top;
    }
    @Override public VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return top ? TOP : Shapes.block();
    }
    @Override protected void entityInside(BlockState state, Level level, BlockPos pos, Entity entity, InsideBlockEffectApplier effectApplier, boolean isPrecise) {
        if (!level.isClientSide() && entity instanceof LivingEntity living && !Afflictions.DREAD.get().immune(living))
            living.addEffect(new MobEffectInstance(Afflictions.DREAD, 100));
    }
    @Override public void setPlacedBy(Level level, BlockPos pos, BlockState state, LivingEntity placer, ItemStack stack) {
        if (placer instanceof ServerPlayer player) check(player, pos, false);
    }
    @Override protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (!top) return InteractionResult.PASS;
        if (player instanceof ServerPlayer server) check(server, pos, true);
        return InteractionResult.SUCCESS;
    }
    private void check(ServerPlayer player, BlockPos pos, boolean activate) {
        var world = player.level();
        Component hint;
        if (!world.dimension().identifier().toString().equals(Catalog.PREFIX + "dreadlands"))
            hint = Component.translatable("message.dreadaltar.error." + (activate ? 3 : 1));
        else if (!world.getBiome(pos).unwrapKey().orElseThrow().identifier().toString().equals(Catalog.PREFIX + "dreadlands_mountains"))
            hint = Component.translatable("message.dreadaltar.error.2");
        else if (!top || !world.getBlockState(pos.below()).is(Vegetation.block("dreadaltarbottom"))) return;
        else if (pos.getY() != 41)
            hint = Component.translatable(pos.getY() < 41 ? "message.dreadaltar.up" : "message.dreadaltar.down", Math.abs(pos.getY() - 41));
        else if (!activate) hint = Component.translatable("message.dreadaltartop.enter");
        else {
            if (world.mayInteract(player, pos)) DreadLair.generate(world, pos);
            return;
        }
        player.sendSystemMessage(hint, false);
    }
}
