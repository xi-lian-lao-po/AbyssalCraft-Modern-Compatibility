package com.hp.compat.mod_abyssalcraft_modern_compat;

import com.mojang.serialization.MapCodec;
import java.util.*;
import net.minecraft.core.*;
import net.minecraft.core.particles.*;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.*;
import net.minecraft.util.*;
import net.minecraft.world.*;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.*;
import net.minecraft.world.level.*;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.entity.*;
import net.minecraft.world.level.block.state.*;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.*;

final class RitualBlock extends BaseEntityBlock {
    enum Stone implements StringRepresentable {
        COBBLESTONE("cobblestone"),
        DARKSTONE_COBBLESTONE("darkstone_cobble"),
        ABYSSAL_STONE_BRICK("abyssalcobblestone"),
        CORALIUM_STONE_BRICK("coraliumcobblestone"),
        DREADSTONE_BRICK("dreadstonecobblestone"),
        ABYSSALNITE_STONE_BRICK("abyssalnitecobblestone"),
        ETHAXIUM_BRICK("ethaxiumbrick"),
        DARK_ETHAXIUM_BRICK("darkethaxiumbrick");
        final String base;
        Stone(String base) { this.base = base; }
        @Override public String getSerializedName() { return Catalog.RITUAL_STONES.get(ordinal()); }
        Block block() { return this == COBBLESTONE ? Blocks.COBBLESTONE : Materials.blocks.get(base).get(); }
    }
    static final EnumProperty<Stone> MATERIAL = EnumProperty.create("material", Stone.class);
    static final int[][] RING = {{-3, 0}, {0, -3}, {3, 0}, {0, 3}, {-2, 2}, {-2, -2}, {2, 2}, {2, -2}};
    // 按原判定逐格排除实心方块，未检查的格子不参与成型。
    private static final int[][] CLEAR = {
            {-3, -1}, {-3, 1}, {-4, 0}, {-4, -1}, {-4, 1}, {-3, -2}, {-3, -3},
            {-2, -3}, {-1, -3}, {-1, -4}, {0, -4}, {1, -4}, {1, -3}, {2, -3},
            {3, -3}, {3, -2}, {3, -1}, {4, -1}, {4, 0}, {4, 1}, {3, 1},
            {3, 2}, {3, 3}, {2, 3}, {1, 3}, {1, 4}, {0, 4}, {-1, 4},
            {-1, 3}, {-2, 3}, {-3, 3}, {-3, 2}, {-1, 0}, {1, 0}, {0, -1},
            {0, 1}, {-1, 1}, {-2, 0}, {-2, -1}, {-1, -1}, {-1, -2}, {0, -2},
            {1, -2}, {1, -1}, {2, -1}, {2, 0}, {2, 1}, {1, 1}, {1, 2},
            {0, 2}, {-1, 2}
    };
    private final VoxelShape shape;
    final boolean center;

    RitualBlock(boolean center) {
        super(Properties.of().mapColor(MapColor.STONE).strength(6, 12).noOcclusion().lightLevel(s -> center ? 5 : 0));
        this.center = center;
        shape = center ? box(2.4, 0, 2.4, 13.6, 16, 13.6) : box(4, 0, 4, 12, 16, 12);
        registerDefaultState(defaultBlockState().setValue(MATERIAL, Stone.COBBLESTONE));
    }

    static int tier(Level level) {
        String id = level.dimension().location().toString();
        int index = GatewayRoute.WORLDS.indexOf(id);
        if (index >= 0) return Math.min(index, 3);
        for (String rule : SurfaceOres.RITUAL_DIMENSIONS.get())
            if (rule.startsWith(id + "=")) return rule.charAt(rule.length() - 1) - '0';
        return -1;
    }

