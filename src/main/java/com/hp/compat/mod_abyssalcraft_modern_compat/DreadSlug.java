package com.hp.compat.mod_abyssalcraft_modern_compat;

import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.ThrowableItemProjectile;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.*;

final class DreadSlug extends ThrowableItemProjectile {
    private float damage = 6;
    DreadSlug(EntityType<? extends DreadSlug> type, Level level) { super(type, level); }
    DreadSlug(Mob owner, double reference) {
        super(AbyssalMobs.SLUG.get(), owner, owner.level());
        damage = (float)(6 * owner.getAttribute(Attributes.ATTACK_DAMAGE).getBaseValue() / reference);
    }
    @Override protected Item getDefaultItem() { return Materials.items.get("dreadfragment").get(); }
    @Override public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        tag.putFloat("SlugDamage", damage);
    }
    @Override public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        if (tag.contains("SlugDamage")) damage = tag.getFloat("SlugDamage");
    }
    @Override protected void onHit(HitResult hit) {
        if (level().isClientSide) return;
        if (isVehicle() && isInWall()) {
            var riders = getPassengers();
            ejectPassengers();
            for (var rider : riders) {
                rider.copyPosition(this);
                rider.push(random.nextGaussian(), .7, random.nextGaussian());
            }
            discard();
        }
        if (tickCount <= 5 || !(hit instanceof EntityHitResult result) || !(result.getEntity() instanceof LivingEntity victim)) return;
        if (victim instanceof Player && AbyssalMobs.hardcore.get()) {
            var holder = level().registryAccess().registryOrThrow(Registries.DAMAGE_TYPE).getHolderOrThrow(AbyssalMobs.PIERCING);
            victim.hurt(new DamageSource(holder, this, getOwner()), damage / 12);
        }
        if (!Afflictions.DREAD.get().immune(victim)) {
            victim.addEffect(new MobEffectInstance(Afflictions.DREAD.get(), 100));
            victim.hurt(damageSources().thrown(this, getOwner()), damage);
            discard();
        }
    }
}
