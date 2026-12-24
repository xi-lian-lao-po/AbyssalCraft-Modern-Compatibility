package com.hp.compat.mod_abyssalcraft_modern_compat;

import java.util.*;
import java.util.function.Function;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.*;
import net.minecraft.server.level.*;
import net.minecraft.world.effect.*;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.item.*;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.LiquidBlock;
import net.minecraft.world.level.material.PushReaction;
import net.minecraft.world.level.portal.PortalInfo;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.common.*;
import net.minecraftforge.common.util.ITeleporter;
import net.minecraftforge.entity.PartEntity;
import net.minecraftforge.event.ForgeEventFactory;
import net.minecraftforge.registries.ForgeRegistries;

abstract class GatekeeperForce extends Entity {
    private static final ResourceKey<Level> DARK = ResourceKey.create(Registries.DIMENSION, ResourceLocation.parse(GatewayRoute.WORLDS.get(4)));
    private static ForgeConfigSpec.ConfigValue<List<? extends String>> blacklist;
    UUID source;
    float attackScale = 1;

    static void configure(ForgeConfigSpec.Builder cfg) {
        blacklist = cfg.defineListAllowEmpty("blackHoleBlacklist", List.<String>of(),
                value -> value instanceof String id && ResourceLocation.tryParse(id) != null);
    }
    GatekeeperForce(EntityType<?> type, Level world) {
        super(type, world);
        blocksBuilding = true;
    }
    void launch(LivingEntity owner, Vec3 point) {
        source = owner.getUUID();
        attackScale = (float)owner.getAttributeValue(Attributes.ATTACK_DAMAGE) / 30;
        setPos(point);
        level().addFreshEntity(this);
    }
    @Override protected void defineSynchedData() {}
    @Override protected void addAdditionalSaveData(CompoundTag tag) {
        tag.putInt("Elapsed", tickCount);
        tag.putFloat("AttackScale", attackScale);
        if (source != null) tag.putUUID("Source", source);
    }
    @Override protected void readAdditionalSaveData(CompoundTag tag) {
        tickCount = Math.max(0, tag.getInt("Elapsed"));
        if (tag.contains("AttackScale")) attackScale = tag.getFloat("AttackScale");
        if (tag.hasUUID("Source")) source = tag.getUUID("Source");
    }
    @Override public PushReaction getPistonPushReaction() { return PushReaction.IGNORE; }
    @Override public boolean shouldRenderAtSqrDistance(double d) { return true; }
    @Override protected MovementEmission getMovementEmission() { return MovementEmission.NONE; }

    static boolean affected(Entity e) {
        return e.isAlive() && !(e instanceof PartEntity<?>) && !(e instanceof GatekeeperForce)
                && !(e instanceof LivingEntity living && Afflictions.listed(living, "omothol_entities"));
    }
    static void impulse(Entity e, Vec3 force) {
        if (e instanceof LivingEntity living) {
            double stability = living.getAttributeValue(Attributes.KNOCKBACK_RESISTANCE);
            force = force.scale(Math.max(0, 1 - stability) / Math.max(1, force.length() / 1.5));
        }
        e.push(force.x, force.y, force.z);
        if (e instanceof ServerPlayer) e.hurtMarked = true;
    }
    static Vec3 attraction(Entity center, Entity e, double spread, double intensity) {
        var rng = center.level().getRandom();
        Vec3 delta = center.position().subtract(e.position()).add((rng.nextDouble() * 2 - 1) * spread,
                (rng.nextDouble() * 2 - 1) * spread, (rng.nextDouble() * 2 - 1) * spread);
        return delta.scale(intensity / Math.max(.0001, delta.lengthSqr()));
    }
    private record Exit(Vec3 point) implements ITeleporter {
        @Override public PortalInfo getPortalInfo(Entity e, ServerLevel destination, Function<ServerLevel, PortalInfo> vanilla) {
            return new PortalInfo(point, Vec3.ZERO, e.getYRot(), e.getXRot());
        }
        @Override public Entity placeEntity(Entity e, ServerLevel from, ServerLevel to, float yaw, Function<Boolean, Entity> place) {
            return place.apply(false);
        }
    }
    static void transfer(LivingEntity living, ServerLevel world, boolean scatter) {
        if (!living.canChangeDimensions()) return;
        if (scatter && living.isOnPortalCooldown()) {
            living.setPortalCooldown(living.getPortalCooldown());
            return;
        }
        var server = world.getServer();
        ServerLevel target = server.getLevel(DARK);
        var rng = living.getRandom();
        if (scatter) {
            var levels = new ArrayList<ServerLevel>();
            server.getAllLevels().forEach(levels::add);
            for (int attempt = 1; attempt <= 20 && !levels.isEmpty(); attempt++) {
                var candidate = levels.get(rng.nextInt(levels.size()));
                if (attempt < 20 && candidate != world && !blacklist.get().contains(candidate.dimension().location().toString())) {
                    target = candidate;
                    break;
                }
            }
        }
        if (target == null) return;
        int delay = living instanceof Player ? SurfaceOres.PORTAL_COOLDOWN.get() : living.getPortalCooldown();
        Vec3 point = new Vec3(scatter ? rng.nextInt(100) : living.getBlockX(), 80, scatter ? rng.nextInt(100) : living.getBlockZ());
        Entity result;
        if (target == world) {
            living.teleportTo(point.x, point.y, point.z);
            result = living;
        } else result = living.changeDimension(target, new Exit(point));
        if (result instanceof LivingEntity moved) {
            moved.setPortalCooldown(delay);
            moved.setDeltaMovement(Vec3.ZERO);
            moved.fallDistance = 0;
            moved.addEffect(new MobEffectInstance(MobEffects.DAMAGE_RESISTANCE, 80, 255));
        }
    }
    static void disturb(ServerLevel world, Entity center, LivingEntity owner, int radius, boolean randomize) {
        BlockPos origin = center.blockPosition();
        if (!ForgeEventFactory.getMobGriefingEvent(world, owner)
                || randomize && !world.hasChunksAt(origin.offset(-32, -32, -32), origin.offset(32, 32, 32))) return;
        BlockPos.MutableBlockPos cursor = new BlockPos.MutableBlockPos();
        for (int x = -radius; x <= radius; x++) for (int z = -radius; z <= radius; z++)
            for (int y = -radius; y <= radius; y++) {
                cursor.setWithOffset(origin, x, y, z);
                var state = world.getBlockState(cursor);
                if (state.isAir() || randomize && world.getRandom().nextInt(10) != 0
                        || state.hasBlockEntity() || state.getDestroySpeed(world, cursor) < 0
                        || state.getBlock().getExplosionResistance() >= 600000) continue;
                var id = ForgeRegistries.BLOCKS.getKey(state.getBlock());
                if (id != null && id.getNamespace().equals(Catalog.NS) && id.getPath().startsWith("ritual")) continue;
                BlockPos pos = cursor.immutable();
                if (!state.canEntityDestroy(world, pos, owner) || !ForgeEventFactory.onEntityDestroyBlock(owner, pos, state)) continue;
                if (!randomize || state.getBlock() instanceof LiquidBlock) world.removeBlock(pos, false);
                else FallingBlockEntity.fall(world, pos, state);
            }
    }