    static boolean form(Level level, BlockPos pos, int book, Player player) {
        BlockState original = level.getBlockState(pos);
        Stone stone = null;
        for (Stone candidate : Stone.values()) if (original == candidate.block().defaultBlockState()) stone = candidate;
        if (stone == null || book < stone.ordinal() / 2 || tier(level) != stone.ordinal() / 2) return false;
        var ring = new ArrayList<BlockPos>();
        for (int[] offset : RING) {
            BlockPos p = pos.offset(offset[0], 0, offset[1]);
            if (!level.hasChunkAt(p) || level.getBlockState(p) != original) return false;
            ring.add(p);
        }
        for (int[] offset : CLEAR) {
            BlockPos p = pos.offset(offset[0], 0, offset[1]);
            if (!level.hasChunkAt(p) || level.getBlockState(p).isCollisionShapeFullBlock(level, p)) return false;
        }
        boolean split = false;
        ChunkPos chunk = new ChunkPos(pos);
        for (BlockPos p : ring) if (!new ChunkPos(p).equals(chunk)) {
            split = true;
            if (level.isClientSide) level.addParticle(new BlockParticleOption(ParticleTypes.BLOCK_MARKER, Blocks.BARRIER.defaultBlockState()),
                    p.getX() + .5, p.getY() + 1.5, p.getZ() + .5, 0, 0, 0);
        }
        if (split) {
            if (level.isClientSide) player.displayClientMessage(Component.translatable("message.ritual.notsamechunk"), true);
            return false;
        }
        if (!level.isClientSide) {
            level.destroyBlock(pos, false);
            for (BlockPos p : ring) level.destroyBlock(p, false);
            level.setBlock(pos, Materials.blocks.get("ritualaltar").get().defaultBlockState().setValue(MATERIAL, stone), 2);
            BlockState pedestal = Materials.blocks.get("ritualpedestal").get().defaultBlockState().setValue(MATERIAL, stone);
            for (BlockPos p : ring) {
                level.setBlock(p, pedestal, 2);
                if (level.getBlockEntity(p) instanceof RitualNode node) node.link(pos);
            }
        }
        return true;
    }

    @Override protected MapCodec<? extends BaseEntityBlock> codec() { return MapCodec.unit(this); }
    @Override protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) { builder.add(MATERIAL); }
    @Override public VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) { return shape; }
    @Override public RenderShape getRenderShape(BlockState state) { return RenderShape.MODEL; }
    @Override public BlockEntity newBlockEntity(BlockPos pos, BlockState state) { return new RitualNode(pos, state); }
    @Override public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
        return center || level.isClientSide ? createTickerHelper(type, Storage.RITUAL.get(), RitualNode::tick) : null;
    }
    @Override protected ItemInteractionResult useItemOn(ItemStack held, BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand, BlockHitResult hit) {
        if (!(level.getBlockEntity(pos) instanceof RitualNode node)) return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
        if (player.isShiftKeyDown() && held.getItem() instanceof Tome) return ItemInteractionResult.SKIP_DEFAULT_BLOCK_INTERACTION;
        if (node.running()) return ItemInteractionResult.CONSUME;
        if (node.item.isEmpty() && !held.isEmpty()) {
            if (!level.isClientSide) {
                node.item = held.split(1);
                node.sync();
                level.playSound(null, pos, SoundEvents.ITEM_PICKUP, SoundSource.PLAYERS, .5F,
                        level.random.nextFloat() - level.random.nextFloat() * .2F + 1);
            }
            return ItemInteractionResult.sidedSuccess(level.isClientSide);
        }
        return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
    }
    @Override protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (!(level.getBlockEntity(pos) instanceof RitualNode node)) return InteractionResult.PASS;
        if (node.running()) return InteractionResult.CONSUME;
        if (node.item.isEmpty()) return InteractionResult.PASS;
        if (!level.isClientSide) {
            if (!player.getInventory().add(node.item)) return InteractionResult.FAIL;
            else if (node.item.isEmpty()) node.item = ItemStack.EMPTY;
            node.sync();
            level.playSound(null, pos, SoundEvents.ITEM_PICKUP, SoundSource.PLAYERS, .5F,
                    level.random.nextFloat() - level.random.nextFloat() * .2F + 1);
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }
    @Override public void onRemove(BlockState state, Level level, BlockPos pos, BlockState next, boolean moving) {
        if (!state.is(next.getBlock()) && !level.isClientSide && level.getBlockEntity(pos) instanceof RitualNode node)
            popResource(level, pos, node.item);
        super.onRemove(state, level, pos, next, moving);
    }
    @Override public void animateTick(BlockState state, Level level, BlockPos pos, RandomSource random) {
        if (!center || !SurfaceOres.BLOCK_PARTICLES.get()) return;
        boolean active = level.getBlockEntity(pos) instanceof RitualNode node && node.running();
        for (double x = pos.getX() + .25; x < pos.getX() + 1; x += .5)
            for (double z = pos.getZ() + .25; z < pos.getZ() + 1; z += .5) {
                level.addParticle(ParticleTypes.SMOKE, x, pos.getY() + 1.05, z, 0, 0, 0);
                level.addParticle(active ? Storage.BLUE_FLAME.get() : ParticleTypes.FLAME, x, pos.getY() + 1.05, z, 0, 0, 0);
            }
    }
}
