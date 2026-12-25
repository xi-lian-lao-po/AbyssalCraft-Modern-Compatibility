package com.hp.compat.mod_abyssalcraft_modern_compat;

import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.*;
import net.minecraft.server.level.*;
import net.minecraft.sounds.*;
import net.minecraft.world.Clearable;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.level.*;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.gameevent.GameEvent;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.event.EventHooks;
import net.neoforged.neoforge.event.tick.LevelTickEvent;

final class DeathbombQueue extends SavedData {
    private static final TicketType<ChunkPos> LOAD = TicketType.create("abyssalcraft_odb", Comparator.comparingLong(ChunkPos::toLong), 40);
    private static final int REMOVE = Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE | Block.UPDATE_SUPPRESS_DROPS;
    private final Deque<Job> jobs = new ArrayDeque<>();

    private static DeathbombQueue get(ServerLevel level) {
        return level.getDataStorage().computeIfAbsent(new SavedData.Factory<>(DeathbombQueue::new, DeathbombQueue::load), "abyssalcraft_odb");
    }
    private static DeathbombQueue load(CompoundTag data, HolderLookup.Provider registries) {
        var queue = new DeathbombQueue();
        for (var tag : data.getList("Blasts", Tag.TAG_COMPOUND)) {
            var row = (CompoundTag)tag;
            int size = row.getInt("Radius");
            boolean anti = row.getBoolean("Antimatter");
            if (anti ? size < 40 || size > 200 : size < 80 || size > 800) throw new IllegalArgumentException("Invalid ODB radius " + size);
            var job = new Job(new Vec3(row.getDouble("X"), row.getDouble("Y"), row.getDouble("Z")), size, anti);
            job.chunk = row.getInt("Chunk");
            job.section = row.getInt("Section");
            job.delay = row.getInt("Delay");
            queue.jobs.add(job);
        }
        return queue;
    }
    @Override public CompoundTag save(CompoundTag data, HolderLookup.Provider registries) {
        var entries = new ListTag();
        for (Job job : jobs) {
            var row = new CompoundTag();
            row.putDouble("X", job.center.x);
            row.putDouble("Y", job.center.y);
            row.putDouble("Z", job.center.z);
            row.putInt("Radius", job.size);
            row.putBoolean("Antimatter", job.anti);
            row.putInt("Chunk", job.chunk);
            row.putInt("Section", job.section);
            row.putInt("Delay", job.delay);
            entries.add(row);
        }
        data.put("Blasts", entries);
        return data;
    }

    static void ignite(ServerLevel world, OblivionCore.Primed source) {
        start(world, source, SurfaceOres.ODB_SIZE.get(), false, true);
    }
    static void annihilate(ServerLevel world, Entity source, boolean terrain) {
        start(world, source, SurfaceOres.ANTI_SIZE.get(), true, terrain);
    }
    private static void start(ServerLevel world, Entity source, int size, boolean anti, boolean terrain) {
        Vec3 center = source.position();
        var blast = new Explosion(world, source, center.x, center.y, center.z, size, false,
                terrain ? Explosion.BlockInteraction.DESTROY : Explosion.BlockInteraction.KEEP);
        if (EventHooks.onExplosionStart(world, blast)) return;
        world.gameEvent(source, GameEvent.EXPLODE, center);
        CoreExplosion.damage(world, source, blast, size);
        world.playSound(null, center.x, center.y, center.z, SoundEvents.GENERIC_EXPLODE.value(), SoundSource.BLOCKS, 4,
                .7F * (1 + (world.random.nextFloat() - world.random.nextFloat()) * .2F));
        world.sendParticles(ParticleTypes.EXPLOSION_EMITTER, center.x, center.y, center.z, 1, 0, 0, 0, 0);
        if (!terrain) return;
        var queue = get(world);
        var job = new Job(center, size, anti);
        job.blast = blast;
        queue.jobs.add(job);
        queue.setDirty();
    }
    static void tick(LevelTickEvent.Post event) {
        if (!(event.getLevel() instanceof ServerLevel world)) return;
        var queue = get(world);
        var job = queue.jobs.peek();
        if (job == null) return;
        if (SurfaceOres.NO_ODB.get() && !job.anti) {
            job = queue.jobs.stream().filter(candidate -> candidate.anti).findFirst().orElse(null);
            if (job == null) return;
        }
        if (job.advance(world)) queue.jobs.remove(job);
        queue.setDirty();
    }

    private static final class Job {
        final Vec3 center;
        final int size;
        final boolean anti;
        final BlockPos origin;
        final BlastShape shape;
        private List<ChunkPos> order;
        private Explosion blast;
        private int chunk, section, delay = 10;

