package com.hp.compat.mod_abyssalcraft_modern_compat;

import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.throwableitemprojectile.ThrowableItemProjectile;
import net.minecraft.world.item.*;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.*;
import net.neoforged.neoforge.common.CommonHooks;

final class AcidSpit extends ThrowableItemProjectile {
    private float damage;
    private boolean juvenile;
    AcidSpit(EntityType<? extends AcidSpit> type, Level world) { super(type, world); }
    private AcidSpit(Shoggoth source) {
        super(AbyssalMobs.ACID.get(), source, source.level(), new ItemStack(Items.SLIME_BALL));
        juvenile = source.isBaby();
        damage = (float)source.getAttribute(Attributes.ATTACK_DAMAGE).getBaseValue() * (AbyssalMobs.hardcore.get() ? .375F : .75F);
    }
    @Override protected Item getDefaultItem() { return Items.SLIME_BALL; }
    @Override protected void addAdditionalSaveData(ValueOutput output) {
        super.addAdditionalSaveData(output);
        output.putFloat("AcidDamage", damage);
        output.putBoolean("Juvenile", juvenile);
    }
    @Override protected void readAdditionalSaveData(ValueInput input) {
        super.readAdditionalSaveData(input);
        damage = input.getFloatOr("AcidDamage", 0);
        juvenile = input.getBooleanOr("Juvenile", false);
    }
    static void fire(Shoggoth source, LivingEntity target, Shoggoth rider) {
        var shot = new AcidSpit(source);
        double x = target.getX() - source.getX(), z = target.getZ() - source.getZ();
        double y = target.getEyeY() - 1.1F - shot.getY() + Math.sqrt(x*x + z*z) * .2F;
        shot.shoot(x, y, z, rider == null ? 1 : .8F, rider == null ? 12 : 8);
        if (rider != null) rider.startRiding(shot);
        source.playSound(AbyssalMobs.SHOG_SHOOT.get(), 1, 1 / (source.getRandom().nextFloat() * .4F + .8F));
        if (!source.level().addFreshEntity(shot)) shot.ejectPassengers();
    }
    private static boolean corrode(ServerLevel world, LivingEntity target, DamageSource attack, float damage, int armorDamage, int shieldDamage) {
        var registry = world.registryAccess().lookupOrThrow(Registries.DAMAGE_TYPE);
        var acid = new DamageSource(registry.getOrThrow(Afflictions.ACID));
        var shield = target.getItemBlockingWith();
        if (Shoggoth.shields.get() && shield != null && shield.has(DataComponents.BLOCKS_ATTACKS)
                && target.applyItemBlocking(world, attack, damage) > 0) {
            var hand = target.getUsedItemHand();
            shield.hurtAndBreak(shieldDamage, target, hand.asEquipmentSlot());
            target.hurtServer(world, acid, 1);
            return false;
        }
        if (damage <= 0 || !target.hurtServer(world, acid, damage)) return false;
        for (var slot : EquipmentSlot.values()) if (slot.getType() == EquipmentSlot.Type.HUMANOID_ARMOR
                && Outfit.wearing(target, slot) != Outfit.ETHAXIUM) {
            target.getItemBySlot(slot).hurtAndBreak(armorDamage, target, slot);
        }
        return true;
    }
    private static void dissolve(ServerLevel world, BlockPos pos, LivingEntity source, boolean projectile) {
        if (!world.hasChunkAt(pos) || projectile && Shoggoth.protect.get()) return;
        var state = world.getBlockState(pos);
        if (state.isAir() || state.hasBlockEntity() || state.is(Vegetation.block("monolithstone"))
                || state.is(Vegetation.block("shoggothbiomass")) || projectile && state.getBlock() instanceof ShoggothOoze) return;
        float hardness = state.getDestroySpeed(world, pos);
        if (hardness >= 0 && hardness < Shoggoth.hardness.get() && CommonHooks.canEntityDestroy(world, pos, source))
            world.destroyBlock(pos, false);
    }
    static void spray(Shoggoth source, boolean above) {
        if (!(source.level() instanceof ServerLevel world)) return;
        var box = source.getBoundingBox().inflate(1, 0, 1);
        world.broadcastEntityEvent(source, (byte)23);
        float scale = (float)source.getAttribute(Attributes.ATTACK_DAMAGE).getBaseValue()
                / (source.isBaby() ? 4 : 8) / (AbyssalMobs.hardcore.get() ? 2 : 1);
        for (var victim : world.getEntitiesOfClass(LivingEntity.class, box, e -> !(e instanceof Shoggoth)))
            corrode(world, victim, source.damageSources().mobAttack(source), (4.5F - source.distanceTo(victim)) * scale,
                    source.isBaby() ? 4 : 8, source.isBaby() ? 6 : 12);
        for (int x = (int)box.minX; x < box.maxX + 1; x++)
            for (int z = (int)box.minZ; z < box.maxZ + 1; z++)
                dissolve(world, BlockPos.containing(x, above ? box.maxY : box.minY, z), source, false);
    }
    @Override public void tick() {
        if (level().isClientSide() && SurfaceOres.ENTITY_PARTICLES.get()) {
            var base = position().subtract(getDeltaMovement().scale(.25));
            for (int i = 0; i < 8; i++) level().addParticle(ParticleTypes.ITEM_SLIME, base.x + random.nextDouble() * .6 - .3,
                    base.y - .5, base.z + random.nextDouble() * .6 - .3, 0, 0, 0);
        }
        super.tick();
    }
    @Override protected boolean canHitEntity(Entity entity) {
        return !(entity instanceof Shoggoth || entity instanceof Shoggoth.Segment) && super.canHitEntity(entity);
    }
    @Override protected void onHit(HitResult hit) {
        if (!(level() instanceof ServerLevel world)) return;
        if (isVehicle() && isInWall()) {
            var passengers = getPassengers();
            ejectPassengers();
            for (var rider : passengers) {
                rider.copyPosition(this);
                rider.push(random.nextGaussian(), .5, random.nextGaussian());
            }
        }
        if (hit instanceof EntityHitResult impact && impact.getEntity() instanceof LivingEntity target && !(target instanceof Shoggoth)) {
            if (target instanceof Player && AbyssalMobs.hardcore.get()) {
                var key = world.registryAccess().lookupOrThrow(Registries.DAMAGE_TYPE).getOrThrow(AbyssalMobs.PIERCING);
                target.hurtServer(world, new DamageSource(key, this, getOwner()), damage / (juvenile ? 3 : 6));
            }
            if (corrode(world, target, damageSources().thrown(this, getOwner()), damage, 2, juvenile ? 6 : 12)
                    && getOwner() instanceof LivingEntity owner && !Shoggoth.protect.get()) {
                var origin = blockPosition();
                var path = Vec3.atLowerCornerOf(target.blockPosition().subtract(origin));
                double length = path.length();
                var direction = path.normalize();
                var center = Vec3.atCenterOf(origin);
                for (int i = 0; i < length * length; i++)
                    dissolve(world, BlockPos.containing(center.add(direction.scale(i / length))), owner, true);
            }
        } else if (hit instanceof BlockHitResult block && getOwner() instanceof LivingEntity owner)
            dissolve(world, block.getBlockPos(), owner, true);
        discard();
    }
}
