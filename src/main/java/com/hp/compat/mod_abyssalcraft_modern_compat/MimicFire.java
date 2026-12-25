package com.hp.compat.mod_abyssalcraft_modern_compat;

import net.minecraft.core.*;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.BiomeTags;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.*;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.gamerules.GameRules;

final class MimicFire extends FireBlock {
    private static final Direction[] BURN_ORDER = {Direction.EAST, Direction.WEST, Direction.DOWN, Direction.UP, Direction.NORTH, Direction.SOUTH};

    MimicFire() {
        super(Materials.blockProps(Properties.ofFullCopy(Blocks.FIRE).noLootTable())
                .overrideDescription(Blocks.FIRE.getDescriptionId()));
    }
    @Override public boolean isBurning(BlockState state, BlockGetter world, BlockPos pos) { return true; }
    @Override protected BlockState updateShape(BlockState state, LevelReader world, ScheduledTickAccess ticks,
            BlockPos pos, Direction face, BlockPos other, BlockState neighbor, RandomSource random) {
        // 原版的邻居更新会按基底重新选择原版火或灵魂火，拟态火必须保留自身和年龄。
        return canSurvive(state, world, pos) ? getStateForPlacement(world, pos).setValue(AGE, state.getValue(AGE))
                : Blocks.AIR.defaultBlockState();
    }
    @Override protected void onPlace(BlockState state, Level world, BlockPos pos, BlockState old, boolean moving) {
        if (old.is(this)) return;
        world.scheduleTick(pos, this, 1 + world.getRandom().nextInt(10));
        super.onPlace(state, world, pos, old, moving);
    }

    @Override protected void tick(BlockState state, ServerLevel world, BlockPos pos, RandomSource random) {
        if (world.getGameRules().get(GameRules.FIRE_SPREAD_RADIUS_AROUND_PLAYER) == 0) return;
        if (!canSurvive(state, world, pos) || world.isRaining() && isNearRain(world, pos)) {
            world.removeBlock(pos, false);
            return;
        }
        int age = state.getValue(AGE);
        if (age < 4) world.setBlock(pos, state.setValue(AGE, age + random.nextInt(3) / 2), UPDATE_INVISIBLE);
        world.scheduleTick(pos, this, 1 + random.nextInt(10));
        boolean fuel = false;
        for (var dir : Direction.values()) if (canCatchFire(world, pos.relative(dir), dir.getOpposite())) {
            fuel = true;
            break;
        }
        if (!fuel) {
            if (age > 3 || !world.getBlockState(pos.below()).isFaceSturdy(world, pos.below(), Direction.UP))
                world.removeBlock(pos, false);
            return;
        }
        if (!canCatchFire(world, pos.below(), Direction.UP) && age >= 4 && random.nextInt(4) == 0) {
            world.removeBlock(pos, false);
            return;
        }
        if (random.nextFloat() >= .2F) return;
        boolean humid = world.environmentAttributes().getValue(net.minecraft.world.attribute.EnvironmentAttributes.INCREASED_FIRE_BURNOUT, pos);
        for (var dir : BURN_ORDER) {
            var at = pos.relative(dir);
            var block = world.getBlockState(at);
            var face = dir.getOpposite();
            int chance = (dir.getAxis() == Direction.Axis.Y ? 250 : 300) - (humid ? 50 : 0);
            if (random.nextInt(chance) >= block.getFlammability(world, at, face)) continue;
            block.onCaughtFire(world, at, face, null);
            if (random.nextInt(age + 10) < 5 && !world.isRainingAt(at)) ignite(world, at, random, age, 15);
            else world.removeBlock(at, false);
        }
        for (int x = -1; x <= 1; x++) for (int z = -1; z <= 1; z++) for (int y = -1; y <= 4; y++) {
            if (x == 0 && y == 0 && z == 0) continue;
            var at = pos.offset(x, y, z);
            if (!world.isEmptyBlock(at)) continue;
            int flammable = 0;
            for (var dir : Direction.values()) {
                var neighbor = at.relative(dir);
                flammable = Math.max(flammable, world.getBlockState(neighbor).getFlammability(world, neighbor, dir.getOpposite()));
            }
            if (flammable == 0) continue;
            int chance = (flammable + 40 + world.getDifficulty().getId() * 7) / (age + 30);
            if (humid) chance /= 2;
            if (chance > 0 && random.nextInt(Math.max(1, y) * 100) <= chance && (!world.isRaining() || !isNearRain(world, at)))
                ignite(world, at, random, age, 4);
        }
    }
    private void ignite(ServerLevel world, BlockPos at, RandomSource random, int age, int cap) {
        int next = Math.min(cap, age + random.nextInt(5) / 4);
        world.setBlock(at, getStateForPlacement(world, at).setValue(AGE, next), UPDATE_ALL);
    }
}
