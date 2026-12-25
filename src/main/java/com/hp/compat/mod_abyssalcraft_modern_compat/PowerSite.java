package com.hp.compat.mod_abyssalcraft_modern_compat;

import com.mojang.serialization.MapCodec;
import java.util.*;
import net.minecraft.core.*;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.*;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.entity.*;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;

final class PowerSite extends BaseEntityBlock {
    private static final List<Direction> CARDINAL = List.of(Direction.NORTH, Direction.SOUTH, Direction.WEST, Direction.EAST);
    enum Shape {
        BASIC(2), TOTEMPOLE(3), ARCHWAY(1);
        final int bonus;
        Shape(int bonus) { this.bonus = bonus; }
        String key() { return name().toLowerCase(Locale.ROOT); }
        List<BlockPos> nodes(BlockPos pos) {
            return switch (this) {
                case BASIC -> List.of(pos.north(), pos.south(), pos.west(), pos.east());
                case TOTEMPOLE -> List.of(pos.above(), pos.above(2), pos.above(3));
                case ARCHWAY -> List.of(pos.above());
            };
        }
        private boolean any(Level level, BlockPos anchor, int distance, Class<?> type) {
            for (var direction : CARDINAL) if (type.isInstance(level.getBlockState(anchor.relative(direction, distance)).getBlock())) return true;
            return false;
        }
        boolean matches(Level level, BlockPos center) {
            for (var pos : nodes(center)) if (!(level.getBlockState(pos).getBlock() instanceof Statue)) return false;
            if (this == BASIC) {
                for (int x = -1; x <= 1; x++) for (int z = -1; z <= 1; z++) {
                    if (!level.getBlockState(center.offset(x, -2, z)).is(Vegetation.block("monolithstone"))) return false;
                    String name = x != 0 && z != 0 ? "monolithpillar" : "monolithstone";
                    if (!level.getBlockState(center.offset(x, -1, z)).is(Vegetation.block(name))) return false;
                }
            } else if (this == ARCHWAY) {
                // 原判定逐层接受四向任一墙体，上方台阶和楼梯可以来自不同模组。
                for (int y = 0; y <= 2; y++) if (!any(level, center.above(y), 2, WallBlock.class)) return false;
                var beam = center.above(3);
                if (!(level.getBlockState(beam).getBlock() instanceof SlabBlock)
                        && !any(level, beam, 1, StairBlock.class) && !any(level, beam, 2, StairBlock.class)) return false;
                var crown = center.above(4);
                return level.getBlockState(crown).getBlock() instanceof SlabBlock
                        || any(level, crown, 1, SlabBlock.class) || any(level, crown, 2, SlabBlock.class);
            }
            return true;
        }
        boolean loaded(Level level, BlockPos pos) {
            int d = this == BASIC ? 1 : this == ARCHWAY ? 2 : 0;
            for (int x = -d; x <= d; x += Math.max(1, 2*d))
                for (int z = -d; z <= d; z += Math.max(1, 2*d)) if (!level.hasChunkAt(pos.offset(x, 0, z))) return false;
            return true;
        }
    }
    PowerSite() { super(Materials.blockProps().mapColor(MapColor.STONE).strength(6, 24)); }
    @Override protected MapCodec<? extends BaseEntityBlock> codec() { return MapCodec.unit(this); }
    @Override public RenderShape getRenderShape(BlockState state) { return RenderShape.MODEL; }
    @Override public BlockEntity newBlockEntity(BlockPos pos, BlockState state) { return new Base(pos, state); }
    @Override protected ItemStack getCloneItemStack(LevelReader level, BlockPos pos, BlockState state, boolean includeData) {
        return new ItemStack(Vegetation.block("monolithstone"));
    }
    static boolean form(Level level, BlockPos pos) {
        if (!level.getBlockState(pos).is(Vegetation.block("monolithstone"))) return false;
        for (Shape shape : Shape.values()) if (shape.loaded(level, pos) && shape.matches(level, pos)) {
            if (level.isClientSide()) return true;
            if (!level.setBlockAndUpdate(pos, Vegetation.block("multiblock").defaultBlockState())
                    || !(level.getBlockEntity(pos) instanceof Base base)) return false;
            base.shape = shape;
            base.setChanged();
            base.apply(true);
            return true;
        }
        return false;
    }
    @Override public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
        return level.isClientSide() ? null : createTickerHelper(type, Storage.SITE.get(), Base::tick);
    }
    static final class Base extends BlockEntity {
        private Shape shape;
        private int delay;
        private boolean valid;
        Base(BlockPos pos, BlockState state) { super(Storage.SITE.get(), pos, state); }
        @Override protected void loadAdditional(ValueInput input) {
            super.loadAdditional(input);
            shape = null;
            String saved = input.getStringOr("Structure", "");
            for (var variant : Shape.values()) if (variant.key().equals(saved)) shape = variant;
            valid = shape != null && input.getBooleanOr("Valid", false);
        }
        @Override protected void saveAdditional(ValueOutput output) {
            super.saveAdditional(output);
            if (shape != null) output.putString("Structure", shape.key());
            output.putBoolean("Valid", valid);
        }
        @Override public void preRemoveSideEffects(BlockPos pos, BlockState state) {
            if (level != null && !level.isClientSide()) apply(false);
            super.preRemoveSideEffects(pos, state);
        }
        boolean owns(BlockPos pos) { return valid && shape != null && shape.nodes(worldPosition).contains(pos); }
        private void apply(boolean next) {
            if (shape == null || level == null) return;
            if (valid != next) { valid = next; setChanged(); }
            for (var pos : shape.nodes(worldPosition)) if (level.hasChunkAt(pos) && level.getBlockEntity(pos) instanceof Statue.Source source)
                source.attach(worldPosition, valid ? shape.bonus : 0);
        }
        private static void tick(Level level, BlockPos pos, BlockState state, Base base) {
            if (base.shape == null || --base.delay > 0) return;
            base.delay = 100;
            if (base.shape.loaded(level, pos)) base.apply(base.shape.matches(level, pos));
        }
    }
}
