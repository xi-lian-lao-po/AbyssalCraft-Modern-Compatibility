package com.hp.compat.mod_abyssalcraft_modern_compat;

import java.util.*;
import net.minecraft.core.*;
import net.minecraft.server.level.*;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.*;

final class SpellMining {
    private static final List<String> STONE = List.of("darkstone", "abystone", "dreadstone", "abydreadstone", "cstone");
    private static final List<String> COBBLE = List.of("darkstone_cobble", "abyssalcobblestone", "dreadstonecobblestone",
            "abyssalnitecobblestone", "coraliumcobblestone");
    private static final Set<Block> ROCK = Set.of(Blocks.STONE, Blocks.GRANITE, Blocks.DIORITE, Blocks.ANDESITE,
            Blocks.POLISHED_ANDESITE, Blocks.POLISHED_DIORITE, Blocks.POLISHED_GRANITE);
    private static final Set<Block> MELT = Set.of(Blocks.DIRT, Blocks.COARSE_DIRT, Blocks.PODZOL, Blocks.GRAVEL,
            Blocks.SANDSTONE, Blocks.CHISELED_SANDSTONE, Blocks.CUT_SANDSTONE);

    private static BlockState entropy(BlockState state) {
        if (ROCK.contains(state.getBlock())) return Blocks.COBBLESTONE.defaultBlockState();
        for (int i = 0; i < STONE.size(); i++) {
            if (state.is(Vegetation.block(STONE.get(i)))) return Vegetation.block(COBBLE.get(i)).defaultBlockState();
            if (state.is(Vegetation.block(COBBLE.get(i)))) return Blocks.GRAVEL.defaultBlockState();
        }
        if (state.is(Blocks.COBBLESTONE)) return Blocks.GRAVEL.defaultBlockState();
        if (state.is(Blocks.GRAVEL)) return Blocks.SAND.defaultBlockState();
        if (state.is(Blocks.SAND) || state.is(Blocks.RED_SAND)) return Blocks.AIR.defaultBlockState();
        return null;
    }
    private static BlockState melt(BlockState state) {
        if (state.is(Blocks.WATER)) return Blocks.AIR.defaultBlockState();
        if (state.is(Vegetation.block("cstone"))) return Vegetation.block("cwater").defaultBlockState().setValue(LiquidBlock.LEVEL, 7);
        if (ROCK.contains(state.getBlock()) || MELT.contains(state.getBlock()) || state.is(Vegetation.block("dreadlandsdirt"))
                || state.is(Vegetation.block("monolithstone")) || state.is(Vegetation.block("omotholstone"))
                || STONE.stream().anyMatch(k -> state.is(Vegetation.block(k)))) return Vegetation.block("solidlava").defaultBlockState();
        return null;
    }
    private static BlockState lining(BlockState state) {
        if (state.is(Blocks.COBBLESTONE)) return Blocks.STONE.defaultBlockState();
        for (int i = 0; i < COBBLE.size(); i++) if (state.is(Vegetation.block(COBBLE.get(i))))
            return Vegetation.block(STONE.get(i)).defaultBlockState();
        if (state.is(Blocks.SAND)) return Blocks.GLASS.defaultBlockState();
        if (state.is(Blocks.RED_SAND)) return Blocks.RED_STAINED_GLASS.defaultBlockState();
        if (state.is(Vegetation.block("abyssalsand"))) return Vegetation.block("abyssalsandglass").defaultBlockState();
        return null;
    }
    private static List<BlockPos> plane(BlockPos center, Direction.Axis axis, int radius) {
        var cells = new ArrayList<BlockPos>();
        for (int i = radius; i >= -radius; i--) for (int j = radius; j >= -radius; j--) {
            if (radius == 2 && Math.max(Math.abs(i), Math.abs(j)) != 2) continue;
            cells.add(switch (axis) {
                case X -> center.offset(0, j, i);
                case Y -> center.offset(i, 0, j);
                case Z -> center.offset(i, j, 0);
            });
        }
        return cells;
    }
    static boolean cast(ServerLevel world, ServerPlayer user, boolean mining) {
        if (!(user.pick(16, 1, true) instanceof BlockHitResult hit) || hit.getType() != HitResult.Type.BLOCK) return false;
        BlockPos origin = hit.getBlockPos();
        if (!mining) {
            var result = entropy(world.getBlockState(origin));
            if (result == null || !world.mayInteract(user, origin)) return false;
            world.destroyBlock(origin, false);
            world.setBlockAndUpdate(origin, result);
            Vec3 vector = Vec3.atCenterOf(origin).subtract(user.position());
            Vec3 direction = vector.normalize();
            for (int n = 0; n < vector.length() * 15; n++) {
                Vec3 point = user.position().add(direction.scale(n / 15D));
                world.sendParticles(Storage.STREAM.get(), point.x, point.y, point.z, 0, direction.x * .1, .15, direction.z * .1, 1);
            }
            for (int i = 0; i < 9; i++) {
                var stack = user.getInventory().getItem(i);
                if (stack.getItem() instanceof PotentialItem source) {
                    source.store(stack, source.energy(stack) + 5 + world.getRandom().nextInt(5));
                    break;
                }
            }
            return true;
        }
        var dir = hit.getDirection().getOpposite();
        if (plane(origin, dir.getAxis(), 1).stream().noneMatch(p -> world.mayInteract(user, p) && melt(world.getBlockState(p)) != null)) return false;
        float spent = 0;
        for (int depth = 0; depth <= 128 && spent < 500; depth++) {
            var center = origin.relative(dir, depth);
            if (!world.isInWorldBounds(center)) break;
            for (int radius = 1; radius <= 2; radius++) for (var p : plane(center, dir.getAxis(), radius)) {
                if (!world.mayInteract(user, p)) continue;
                var previous = world.getBlockState(p);
                var output = radius == 1 ? melt(previous) : lining(previous);
                if (output == null && radius == 1 && lining(previous) != null) output = Blocks.AIR.defaultBlockState();
                if (output == null) continue;
                spent += previous.getDestroySpeed(world, p) * (previous.getFluidState().isEmpty() ? 2 : .5F);
                if (depth == 0) world.destroyBlock(p, false);
                world.setBlockAndUpdate(p, output);
                if (output.getBlock() instanceof SolidLava block) block.setPlacedBy(world, p, output, user, ItemStack.EMPTY);
                if (spent >= 500) break;
            }
        }
        return true;
    }
}
