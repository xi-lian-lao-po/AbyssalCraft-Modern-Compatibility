package com.hp.compat.mod_abyssalcraft_modern_compat;

import java.util.*;
import net.minecraft.core.*;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;

final class PotentialNetwork {
    private final List<BlockPos> collectors = new ArrayList<>();
    private long lastScan = -1;

    void invalidate() { lastScan = -1; }
    private static EnergyNode collector(Level level, BlockPos pos) {
        if (level.hasChunkAt(pos) && level.getBlockEntity(pos) instanceof EnergyNode node
                && (node.spec.kind().equals("collector") || node.spec.kind().equals("pedestal"))) return node;
        return null;
    }
    static boolean nearSource(Level level, BlockPos pos) {
        for (Direction face : Direction.values()) {
            BlockPos other = pos.relative(face);
            if (level.hasChunkAt(other) && level.getBlockEntity(other) instanceof Charm.Target) return true;
        }
        return level.getBlockEntity(pos.above(2)) instanceof Charm.Target || level.getBlockEntity(pos.below(2)) instanceof Charm.Target;
    }
    static int pillars(Level level, BlockPos pos) {
        int count = 0;
        while (count < 2 && level.getBlockState(pos.below(count + 1)).is(Vegetation.block("monolithpillar"))) count++;
        if (level.getBlockEntity(pos) instanceof Statue.Source source) count += source.siteRange();
        return count;
    }
    static boolean drainCollectors(ServerLevel world, BlockPos worldPosition, int range) {
        int height = pillars(world, worldPosition);
        int radius = 3 + height + range / 2;
        boolean drained = false;
        for (int x = -radius; x <= radius; x++) for (int y = 0; y <= height; y++) for (int z = -radius; z <= radius; z++) {
            BlockPos point = worldPosition.offset(x, -y, z);
            EnergyNode node = collector(world, point);
            if (node == null) continue;
            node.extract(node.stored() / (world.getRandom().nextInt(4) == 0 ? 1 : 4));
            world.sendParticles(ParticleTypes.LARGE_SMOKE, point.getX() + 0.5, point.getY() + 0.75,
                    point.getZ() + 0.5, 3, 0.2, 0.3, 0.2, 0);
            drained = true;
        }
        return drained;
    }
    private void locate(Level level, BlockPos pos, int range) {
        collectors.clear();
        lastScan = level.getGameTime();
        int pillars = pillars(level, pos);
        int radius = 3 + pillars + range / 2;
        for (int x = -radius; x <= radius; x++) for (int y = 0; y <= pillars; y++) for (int z = -radius; z <= radius; z++) {
            if (Math.abs(x) <= 2 && Math.abs(z) <= 2) continue;
            BlockPos point = pos.offset(x, -y, z);
            if (collector(level, point) != null) collectors.add(point);
            if (collectors.size() == 20) return;
        }
    }

    float distribute(ServerLevel world, BlockPos pos, int range, int period, float quanta, float available, Runnable onTransfer) {
        if (lastScan < 0 || world.getGameTime() - lastScan >= 200) locate(world, pos, range);
        float sent = 0;
        outer: for (BlockPos point : collectors) {
            if (sent >= available) break;
            if (world.getRandom().nextInt(period) != 0) continue;
            EnergyNode target = collector(world, point);
            if (target == null || target.room() <= 0) continue;
            for (Direction face : Direction.values()) if (collector(world, point.relative(face)) != null) continue outer;
            float amount = target.receive(Math.min(available - sent, quanta));
            if (amount <= 0) continue;
            sent += amount;
            onTransfer.run();
            stream(world, pos, point);
        }
        return sent;
    }

    // 方块事件仅传两个字节。近距离逐格表示，远端粒子以两格为步长。
    static void stream(ServerLevel world, BlockPos from, BlockPos to) {
        int x = to.getX() - from.getX(), y = to.getY() - from.getY(), z = to.getZ() - from.getZ();
        int scale = Math.max(Math.abs(x), Math.max(Math.abs(y), Math.abs(z))) > 15 ? 2 : 1;
        int bits = (x / scale + 16) | ((y / scale + 16) << 5) | ((z / scale + 16) << 10) | ((scale - 1) << 15);
        world.blockEvent(from, world.getBlockState(from).getBlock(), bits & 255, bits >>> 8);
    }

    static boolean receive(Level level, BlockPos pos, int id, int data) {
        if (level != null && level.isClientSide()) {
            int bits = (id & 255) | ((data & 255) << 8);
            int scale = 1 + (bits >>> 15);
            EnergyMote.emit(level, pos, ((bits & 31) - 16) * scale, (((bits >>> 5) & 31) - 16) * scale,
                    (((bits >>> 10) & 31) - 16) * scale);
        }
        return true;
    }
}
