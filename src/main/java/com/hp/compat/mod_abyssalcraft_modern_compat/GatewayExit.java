package com.hp.compat.mod_abyssalcraft_modern_compat;

import java.util.*;
import java.util.function.Function;
import net.minecraft.core.*;
import net.minecraft.server.level.*;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.ai.village.poi.*;
import net.minecraft.world.level.*;
import net.minecraft.world.level.dimension.DimensionType;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.portal.PortalInfo;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.common.util.ITeleporter;

final class GatewayExit implements ITeleporter {
    private final Vec3 landing;
    private final boolean rotate;
    private GatewayExit(Vec3 landing, boolean rotate) {
        this.landing = landing;
        this.rotate = rotate;
    }

    static GatewayExit find(ServerLevel world, Entity entity, Gateway portal, Direction.Axis axis) {
        double scale = DimensionType.getTeleportationScale(entity.level().dimensionType(), world.dimensionType());
        BlockPos origin = world.getWorldBorder().clampToBounds(entity.getX() * scale, entity.getY(), entity.getZ() * scale);
        var poi = world.getPoiManager();
        poi.ensureLoadedAndValid(world, origin, 128);
        var candidates = poi.getInSquare(holder -> holder.value().matchingStates().contains(portal.defaultBlockState()),
                origin, 128, PoiManager.Occupancy.ANY).map(PoiRecord::getPos)
                .filter(p -> world.getWorldBorder().isWithinBounds(p)).sorted(Comparator.comparingDouble(p -> p.distSqr(origin))).toList();
        for (BlockPos pos : candidates) {
            var state = world.getBlockState(pos);
            if (!state.is(portal) || !world.getBlockState(pos.below()).is(portal.frame())) continue;
            Direction.Axis facing = state.getValue(Gateway.AXIS);
            Direction side = facing == Direction.Axis.X ? Direction.EAST : Direction.SOUTH;
            Vec3 point = Vec3.atBottomCenterOf(pos);
            if (world.getBlockState(pos.relative(side)).is(portal)) point = point.relative(side, 0.5);
            else point = point.relative(side.getOpposite(), 0.5);
            if (world.noCollision(entity.getDimensions(entity.getPose()).makeBoundingBox(point)))
                return keep(world, pos, point, facing != axis);
        }

        // 在半径十六格内按距离找落脚处。只检查返回门涉及的区块，不扫描整片世界高度。
        Direction side = axis == Direction.Axis.X ? Direction.EAST : Direction.SOUTH;
        for (var cursor : BlockPos.spiralAround(origin, 16, Direction.EAST, Direction.SOUTH)) {
            if (!world.getWorldBorder().isWithinBounds(cursor)) continue;
            int y = world.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, cursor.getX(), cursor.getZ());
            if (y <= world.getMinBuildHeight() || y + 5 > world.getMaxBuildHeight()) continue;
            var base = new BlockPos(cursor.getX(), y, cursor.getZ());
            if (!supported(world, base, side)) continue;
            GatewayExit placed = create(world, entity, portal, base, side, false);
            if (placed != null) return placed;
        }
        // 虚空中仅在有净空时建门和两侧踏板，避免清空已有建筑。
        int floor = Mth.clamp(origin.getY(), Math.max(70, world.getMinBuildHeight() + 1), world.getMaxBuildHeight() - 10);
        for (int y = floor; y + 5 <= world.getMaxBuildHeight(); y++) {
            var base = new BlockPos(origin.getX(), y, origin.getZ());
            if (!world.getBlockState(base).isAir()) continue;
            GatewayExit placed = create(world, entity, portal, base, side, true);
            if (placed != null) return placed;
        }
        return null;
    }

    private static boolean supported(ServerLevel world, BlockPos base, Direction side) {
        for (int x = -1; x <= 2; x++) {
            var floor = base.relative(side, x).below();
            if (!world.getBlockState(floor).isFaceSturdy(world, floor, Direction.UP)) return false;
        }
        return true;
    }
    private static GatewayExit create(ServerLevel world, Entity entity, Gateway portal, BlockPos base, Direction side, boolean platform) {
        if (entity.getBbWidth() > 2 || entity.getBbHeight() > 3) return null;
        Direction outward = side.getClockWise();
        List<BlockPos> ledges = new ArrayList<>();
        for (int sign : new int[]{-1, 1}) for (int i = 0; i <= 1; i++) {
            var floor = base.relative(side, i).relative(outward, sign);
            if (!world.getWorldBorder().isWithinBounds(floor)) return null;
            for (int y = 1; y <= 3; y++) {
                var state = world.getBlockState(floor.above(y));
                if (!state.isAir()) return null;
            }
            if (platform) {
                if (!world.getBlockState(floor).isAir()) return null;
                ledges.add(floor);
            }
        }
        if (!portal.build(world, base, side, null)) return null;
        for (BlockPos pos : ledges) world.setBlockAndUpdate(pos, portal.frame().defaultBlockState());
        return keep(world, base.above(), Vec3.atBottomCenterOf(base.above()).relative(side, 0.5), false);
    }
    private static GatewayExit keep(ServerLevel world, BlockPos pos, Vec3 point, boolean rotate) {
        world.getChunkSource().addRegionTicket(TicketType.PORTAL, new ChunkPos(pos), 3, pos);
        return new GatewayExit(point, rotate);
    }
    @Override public PortalInfo getPortalInfo(Entity entity, ServerLevel world, Function<ServerLevel, PortalInfo> vanilla) {
        Vec3 speed = entity.getDeltaMovement();
        if (rotate) speed = new Vec3(-speed.z, speed.y, speed.x);
        return new PortalInfo(landing, speed, entity.getYRot() + (rotate ? 90 : 0), entity.getXRot());
    }
    @Override public Entity placeEntity(Entity entity, ServerLevel from, ServerLevel to, float yaw, Function<Boolean, Entity> place) {
        return place.apply(false);
    }
}
