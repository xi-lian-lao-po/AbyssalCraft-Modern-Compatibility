package com.hp.compat.mod_abyssalcraft_modern_compat;

import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.protocol.game.ClientboundExplodePacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.random.WeightedList;
import net.minecraft.world.Clearable;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Explosion;
import net.minecraft.world.level.ServerExplosion;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.gameevent.GameEvent;
import net.minecraft.world.phys.*;
import net.neoforged.neoforge.event.EventHooks;

final class CoreExplosion {
    private static final int RADIUS = 16;
    private static final BlastShape SHAPE = new BlastShape(RADIUS);
    private static final int REMOVE = Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE | Block.UPDATE_SUPPRESS_DROPS;

    static void detonate(ServerLevel world, OblivionCore.Primed source) {
        Vec3 center = source.position();
        var blast = new ServerExplosion(world, source, null, null, center, RADIUS, false, Explosion.BlockInteraction.DESTROY);
        if (EventHooks.onExplosionStart(world, blast)) return;
        world.gameEvent(source, GameEvent.EXPLODE, center);
        BlockPos origin = source.blockPosition();
        Set<BlockPos> shell = new HashSet<>();
        var positions = new ArrayList<BlockPos>();
        var cursor = new BlockPos.MutableBlockPos();
        for (int dx = -RADIUS; dx <= RADIUS; dx++) for (int dz = -RADIUS; dz <= RADIUS; dz++) {
            cursor.setWithOffset(origin, dx, 0, dz);
            if (!world.hasChunkAt(cursor)) continue;
            for (int dy = -10; dy <= 10; dy++) {
                int layer = SHAPE.classify(dx, dy, dz);
                if (layer == 0) continue;
                cursor.setWithOffset(origin, dx, dy, dz);
                if (world.isOutsideBuildHeight(cursor)) continue;
                var state = world.getBlockState(cursor);
                if (state.isAir() || state.getExplosionResistance(world, cursor, blast) >= 600000) continue;
                BlockPos point = cursor.immutable();
                positions.add(point);
                if (layer == 2) shell.add(point);
            }
        }

        damage(world, source, blast, RADIUS, positions);

        // 只处理事件最终保留的坐标。内部走区块更新路径，外壳触发方块自身的爆炸回调。
        for (var pos : List.copyOf(positions)) {
            if (!world.hasChunkAt(pos)) continue;
            var state = world.getBlockState(pos);
            if (state.isAir() || state.getExplosionResistance(world, pos, blast) >= 600000) continue;
            if (shell.contains(pos)) state.onBlockExploded(world, pos, blast);
            else {
                if (state.hasBlockEntity() && world.getBlockEntity(pos) instanceof Clearable clearable) clearable.clearContent();
                world.setBlock(pos, Blocks.AIR.defaultBlockState(), REMOVE);
            }
        }
        // 方块变化由区块系统同步，避免客户端再次清除方块或多次收到击退。
        for (var player : world.players()) if (player.distanceToSqr(center) < 4096)
            player.connection.send(new ClientboundExplodePacket(center, RADIUS, 0,
                    Optional.ofNullable(blast.getHitPlayers().get(player)),
                    ParticleTypes.EXPLOSION_EMITTER, SoundEvents.GENERIC_EXPLODE, WeightedList.of()));
    }

    static void damage(ServerLevel world, Entity source, ServerExplosion blast, int radius, List<BlockPos> positions) {
        var center = source.position();
        int diameter = 2 * radius;
        int width = 2 * (diameter + 1);
        var entities = world.getEntities(source, AABB.ofSize(center, width, width, width));
        EventHooks.onExplosionDetonate(world, blast, entities, positions);
        for (var entity : entities) {
            if (entity.ignoreExplosion(blast)) continue;
            double distance = Math.sqrt(entity.distanceToSqr(center)) / diameter;
            if (distance > 1) continue;
            Vec3 offset = new Vec3(entity.getX(), entity.getEyeY(), entity.getZ()).subtract(center);
            if (offset.lengthSqr() == 0) continue;
            Vec3 direction = offset.normalize();
            double force = 1 - distance;
            entity.hurtServer(world, Explosion.getDefaultDamageSource(world, source), (int)((force * force + force) * 3.5 * diameter + 1));
            double impulse = entity instanceof LivingEntity mob ?
                    force * (1.0 - mob.getAttributeValue(Attributes.EXPLOSION_KNOCKBACK_RESISTANCE)) : 1;
            entity.setDeltaMovement(entity.getDeltaMovement().add(direction.scale(impulse)));
            if (entity instanceof Player player && !player.isSpectator() && !(player.isCreative() && player.getAbilities().flying))
                blast.getHitPlayers().put(player, direction.scale(force));
        }
    }
}
