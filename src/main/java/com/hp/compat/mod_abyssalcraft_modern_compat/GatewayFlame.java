package com.hp.compat.mod_abyssalcraft_modern_compat;

import net.minecraft.core.*;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.*;
import net.minecraft.util.RandomSource;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent.LeftClickBlock;
import net.minecraft.world.effect.*;
import net.minecraft.world.entity.*;
import net.minecraft.world.level.*;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.shapes.*;

final class GatewayFlame extends Block {
    static void extinguish(LeftClickBlock event) {
        var face = event.getFace();
        var player = event.getEntity();
        if (face == null || event.getAction() != LeftClickBlock.Action.START || player.isSpectator()) return;
        var world = event.getLevel();
        var pos = event.getPos().relative(face);
        if (!player.isWithinBlockInteractionRange(event.getPos(), 1.5) || !world.hasChunkAt(pos)) return;
        var fire = world.getBlockState(pos).getBlock();
        if (!(fire instanceof GatewayFlame || fire instanceof MimicFire) || !world.mayInteract(player, pos)
                || !player.mayUseItemAt(pos, face, player.getMainHandItem())) return;
        event.setCanceled(true);
        if (world instanceof ServerLevel server && server.removeBlock(pos, false))
            server.playSound(null, pos, SoundEvents.FIRE_EXTINGUISH, SoundSource.BLOCKS, .5F,
                    2.6F + (server.getRandom().nextFloat() - server.getRandom().nextFloat()) * .8F);
    }
    private final int kind;
    GatewayFlame(int kind) {
        super(Materials.blockProps(Properties.ofFullCopy(Blocks.FIRE).noLootTable()));
        this.kind = kind;
    }
    @Override public boolean isBurning(BlockState state, BlockGetter world, BlockPos pos) { return true; }
    @Override public VoxelShape getShape(BlockState state, BlockGetter world, BlockPos pos, CollisionContext context) {
        return Shapes.empty();
    }
    @Override protected BlockState updateShape(BlockState state, LevelReader world, ScheduledTickAccess ticks,
            BlockPos pos, Direction face, BlockPos other, BlockState neighbor, RandomSource random) {
        return face == Direction.DOWN && !neighbor.isFaceSturdy(world, other, Direction.UP) ? Blocks.AIR.defaultBlockState() : state;
    }
    @Override protected void entityInside(BlockState state, Level world, BlockPos pos, Entity entity,
            InsideBlockEffectApplier effectApplier, boolean isPrecise) {
        if (world.isClientSide() || !(entity instanceof LivingEntity living)) return;
        if (kind == 2) living.addEffect(new MobEffectInstance(MobEffects.BLINDNESS, 100));
        else {
            var plague = kind == 0 ? Afflictions.CORAL : Afflictions.DREAD;
            if (!plague.get().immune(living)) living.addEffect(new MobEffectInstance(plague, 100));
        }
    }
    @Override protected void onPlace(BlockState state, Level level, BlockPos pos, BlockState old, boolean moving) {
        if (!(level instanceof ServerLevel world) || old.is(this)) return;
        var gate = (Gateway)Vegetation.block(GatewayRoute.PORTALS.get(kind));
        if (gate.ignite(world, pos, this)) return;
        if (!world.getBlockState(pos.below()).isFaceSturdy(world, pos.below(), Direction.UP)) world.removeBlock(pos, false);
        else world.scheduleTick(pos, this, 30 + world.getRandom().nextInt(10));
    }
}
