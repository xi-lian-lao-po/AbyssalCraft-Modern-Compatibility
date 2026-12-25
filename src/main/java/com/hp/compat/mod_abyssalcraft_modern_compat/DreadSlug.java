package com.hp.compat.mod_abyssalcraft_modern_compat;

import net.minecraft.core.registries.Registries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.throwableitemprojectile.ThrowableItemProjectile;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.*;

final class DreadSlug extends ThrowableItemProjectile {
    private float damage = 6;
    DreadSlug(EntityType<? extends DreadSlug> type, Level level) { super(type, level); }
    DreadSlug(Mob owner, double reference) {
        super(AbyssalMobs.SLUG.get(), owner, owner.level(), new ItemStack(Materials.items.get("dreadfragment").get()));
        damage = (float)(6 * owner.getAttribute(Attributes.ATTACK_DAMAGE).getBaseValue() / reference);
    }
    @Override protected Item getDefaultItem() { return Materials.items.get("dreadfragment").get(); }
    @Override protected void addAdditionalSaveData(ValueOutput output) {
        super.addAdditionalSaveData(output);
        output.putFloat("SlugDamage", damage);
    }
    @Override protected void readAdditionalSaveData(ValueInput input) {
        super.readAdditionalSaveData(input);
        damage = input.getFloatOr("SlugDamage", 6);
    }
    @Override protected void onHit(HitResult hit) {
        if (!(level() instanceof ServerLevel world)) return;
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
            var holder = world.registryAccess().lookupOrThrow(Registries.DAMAGE_TYPE).getOrThrow(AbyssalMobs.PIERCING);
            victim.hurtServer(world, new DamageSource(holder, this, getOwner()), damage / 12);
        }
        if (!Afflictions.DREAD.get().immune(victim)) {
            victim.addEffect(new MobEffectInstance(Afflictions.DREAD, 100));
            victim.hurtServer(world, damageSources().thrown(this, getOwner()), damage);
            discard();
        }
    }
}
