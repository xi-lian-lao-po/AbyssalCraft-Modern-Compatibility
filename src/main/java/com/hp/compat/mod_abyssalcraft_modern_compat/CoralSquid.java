package com.hp.compat.mod_abyssalcraft_modern_compat;

import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.*;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.FluidTags;
import net.minecraft.util.RandomSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.*;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.ai.attributes.*;
import net.minecraft.world.entity.ai.goal.RangedAttackGoal;
import net.minecraft.world.entity.animal.squid.Squid;
import net.minecraft.world.entity.monster.RangedAttackMob;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.throwableitemprojectile.ThrowableItemProjectile;
import net.minecraft.world.item.*;
import net.minecraft.world.level.*;
import net.minecraft.world.phys.*;

final class CoralSquid extends Squid implements RangedAttackMob {
    CoralSquid(EntityType<? extends CoralSquid> type, Level world) { super(type, world); }

    static AttributeSupplier.Builder attributes() {
        return Squid.createAttributes().add(Attributes.ATTACK_DAMAGE, 2);
    }

    private static boolean habitat(LevelAccessor world, BlockPos pos) {
        var fluid = world.getFluidState(pos);
        return fluid.is(FluidTags.WATER) || fluid.getType().isSame(AbyssalFluids.CORAL.source.get());
    }

    static boolean spawn(EntityType<CoralSquid> type, ServerLevelAccessor world, EntitySpawnReason reason,
            BlockPos pos, RandomSource random) {
        return pos.getY() > 45 && pos.getY() < world.getSeaLevel() && habitat(world, pos) && habitat(world, pos.below())
                && !world.getBlockState(pos.above()).isRedstoneConductor(world, pos.above());
    }

    @Override protected boolean updateFluidInteraction() {
        boolean inFluid = super.updateFluidInteraction();
        // 原版鱿鱼的随机游动也直接访问该标志，只给这种鱿鱼补充液态珊瑚的水下判定。
        if (inFluid && getFluidInteraction().isInFluid(AbyssalFluids.CORAL.type.get())) wasTouchingWater = true;
        return inFluid;
    }

    @Override protected void registerGoals() {
        super.registerGoals();
        goalSelector.addGoal(1, new RangedAttackGoal(this, 0.6, 80, 8));
    }

    @Override protected void doPush(Entity other) {
        if (!level().isClientSide() && other instanceof LivingEntity living) infect(living, this);
        super.doPush(other);
    }

    private static void infect(LivingEntity target, Entity source) {
        var plague = Afflictions.CORAL.get();
        if (!plague.immune(target)) target.addEffect(new MobEffectInstance(Afflictions.CORAL, 100), source);
    }

    @Override public void aiStep() {
        super.aiStep();
        if (level().isClientSide()) return;
        Player nearby = level().getNearestPlayer(this, 7);
        if (nearby != null && !nearby.isCreative() && nearby.isAlive() && getTarget() != nearby) setTarget(nearby);
        if (getTarget() instanceof Player player && (distanceToSqr(player) > 64 || player.isCreative()
                || player.isSpectator() || !player.isAlive())) setTarget(null);
    }

    @Override public void performRangedAttack(LivingEntity target, float power) {
        Ink ink = new Ink(this);
        double dx = target.getX() - getX(), dz = target.getZ() - getZ();
        double dy = target.getEyeY() - 1.1F - ink.getY() + (float)Math.sqrt(dx * dx + dz * dz) * 0.2F;
        ink.shoot(dx, dy, dz, 1.6F, 12);
        playSound(SoundEvents.SQUID_AMBIENT, 1, 1 / (random.nextFloat() * 0.4F + 0.8F));
        level().addFreshEntity(ink);
    }

    static final class Ink extends ThrowableItemProjectile {
        Ink(EntityType<? extends Ink> type, Level level) { super(type, level); }
        Ink(CoralSquid squid) { super(AbyssalMobs.INK.get(), squid, squid.level(), new ItemStack(Items.INK_SAC)); }
        @Override protected Item getDefaultItem() { return Items.INK_SAC; }

        @Override public void tick() {
            if (level().isClientSide() && SurfaceOres.ENTITY_PARTICLES.get()) {
                var motion = getDeltaMovement();
                var pos = position().subtract(motion.scale(0.25));
                for (int i = 0; i < 4; i++) {
                    emit(ParticleTypes.BUBBLE, pos, motion);
                    emit(ParticleTypes.SPLASH, pos, motion);
                    emit(net.minecraft.core.particles.ColorParticleOption.create(ParticleTypes.ENTITY_EFFECT, 0, 0, 0), pos, Vec3.ZERO);
                }
            }
            super.tick();
        }

        private void emit(net.minecraft.core.particles.ParticleOptions particle, Vec3 pos, Vec3 velocity) {
            level().addParticle(particle, pos.x + random.nextDouble() * 0.6 - 0.3, pos.y - 0.5,
                    pos.z + random.nextDouble() * 0.6 - 0.3, velocity.x, velocity.y, velocity.z);
        }

        @Override protected void onHitEntity(EntityHitResult hit) {
            super.onHitEntity(hit);
            if (!(level() instanceof ServerLevel world)) return;
            var other = hit.getEntity();
            if (other instanceof LivingEntity victim) {
                if (random.nextBoolean()) infect(victim, this);
                if (random.nextInt(4) == 0) victim.addEffect(new MobEffectInstance(MobEffects.BLINDNESS, 100), this);
                if (random.nextInt(5) == 0) victim.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, 100), this);
            }
            var owner = getOwner();
            float damage = owner instanceof CoralSquid squid ? (float)squid.getAttributeValue(Attributes.ATTACK_DAMAGE) : 2;
            if (!(other instanceof CoralSquid)) other.hurtServer(world, damageSources().thrown(this, owner), damage);
            if (other instanceof Player && AbyssalMobs.hardcore.get()) {
                var kind = world.registryAccess().lookupOrThrow(Registries.DAMAGE_TYPE).getOrThrow(AbyssalMobs.PIERCING);
                other.hurtServer(world, new DamageSource(kind, this, owner), damage * 0.5F);
            }
        }

        @Override protected void onHit(HitResult hit) {
            super.onHit(hit);
            if (!level().isClientSide()) discard();
        }
    }
}