    static final class Hole extends GatekeeperForce {
        Hole(EntityType<? extends Hole> type, Level level) { super(type, level); }
        @Override public void tick() {
            super.tick();
            if (!(level() instanceof ServerLevel world)) return;
            if (tickCount > 300) { discard(); return; }
            double speed = .05 + (tickCount - 1) * .0005;
            for (var e : world.getEntities(this, getBoundingBox().inflate(48), GatekeeperForce::affected)) {
                if (e instanceof LivingEntity living) {
                    Vec3 pull = attraction(this, e, 4, 7 * speed);
                    impulse(e, e.getY() < getY() ? pull.add(0, .025, 0) : pull);
                    if (distanceToSqr(e) <= 9 && source != null) transfer(living, world, true);
                } else {
                    impulse(e, attraction(this, e, 2, 7));
                    world.broadcastEntityEvent(e, (byte)2);
                    if (distanceToSqr(e) <= 4) e.discard();
                }
            }
            Entity owner = source == null ? null : world.getEntity(source);
            if (owner instanceof LivingEntity caster) disturb(world, this, caster, 6, true);
        }
    }

    static final class Implosion extends GatekeeperForce {
        Implosion(EntityType<? extends Implosion> type, Level world) { super(type, world); }
        @Override public void tick() {
            super.tick();
            if (!(level() instanceof ServerLevel world)) return;
            if (tickCount == 1) playSound(AbyssalMobs.JZ_CHARGE.get(), 5, 1);
            if (tickCount > 360) {
                world.levelEvent(3000, blockPosition(), 0);
                playSound(AbyssalMobs.JZ_BLAST.get(), 5, 1);
            }
            for (Entity e : world.getEntities(this, getBoundingBox().inflate(64), GatekeeperForce::affected)) {
                double scale = (64 - distanceTo(e)) / 64;
                Vec3 dir = e.position().subtract(position()).normalize();
                if (tickCount > 360) impulse(e, new Vec3(dir.x * 2.5 * scale, 1.5 + random.nextDouble(), dir.z * 2.5 * scale));
                impulse(e, dir.scale(-tickCount * .0005 * scale));
                if (distanceToSqr(e) <= 4) e.hurt(damageSources().lightningBolt(), 4 * attackScale);
            }
            if (tickCount > 360) discard();
        }
    }

    static final class Essence extends ItemEntity {
        private int elapsed;
        Essence(EntityType<? extends Essence> type, Level level) {
            super(type, level);
            setNoGravity(true);
            setDeltaMovement(Vec3.ZERO);
        }
        @Override public void tick() {
            var stack = getItem();
            if (!stack.isEmpty() && stack.onEntityItemUpdate(this)) return;
            if (stack.isEmpty()) { discard(); return; }
            baseTick();
            setDeltaMovement(Vec3.ZERO);
            if (elapsed != -32768) elapsed++;
            if (!level().isClientSide && elapsed >= lifespan) {
                int extra = ForgeEventFactory.onItemExpire(this, stack);
                if (extra < 0) discard();
                else lifespan += extra;
            }
        }
        @Override public void addAdditionalSaveData(CompoundTag tag) {
            super.addAdditionalSaveData(tag);
            tag.putShort("Age", (short)elapsed);
        }
        @Override public void readAdditionalSaveData(CompoundTag tag) {
            super.readAdditionalSaveData(tag);
            elapsed = tag.getShort("Age");
        }
        @Override public int getAge() { return elapsed; }
    }
}
