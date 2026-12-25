package com.hp.compat.mod_abyssalcraft_modern_compat;

import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.*;
import net.minecraft.world.*;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.EyeOfEnder;
import net.minecraft.world.item.*;
import net.minecraft.world.level.*;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.*;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

final class PowerstoneTracker extends Item {
    private static final DeferredRegister<EntityType<?>> TYPES = DeferredRegister.create(Registries.ENTITY_TYPE, Catalog.NS);
    private static final ResourceKey<EntityType<?>> KEY = ResourceKey.create(Registries.ENTITY_TYPE,
            Identifier.fromNamespaceAndPath(Catalog.NS, "powerstonetracker"));
    static final DeferredHolder<EntityType<?>, EntityType<Orb>> TYPE = TYPES.register("powerstonetracker",
            () -> EntityType.Builder.<Orb>of(Orb::new, MobCategory.MISC).sized(0.25F, 0.25F)
                    .clientTrackingRange(4).updateInterval(10).build(KEY));
    static void register(IEventBus bus) { TYPES.register(bus); }
    PowerstoneTracker() { super(Materials.itemProps()); }
    @Override public boolean isFoil(ItemStack stack) { return true; }

    @Override public InteractionResult use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        var hit = getPlayerPOVHitResult(level, player, ClipContext.Fluid.NONE);
        if (hit.getType() == HitResult.Type.BLOCK && level.getBlockState(hit.getBlockPos()).getBlock() instanceof Powerstone)
            return InteractionResult.PASS;
        if (level instanceof ServerLevel world) {
            BlockPos point = Powerstone.nearest(world, player.blockPosition());
            if (point == null) return InteractionResult.FAIL;
            var orb = new Orb(TYPE.get(), world);
            orb.setPos(player.position());
            orb.setItem(new ItemStack(this));
            orb.signalTo(Vec3.atCenterOf(point));
            if (!world.addFreshEntity(orb)) return InteractionResult.FAIL;
            world.playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.ENDER_EYE_LAUNCH,
                    SoundSource.NEUTRAL, 0.5F, 0.4F / (world.getRandom().nextFloat() * 0.4F + 0.8F));
            world.levelEvent(null, 1003, player.blockPosition(), 0);
            if (!player.isCreative()) stack.shrink(1);
        }
        return InteractionResult.SUCCESS;
    }

    static final class Orb extends EyeOfEnder {
        private Vec3 destination;
        private int age;
        private boolean recover;
        Orb(EntityType<? extends Orb> type, Level level) { super(type, level); }

        @Override public void signalTo(Vec3 goal) {
            double dx = goal.x - getX(), dz = goal.z - getZ();
            double distance = Math.hypot(dx, dz);
            destination = distance > 12 ? position().add(dx * 12 / distance, 8, dz * 12 / distance) : goal;
            recover = random.nextInt(5) > 0;
            age = 0;
        }

        @Override public void tick() {
            baseTick();
            Vec3 motion = getDeltaMovement();
            Vec3 next = position().add(motion);
            setPos(next);
            if (level().isClientSide()) {
                if (!SurfaceOres.ENTITY_PARTICLES.get()) return;
                Vec3 trail = next.subtract(motion.scale(0.25));
                if (isInWater()) {
                    for (int i = 0; i < 4; i++) level().addParticle(ParticleTypes.BUBBLE, trail.x, trail.y, trail.z,
                            motion.x, motion.y, motion.z);
                } else level().addParticle(ParticleTypes.SMOKE, trail.x + random.nextDouble() * 0.6 - 0.3, trail.y - 0.5,
                        trail.z + random.nextDouble() * 0.6 - 0.3, motion.x, motion.y, motion.z);
                return;
            }
            if (destination == null) { discard(); return; }
            Vec3 difference = destination.subtract(next);
            double distance = difference.horizontalDistance();
            double speed = motion.horizontalDistance();
            double damp = distance < 1 ? 0.8 : 1;
            speed = (speed + (distance - speed) * 0.0025) * damp;
            double rise = motion.y * damp;
            double angle = Math.atan2(difference.z, difference.x);
            setDeltaMovement(Math.cos(angle) * speed, rise + ((difference.y > 0 ? 1 : -1) - rise) * 0.015, Math.sin(angle) * speed);
            if (++age > 80) {
                discard();
                if (recover) level().addFreshEntity(new ItemEntity(level(), getX(), getY(), getZ(),
                        new ItemStack(Materials.items.get("powerstonetracker").get())));
                else level().levelEvent(2003, blockPosition(), 0);
            }
        }

        @Override protected void addAdditionalSaveData(ValueOutput output) {
            super.addAdditionalSaveData(output);
            if (destination == null) return;
            output.putDouble("GoalX", destination.x);
            output.putDouble("GoalY", destination.y);
            output.putDouble("GoalZ", destination.z);
            output.putInt("Flight", age);
            output.putBoolean("Recover", recover);
        }

        @Override protected void readAdditionalSaveData(ValueInput input) {
            super.readAdditionalSaveData(input);
            double gx = input.getDoubleOr("GoalX", Double.NaN);
            double gy = input.getDoubleOr("GoalY", Double.NaN);
            double gz = input.getDoubleOr("GoalZ", Double.NaN);
            if (Double.isNaN(gx) || Double.isNaN(gy) || Double.isNaN(gz)) return;
            destination = new Vec3(gx, gy, gz);
            age = Math.min(80, Math.max(0, input.getIntOr("Flight", 0)));
            recover = input.getBooleanOr("Recover", false);
        }
    }
}
