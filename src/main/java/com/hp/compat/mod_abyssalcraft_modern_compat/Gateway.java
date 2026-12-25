package com.hp.compat.mod_abyssalcraft_modern_compat;

import java.util.*;
import net.minecraft.core.*;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.*;
import net.minecraft.server.level.*;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.ai.village.poi.PoiType;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.*;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.gamerules.GameRules;
import net.minecraft.world.level.material.PushReaction;
import net.minecraft.world.level.portal.TeleportTransition;
import net.minecraft.world.phys.AABB;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.registries.DeferredRegister;

final class Gateway extends NetherPortalBlock {
    private record Cell(int x, int y, boolean frame) {
        static Cell decode(String line) {
            String[] values = line.split(" ");
            return new Cell(Integer.parseInt(values[0]), Integer.parseInt(values[1]), values[2].equals("frame"));
        }
    }
    private static final List<Cell> LAYOUT = Catalog.lines("gateway_frame").stream().map(Cell::decode).toList();
    private static final List<String> MOBS = List.of("abyssalzombie", "dreadling", "jzaharminion");
    private static final DeferredRegister<PoiType> POINTS = DeferredRegister.create(Registries.POINT_OF_INTEREST_TYPE, Catalog.NS);
    static void register(IEventBus bus) {
        for (String id : GatewayRoute.PORTALS) POINTS.register(id, () -> new PoiType(
                Set.copyOf(Vegetation.block(id).getStateDefinition().getPossibleStates()), 0, 1));
        POINTS.register(bus);
        NeoForge.EVENT_BUS.addListener(GatewayFlame::extinguish);
    }

    final int type;
    Gateway(int type) {
        super(Materials.blockProps().noCollision().randomTicks().strength(-1).sound(SoundType.GLASS)
                .lightLevel(state -> 11).pushReaction(PushReaction.BLOCK).noLootTable());
        this.type = type;
    }
    Block frame() { return Vegetation.block(GatewayRoute.FRAMES.get(type)); }

    boolean build(ServerLevel world, BlockPos bottom, Direction side, UseOnContext use) {
        BlockState edge = frame().defaultBlockState();
        BlockState center = defaultBlockState().setValue(AXIS, side.getAxis());
        Map<BlockPos, BlockState> previous = new LinkedHashMap<>();
        Map<BlockPos, BlockState> changes = new LinkedHashMap<>();
        for (Cell cell : LAYOUT) {
            var pos = bottom.relative(side, cell.x).above(cell.y);
            if (!world.isInWorldBounds(pos) || !world.getWorldBorder().isWithinBounds(pos) || !world.hasChunkAt(pos)) return false;
            var state = world.getBlockState(pos);
            if (!state.canBeReplaced() || state.hasBlockEntity() || use == null && !state.getFluidState().isEmpty()) return false;
            if (use != null && (!world.mayInteract(use.getPlayer(), pos)
                    || !use.getPlayer().mayUseItemAt(pos, use.getClickedFace(), use.getItemInHand()))) return false;
            previous.put(pos, state);
            changes.put(pos, cell.frame ? edge : center);
        }
        // 全部写完再通知邻居，门内方块不能在边框尚未完成时接受更新。
        int flags = Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE;
        List<BlockPos> placed = new ArrayList<>();
        for (var entry : changes.entrySet()) {
            if (!world.setBlock(entry.getKey(), entry.getValue(), flags)) {
                for (BlockPos pos : placed) world.setBlock(pos, previous.get(pos), flags);
                return false;
            }
            placed.add(entry.getKey());
        }
        for (var pos : placed) world.updateNeighborsAt(pos, changes.get(pos).getBlock());
        return true;
    }

    private boolean same(BlockState state, Direction side) {
        return state.is(this) && state.getValue(AXIS) == side.getAxis();
    }
    private record Frame(BlockPos base, int width, int height) {}
    private boolean matches(BlockState state, Direction side, GatewayFlame flame) {
        return flame == null ? same(state, side) : state.isAir() || state.is(flame);
    }
    private boolean intact(LevelReader level, BlockPos pos, Direction side) {
        return findFrame(level, pos, side, null) != null;
    }
    boolean ignite(ServerLevel world, BlockPos pos, GatewayFlame flame) {
        for (var side : List.of(Direction.EAST, Direction.SOUTH)) {
            var frame = findFrame(world, pos, side, flame);
            if (frame == null) continue;
            var portal = defaultBlockState().setValue(AXIS, side.getAxis());
            for (int y = 0; y < frame.height; y++) for (int x = 0; x < frame.width; x++)
                world.setBlock(frame.base.above(y).relative(side, x), portal, UPDATE_CLIENTS | UPDATE_KNOWN_SHAPE);
            return true;
        }
        return false;
    }
    private Frame findFrame(LevelReader level, BlockPos pos, Direction side, GatewayFlame flame) {
        var left = side.getOpposite();
        for (int i = 0; i < 21 && matches(level.getBlockState(pos.below()), side, flame); i++) pos = pos.below();
        for (int i = 0; i < 21 && matches(level.getBlockState(pos.relative(left)), side, flame); i++) pos = pos.relative(left);
        Block material = frame();
        int width = 0;
        while (width <= 21 && matches(level.getBlockState(pos.relative(side, width)), side, flame)) {
            if (!level.getBlockState(pos.relative(side, width).below()).is(material)) return null;
            width++;
        }
        if (width < 2 || width > 21) return null;
        for (int height = 0; height <= 21; height++) {
            var row = pos.above(height);
            boolean top = level.getBlockState(row).is(material);
            if (top && height < 3) return null;
            if (!top && (!level.getBlockState(row.relative(left)).is(material)
                    || !level.getBlockState(row.relative(side, width)).is(material))) return null;
            for (int x = 0; x < width; x++) {
                BlockState state = level.getBlockState(row.relative(side, x));
                if (top ? !state.is(material) : !matches(state, side, flame)) return null;
            }
            if (top) return new Frame(pos, width, height);
        }
        return null;
    }
    @Override protected BlockState updateShape(BlockState state, LevelReader world, ScheduledTickAccess ticks,
                                               BlockPos pos, Direction direction, BlockPos adjacent, BlockState neighbor,
                                               RandomSource random) {
        Direction.Axis axis = state.getValue(AXIS);
        if (direction.getAxis().isHorizontal() && direction.getAxis() != axis) return state;
        Direction side = axis == Direction.Axis.X ? Direction.EAST : Direction.SOUTH;
        return same(neighbor, side) || intact(world, pos, side) ? state : Blocks.AIR.defaultBlockState();
    }

