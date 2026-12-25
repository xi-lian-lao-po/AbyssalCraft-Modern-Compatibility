package com.hp.compat.mod_abyssalcraft_modern_compat;

import net.minecraft.core.particles.*;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.*;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.projectile.hurtingprojectile.AbstractHurtingProjectile;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.*;

final class DreadedCharge extends AbstractHurtingProjectile {
    private float damage = 4;
    DreadedCharge(EntityType<? extends DreadedCharge> type, Level world) { super(type, world); }
    DreadedCharge(Mob owner, Vec3 delta) {
        super(AbyssalMobs.CHARGE.get(), owner, delta, owner.level());
        damage = (float)(owner.getAttribute(Attributes.ATTACK_DAMAGE).getBaseValue() * 4 / 15);
    }
    @Override protected boolean shouldBurn() { return false; }
    @Override protected ParticleOptions getTrailParticle() { return ParticleTypes.FLAME; }
    @Override public boolean isPickable() { return false; }
    @Override public boolean hurtServer(ServerLevel level, DamageSource source, float amount) { return false; }
    @Override protected void addAdditionalSaveData(ValueOutput output) {
        super.addAdditionalSaveData(output);
        output.putFloat("ChargeDamage", damage);
    }
    @Override protected void readAdditionalSaveData(ValueInput input) {
        super.readAdditionalSaveData(input);
        damage = input.getFloatOr("ChargeDamage", 4);
    }

    @Override protected void onHit(HitResult hit) {
        if (tickCount <= 5 || !(level() instanceof ServerLevel world)) return;
        DreadTaint.spread(world, blockPosition(), 4, 3);
        if (hit instanceof EntityHitResult contact) {
            var type = world.registryAccess().lookupOrThrow(Registries.DAMAGE_TYPE).getOrThrow(Afflictions.DREAD_DAMAGE);
            contact.getEntity().hurtServer(world, new DamageSource(type), damage);
            contact.getEntity().invulnerableTime = 0;
        }
        var cloud = new AreaEffectCloud(world, getX(), getY(), getZ());
        cloud.addEffect(new MobEffectInstance(Afflictions.DREAD, 400));
        cloud.setRadius(2);
        cloud.setDuration(200 + random.nextInt(200));
        cloud.setRadiusPerTick(1F / cloud.getDuration());
        if (getOwner() != null) for (var victim : world.getEntitiesOfClass(LivingEntity.class, getBoundingBox().inflate(8)))
            if (distanceToSqr(victim) < 64) cloud.setPos(victim.getX(), victim.getY(), victim.getZ());
        world.broadcastEntityEvent(this, (byte)23);
        world.playSound(null, blockPosition(), SoundEvents.DRAGON_FIREBALL_EXPLODE, SoundSource.MASTER, 1, world.getRandom().nextFloat() * .1F + .9F);
        world.addFreshEntity(cloud);
        world.explode(this, getX(), getY() + 1, getZ(), 3, false, Level.ExplosionInteraction.NONE);
        discard();
    }

    @Override public void handleEntityEvent(byte id) {
        if (id != 23) { super.handleEntityEvent(id); return; }
        var pos = blockPosition();
        for (int i = 0; i < 200; i++) {
            float radius = random.nextFloat() * 4, angle = random.nextFloat() * Mth.TWO_PI;
            double x = Mth.cos(angle) * radius, y = .01 + random.nextDouble() * .5, z = Mth.sin(angle) * radius;
            level().addParticle(ParticleTypes.FLAME, pos.getX() + x * .1, pos.getY() + .3, pos.getZ() + z * .1,
                    x * radius, y, z * radius);
        }
    }
}
