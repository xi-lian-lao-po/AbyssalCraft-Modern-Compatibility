package com.hp.compat.mod_abyssalcraft_modern_compat;

import com.mojang.serialization.MapCodec;
import java.util.List;
import net.minecraft.core.*;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.*;
import net.minecraft.world.*;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.*;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.*;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.entity.*;
import net.minecraft.world.level.block.state.*;
import net.minecraft.world.level.block.state.properties.DirectionProperty;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.*;

class EnergyBlock extends BaseEntityBlock {
    final Catalog.Potential spec;
    private final VoxelShape shape;
    static final DirectionProperty FACING = DirectionalBlock.FACING;

    static EnergyBlock create(Catalog.Potential spec) {
        return spec.kind().equals("relay") ? new Relay(spec) : new EnergyBlock(spec);
    }
    private EnergyBlock(Catalog.Potential spec) {
        super(Properties.of().mapColor(MapColor.STONE).strength(6, 12).noOcclusion().requiresCorrectToolForDrops());
        this.spec = spec;
        shape = switch (spec.kind()) {
            case "sacrifice" -> box(2.4, 0, 2.4, 13.6, 14.4, 13.6);
            case "collector" -> box(4, 0, 4, 12, 12.8, 12);
            case "container" -> box(0, 0, 0, 16, 12, 16);
            default -> box(4, 0, 4, 12, 16, 12);
        };
    }
    @Override protected MapCodec<? extends BaseEntityBlock> codec() { return MapCodec.unit(this); }
    @Override public VoxelShape getShape(BlockState state, BlockGetter world, BlockPos pos, CollisionContext ctx) { return shape; }
    @Override public RenderShape getRenderShape(BlockState state) { return RenderShape.MODEL; }
    @Override public BlockEntity newBlockEntity(BlockPos pos, BlockState state) { return new EnergyNode(pos, state); }
    @Override public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
        return level.isClientSide || spec.kind().equals("collector") ? null :
                createTickerHelper(type, Storage.ENERGY.get(), EnergyNode::tick);
    }
    @Override public void setPlacedBy(Level level, BlockPos pos, BlockState state, LivingEntity placer, ItemStack stack) {
        if (!level.isClientSide && level.getBlockEntity(pos) instanceof EnergyNode node && stack.getItem() instanceof Portable portable) {
            node.receive(portable.energy(stack));
            var data = StackData.read(stack);
            if (node.rending != null && !data.isEmpty()) node.rending.read(data);
            if (node.sacrifice != null && !data.isEmpty()) {
                node.sacrifice.read(data);
                node.setChanged();
                node.syncDisplay();
            }
        }
    }
    @Override protected ItemInteractionResult useItemOn(ItemStack held, BlockState state, Level world, BlockPos pos, Player player, InteractionHand hand, BlockHitResult hit) {
        if (world.getBlockEntity(pos) instanceof EnergyNode node && node.displayItem() && node.getItem(0).isEmpty() && !held.isEmpty()) {
            if (!world.isClientSide) {
                node.setItem(0, held.split(1));
                node.syncDisplay();
                world.playSound(null, pos, SoundEvents.ITEM_PICKUP, SoundSource.PLAYERS, 0.5F,
                        1 + world.random.nextFloat() - world.random.nextFloat() * 0.2F);
            }
            return ItemInteractionResult.sidedSuccess(world.isClientSide);
        }
        return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
    }
    @Override protected InteractionResult useWithoutItem(BlockState state, Level world, BlockPos pos, Player player, BlockHitResult hit) {
        if (!(world.getBlockEntity(pos) instanceof EnergyNode node)) return InteractionResult.PASS;
        if (spec.kind().equals("container") || spec.kind().equals("rending")) {
            if (!world.isClientSide) player.openMenu(node);
        } else if (spec.kind().equals("relay")) {
            if (!world.isClientSide) world.setBlockAndUpdate(pos, state.cycle(FACING));
        } else if (node.displayItem() && !node.getItem(0).isEmpty()) {
            if (!world.isClientSide) {
                if (!player.getInventory().add(node.getItem(0))) return InteractionResult.FAIL;
                node.setItem(0, ItemStack.EMPTY);
                node.syncDisplay();
                world.playSound(null, pos, SoundEvents.ITEM_PICKUP, SoundSource.PLAYERS, 0.5F,
                        1 + world.random.nextFloat() - world.random.nextFloat() * 0.2F);
            }
        } else return InteractionResult.PASS;
        return InteractionResult.sidedSuccess(world.isClientSide);
    }
    @Override public void animateTick(BlockState state, Level level, BlockPos pos, net.minecraft.util.RandomSource random) {
        if (spec.kind().equals("sacrifice") && level.getBlockEntity(pos) instanceof EnergyNode node && node.sacrifice.cooling())
            level.addParticle(net.minecraft.core.particles.ParticleTypes.LAVA, pos.getX() + 0.5, pos.getY() + 1, pos.getZ() + 0.5, 0, 0, 0);
    }
    @Override public void onRemove(BlockState state, Level world, BlockPos pos, BlockState next, boolean moving) {
        if (!next.is(this) && !world.isClientSide && world.getBlockEntity(pos) instanceof EnergyNode node)
            Containers.dropContents(world, pos, node);
        super.onRemove(state, world, pos, next, moving);
    }

    private static final class Relay extends EnergyBlock {
        private static final VoxelShape[] SHAPES = {
                box(1.6, 6.4, 1.6, 14.4, 16, 14.4), box(1.6, 0, 1.6, 14.4, 9.6, 14.4),
                box(1.6, 1.6, 6.4, 14.4, 14.4, 16), box(1.6, 1.6, 0, 14.4, 14.4, 9.6),
                box(6.4, 1.6, 1.6, 16, 14.4, 14.4), box(0, 1.6, 1.6, 9.6, 14.4, 14.4)
        };
        Relay(Catalog.Potential spec) {
            super(spec);
            registerDefaultState(defaultBlockState().setValue(FACING, Direction.NORTH));
        }
        @Override protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) { builder.add(FACING); }
        @Override public BlockState getStateForPlacement(BlockPlaceContext ctx) {
            return defaultBlockState().setValue(FACING, ctx.getClickedFace());
        }
        @Override public VoxelShape getShape(BlockState state, BlockGetter world, BlockPos pos, CollisionContext ctx) {
            return SHAPES[state.getValue(FACING).get3DDataValue()];
        }
        @Override public BlockState rotate(BlockState state, Rotation rotation) {
            return state.setValue(FACING, rotation.rotate(state.getValue(FACING)));
        }
        @Override public BlockState mirror(BlockState state, Mirror mirror) { return rotate(state, mirror.getRotation(state.getValue(FACING))); }
    }

    static final class Portable extends BlockItem implements PotentialItem {
        private final Catalog.Potential spec;
        Portable(EnergyBlock block) {
            super(block, new Item.Properties());
            spec = block.spec;
        }
        @Override public int capacity(ItemStack stack) { return spec.capacity(); }
        @Override public boolean canCharge(ItemStack stack) {
            return !spec.kind().equals("sacrifice") && PotentialItem.super.canCharge(stack);
        }
        ItemStack full() {
            ItemStack stack = getDefaultInstance();
            store(stack, spec.capacity());
            return stack;
        }
        @Override public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> lines, TooltipFlag flag) {
            super.appendHoverText(stack, context, lines, flag);
            lines.add(Component.literal((int)energy(stack) + "/" + spec.capacity() + " PE"));
            if (spec.kind().equals("rending")) {
                for (var channel : RendingStaff.Channel.values())
                    lines.add(Component.translatable(channel.translation).append(": " + channel.energy(stack) + "/" + channel.capacity()));
            }
            if (spec.range() > 0) lines.add(Component.translatable("ac.amplifier.range").append(": " + spec.range()));
        }
    }
}