    @Override public void animateTick(BlockState state, Level world, BlockPos pos, RandomSource random) {}
    @Override protected void randomTick(BlockState state, ServerLevel world, BlockPos pos, RandomSource random) {
        if (world.dimension().identifier().toString().equals(GatewayRoute.WORLDS.get(type + 1))
                || !world.getGameRules().get(GameRules.SPAWN_MOBS)
                || random.nextInt(2000) >= world.getDifficulty().getId()) return;
        if (SurfaceOres.PORTAL_NEAR_PLAYER.get() && world.getNearestPlayer(pos.getX(), pos.getY(), pos.getZ(), 32, false) == null) return;
        var mob = EntityType.byString(Catalog.PREFIX + MOBS.get(type)).orElse(null);
        if (mob == null || world.getEntitiesOfClass(LivingEntity.class, new AABB(pos).inflate(16), e -> e.getType() == mob).size() >= 10) return;
        while (pos.getY() > world.getMinY() && world.getBlockState(pos).is(this)) pos = pos.below();
        if (!world.getBlockState(pos).isFaceSturdy(world, pos, Direction.UP)) return;
        Entity spawned = mob.spawn(world, pos.above(), EntitySpawnReason.STRUCTURE);
        if (spawned != null) spawned.setPortalCooldown();
    }
    @Override public int getPortalTransitionTime(ServerLevel world, Entity entity) { return 0; }
    @Override public Portal.Transition getLocalTransition() { return Portal.Transition.NONE; }
    @Override public TeleportTransition getPortalDestination(ServerLevel world, Entity entity, BlockPos pos) {
        if (!entity.isAlive() || entity.isPassenger() || entity.isVehicle()
                || entity.getType() == EntityType.WITHER || entity.getType() == EntityType.ENDER_DRAGON
                || entity.getBbWidth() > 2 || entity.getBbHeight() > 3) return null;
        String destination = GatewayRoute.destination(type, world.dimension().identifier().toString());
        var target = world.getServer().getLevel(ResourceKey.create(Registries.DIMENSION, Identifier.parse(destination)));
        if (target == null || !entity.canTeleport(world, target)) return null;
        BlockState state = world.getBlockState(pos);
        Direction.Axis axis = state.hasProperty(AXIS) ? state.getValue(AXIS) : Direction.Axis.X;
        return GatewayExit.find(target, entity, this, axis);
    }
    @Override protected void entityInside(BlockState state, Level level, BlockPos pos, Entity entity,
                                          InsideBlockEffectApplier effectApplier, boolean isPrecise) {
        if (!(level instanceof ServerLevel world) || !entity.isAlive() || entity.isPassenger() || entity.isVehicle()
                || entity.getType() == EntityType.WITHER || entity.getType() == EntityType.ENDER_DRAGON) return;
        String destination = GatewayRoute.destination(type, world.dimension().identifier().toString());
        var target = world.getServer().getLevel(ResourceKey.create(Registries.DIMENSION, Identifier.parse(destination)));
        if (target == null || !entity.canTeleport(world, target)) return;
        int cooldown = entity instanceof ServerPlayer ? SurfaceOres.PORTAL_COOLDOWN.get() : entity.getDimensionChangingDelay();
        if (entity.isOnPortalCooldown()) {
            entity.setPortalCooldown(cooldown);
            return;
        }
        if (entity.getBbWidth() > 2 || entity.getBbHeight() > 3) return;
        var exit = GatewayExit.find(target, entity, this, state.getValue(AXIS));
        if (exit == null) {
            entity.setPortalCooldown(20);
            return;
        }
        entity.setPortalCooldown(cooldown);
        var moved = entity.teleport(exit);
        if (moved != null) moved.setPortalCooldown(cooldown);
        com.mojang.logging.LogUtils.getLogger().debug("Gateway {} transferred {} from {} to {} at {} with cooldown {}",
                type, entity.getUUID(), world.dimension().identifier(), destination, moved == null ? null : moved.blockPosition(), cooldown);
    }
}
