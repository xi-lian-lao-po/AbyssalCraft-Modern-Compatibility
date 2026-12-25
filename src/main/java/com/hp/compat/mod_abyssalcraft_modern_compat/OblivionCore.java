package com.hp.compat.mod_abyssalcraft_modern_compat;

import net.minecraft.core.*;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.*;
import net.minecraft.world.*;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.item.PrimedTnt;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.*;
import net.minecraft.world.entity.projectile.arrow.AbstractArrow;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.*;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.gameevent.GameEvent;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.level.redstone.Orientation;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.*;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;
import org.jspecify.annotations.Nullable;

final class OblivionCore extends TntBlock {
    private static final DeferredRegister<EntityType<?>> TYPES = DeferredRegister.create(Registries.ENTITY_TYPE, Catalog.NS);
    static final DeferredHolder<EntityType<?>, EntityType<Primed>> TYPE = TYPES.register("primedodbcore",
            () -> EntityType.Builder.<Primed>of(Primed::new, MobCategory.MISC)
                    .sized(0.98F, 0.98F).clientTrackingRange(5).updateInterval(3)
                    .build(ResourceKey.create(Registries.ENTITY_TYPE, Identifier.fromNamespaceAndPath(Catalog.NS, "primedodbcore"))));
    static final DeferredHolder<EntityType<?>, EntityType<Primed>> BOMB = TYPES.register("primedodb",
            () -> EntityType.Builder.<Primed>of(Primed::new, MobCategory.MISC)
                    .sized(.98F, .98F).clientTrackingRange(5).updateInterval(3)
                    .build(ResourceKey.create(Registries.ENTITY_TYPE, Identifier.fromNamespaceAndPath(Catalog.NS, "primedodb"))));
    static void register(IEventBus bus) {
        TYPES.register(bus);
        NeoForge.EVENT_BUS.addListener(DeathbombQueue::tick);
        NeoForge.EVENT_BUS.addListener(RitualTerrain::tick);
    }
    private final boolean complete;
    private static final VoxelShape BOMB_SHAPE = box(1.6, 0, 1.6, 16, 12.8, 16);
    private static final VoxelShape SHAPE = box(4, 0, 4, 12, 16, 12);
    OblivionCore(boolean complete) {
        super(Materials.blockProps().mapColor(MapColor.COLOR_PURPLE).sound(SoundType.METAL)
                .strength(3, 0).requiresCorrectToolForDrops().noOcclusion());
        this.complete = complete;
    }
    @Override public VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return complete ? BOMB_SHAPE : SHAPE;
    }
    @Override protected void onPlace(BlockState state, Level level, BlockPos pos, BlockState old, boolean moved) {
        if (!SurfaceOres.NO_ODB.get()) super.onPlace(state, level, pos, old, moved);
    }
    @Override protected void neighborChanged(BlockState state, Level level, BlockPos pos, Block other,
            @Nullable Orientation orientation, boolean moved) {
        if (!SurfaceOres.NO_ODB.get()) super.neighborChanged(state, level, pos, other, orientation, moved);
    }
    @Override protected InteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos,
            Player player, InteractionHand hand, BlockHitResult hit) {
        return SurfaceOres.NO_ODB.get() ? InteractionResult.TRY_WITH_EMPTY_HAND
                : super.useItemOn(stack, state, level, pos, player, hand, hit);
    }
    @Override protected void onProjectileHit(Level level, BlockState state, BlockHitResult hit, Projectile projectile) {
        if (!SurfaceOres.NO_ODB.get() && projectile instanceof AbstractArrow) super.onProjectileHit(level, state, hit, projectile);
    }
    @Override public boolean onCaughtFire(BlockState state, Level level, BlockPos pos, @Nullable Direction face, @Nullable LivingEntity igniter) {
        return prime(level, pos, igniter, false);
    }
    @Override public void wasExploded(ServerLevel level, BlockPos pos, Explosion blast) {
        prime(level, pos, blast.getIndirectSourceEntity(), true);
    }
    private boolean prime(Level level, BlockPos pos, @Nullable LivingEntity owner, boolean chain) {
        if (!(level instanceof ServerLevel world) || SurfaceOres.NO_ODB.get()) return false;
        var core = new Primed(complete ? BOMB.get() : TYPE.get(), level);
        core.snapTo(pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5);
        double angle = level.getRandom().nextDouble() * Math.PI * 2;
        core.setDeltaMovement(-Math.sin(angle) * 0.02, 0.2, -Math.cos(angle) * 0.02);
        int duration = complete ? 200 : 40;
        core.setFuse(chain ? duration / 8 + level.getRandom().nextInt(duration / 4) : duration);
        core.igniter = owner;
        if (world.addFreshEntity(core)) {
            if (!chain) {
                world.playSound(null, pos, SoundEvents.TNT_PRIMED, SoundSource.BLOCKS, 1, 1);
                world.gameEvent(owner, GameEvent.PRIME_FUSE, pos);
            }
            return true;
        }
        return false;
    }

    static final class Primed extends PrimedTnt {
        private static final DustParticleOptions CYAN = new DustParticleOptions(0x00FFFF, 1);
        private LivingEntity igniter;
        Primed(EntityType<? extends Primed> type, Level world) {
            super(type, world);
            setFuse(complete() ? 200 : 40);
        }
        boolean complete() { return getType() == BOMB.get(); }
        @Override public LivingEntity getOwner() { return igniter; }
        @Override public EntityDimensions getDimensions(Pose pose) { return super.getDimensions(pose).withEyeHeight(0); }
        @Override public void tick() {
            setDeltaMovement(getDeltaMovement().add(0, -0.04, 0));
            move(MoverType.SELF, getDeltaMovement());
            setDeltaMovement(getDeltaMovement().scale(0.98));
            if (onGround()) setDeltaMovement(getDeltaMovement().multiply(0.7, -0.5, 0.7));
            if (getFuse() <= 0) {
                discard();
                if (!level().isClientSide()) explode();
                return;
            }
            setFuse(getFuse() - 1);
            updateFluidInteraction();
            if (!SurfaceOres.ENTITY_PARTICLES.get()) return;
            if (complete() && level() instanceof ServerLevel world) {
                for (var player : world.players()) world.sendParticles(player, net.minecraft.core.particles.ParticleTypes.PORTAL,
                        true, false, getX(), getY() + .5, getZ(), 10, 0, 0, 0, 1);
            } else if (!complete() && level().isClientSide())
                level().addParticle(CYAN, getRandomX(0.5), getRandomY() - 0.25, getRandomZ(0.5), 0, 0, 0);
        }
        @Override protected void explode() {
            if (!(level() instanceof ServerLevel world) || SurfaceOres.NO_ODB.get()) return;
            if (complete()) DeathbombQueue.ignite(world, this);
            else CoreExplosion.detonate(world, this);
        }
    }
}