        Job(Vec3 center, int size, boolean anti) {
            this.anti = anti;
            this.center = center;
            this.size = size;
            origin = BlockPos.containing(center);
            shape = new BlastShape(size);
        }
        private long distance(ChunkPos pos) {
            long dx = Math.max(0, Math.max(pos.getMinBlockX() - origin.getX(), origin.getX() - pos.getMinBlockX() - 15));
            long dz = Math.max(0, Math.max(pos.getMinBlockZ() - origin.getZ(), origin.getZ() - pos.getMinBlockZ() - 15));
            return dx * dx + dz * dz;
        }
        private static LevelChunk request(ServerLevel world, ChunkPos pos) {
            var source = world.getChunkSource();
            source.addRegionTicket(LOAD, pos, 0, pos);
            return source.getChunkNow(pos.x, pos.z);
        }
        boolean advance(ServerLevel world) {
            if (order == null) order = ChunkPos.rangeClosed(new ChunkPos(origin), (size + 15) / 16)
                    .filter(pos -> distance(pos) <= (size + .5) * (size + .5))
                    .sorted(Comparator.comparingLong(this::distance)).toList();
            if (blast == null) blast = new Explosion(world, null, center.x, center.y, center.z, size, false, Explosion.BlockInteraction.DESTROY);
            if (chunk >= order.size()) {
                if (anti) return true;
                if (delay > 0) { delay--; return false; }
                return finish(world);
            }
            // 每维度共用时间预算，区块加载交给票据系统，避免在主线程等待整个爆区。
            long end = System.nanoTime() + 4_000_000L;
            int height = (int)(size * .6 + .5);
            int low = Math.max(0, world.getSectionIndex(origin.getY() - height));
            int high = Math.min(world.getSectionsCount() - 1, world.getSectionIndex(origin.getY() + height));
            do {
                var pos = order.get(chunk);
                var current = request(world, pos);
                if (current == null) break;
                section = Math.max(low, section);
                if (section <= high) clear(world, current, pos, section++);
                if (section > high) {
                    world.getChunkSource().removeRegionTicket(LOAD, pos, 0, pos);
                    chunk++;
                    section = 0;
                }
            } while (chunk < order.size() && System.nanoTime() < end);
            return false;
        }

        private void clear(ServerLevel world, LevelChunk current, ChunkPos pos, int sy) {
            var layer = current.getSection(sy);
            if (layer.hasOnlyAir()) return;
            int bottom = world.getSectionYFromSectionIndex(sy) << 4;
            var cursor = new BlockPos.MutableBlockPos();
            var list = blast.getToBlow();
            list.clear();
            for (int x = 0; x < 16; x++) for (int z = 0; z < 16; z++) for (int y = 0; y < 16; y++) {
                var state = layer.getBlockState(x, y, z);
                if (state.isAir()) continue;
                cursor.set(pos.getMinBlockX() + x, bottom + y, pos.getMinBlockZ() + z);
                if (shape.classify(cursor.getX() - origin.getX(), cursor.getY() - origin.getY(), cursor.getZ() - origin.getZ()) == 0)
                    continue;
                if (state.getExplosionResistance(world, cursor, blast) < 600000) list.add(cursor.immutable());
            }
            if (list.isEmpty()) return;
            EventHooks.onExplosionDetonate(world, blast, new ArrayList<>(), size * 2);
            for (var point : List.copyOf(list)) {
                if (point.getX() >> 4 != pos.x || point.getZ() >> 4 != pos.z || point.getY() >> 4 != bottom >> 4) continue;
                var state = current.getBlockState(point);
                if (state.isAir() || state.getExplosionResistance(world, point, blast) >= 600000) continue;
                if (state.hasBlockEntity()) Clearable.tryClear(world.getBlockEntity(point));
                if (world.setBlock(point, Blocks.AIR.defaultBlockState(), REMOVE) && anti
                        && shape.classify(point.getX() - origin.getX(), point.getY() - origin.getY(), point.getZ() - origin.getZ()) == 2
                        && world.getBlockState(point.below()).isCollisionShapeFullBlock(world, point.below())
                        && world.random.nextInt(3) == 0)
                    world.setBlockAndUpdate(point, Vegetation.block("antiwater").defaultBlockState());
            }
            list.clear();
        }

        private boolean finish(ServerLevel world) {
            var mid = new ChunkPos(origin);
            for (int x = -8; x <= 8; x += 8) for (int z = -8; z <= 8; z += 8)
                if (request(world, new ChunkPos(origin.offset(x, 0, z))) == null) return false;
            var floor = blast.getToBlow();
            floor.clear();
            for (int x = -8; x <= 8; x++) for (int z = -8; z <= 8; z++) {
                var pos = origin.offset(x, 0, z);
                if (world.getBlockState(pos).getExplosionResistance(world, pos, blast) < 600000) floor.add(pos);
            }
            EventHooks.onExplosionDetonate(world, blast, new ArrayList<>(), size * 2);
            for (var pos : floor) if (pos.getY() == origin.getY() && Math.abs(pos.getX() - origin.getX()) <= 8
                    && Math.abs(pos.getZ() - origin.getZ()) <= 8 && world.getBlockState(pos).getExplosionResistance(world, pos, blast) < 600000)
                world.setBlock(pos, Blocks.OBSIDIAN.defaultBlockState(), Block.UPDATE_ALL);
            var boss = AbyssalMobs.SACTHOTH.get().create(world);
            if (boss != null) {
                boss.moveTo(center.x, center.y + 1, center.z);
                boss.finalizeSpawn(world, world.getCurrentDifficultyAt(origin.above()), MobSpawnType.TRIGGERED, null);
                if (world.addFreshEntity(boss)) Sacthoth.announce(world);
            }
            world.getChunkSource().removeRegionTicket(LOAD, mid, 0, mid);
            return true;
        }
    }
}
