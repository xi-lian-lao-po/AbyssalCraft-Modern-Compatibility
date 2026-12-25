package com.hp.compat.mod_abyssalcraft_modern_compat;

import java.util.*;
import net.minecraft.core.*;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.*;
import net.minecraft.server.level.*;
import net.minecraft.sounds.*;
import net.minecraft.world.damagesource.*;
import net.minecraft.world.effect.*;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.animal.equine.AbstractHorse;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.ProjectileUtil;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.*;
import net.minecraft.world.phys.*;
import net.neoforged.neoforge.common.Tags;
import net.neoforged.neoforge.event.EventHooks;

final class SpellEffects {
    private static final ResourceKey<DamageType> DAMAGE = ResourceKey.create(Registries.DAMAGE_TYPE,
            Identifier.fromNamespaceAndPath(Catalog.NS, "spell"));

    static boolean apply(ServerPlayer caster, String id) {
        var level = caster.level();
        switch (id) {
            case "entropy", "mining" -> { return SpellMining.cast(level, caster, id.equals("mining")); }
            case "oozeremoval" -> {
                boolean removed = false;
                BlockPos origin = caster.blockPosition();
                for (var pos : BlockPos.betweenClosed(origin.offset(-3, -3, -3), origin.offset(3, 3, 3)))
                    if (level.getBlockState(pos).is(Vegetation.block("shoggothblock")) && level.mayInteract(caster, pos))
                        removed |= level.destroyBlock(pos, false);
                return removed;
            }
            case "floating" -> {
                caster.fallDistance = 0;
                caster.setDeltaMovement(caster.getDeltaMovement().multiply(1, 0, 1).add(0, .119, 0));
                caster.hurtMarked = true;
                return true;
            }
            case "teleportHome" -> {
                var respawn = caster.getRespawnConfig();
                if (respawn == null) return false;
                var data = respawn.respawnData();
                var target = level.getServer().getLevel(data.dimension());
                if (target == null) return false;
                var pos = data.pos();
                caster.teleportTo(target, pos.getX() + .5, pos.getY(), pos.getZ() + .5, Set.of(), caster.getYRot(), caster.getXRot(), true);
                if (target != level) {
                    caster.setDeltaMovement(Vec3.ZERO);
                    caster.hurtMarked = true;
                }
                return caster.level() == target;
            }
        }
        // 射线和消耗均由服务端判定，客户端不能指定远处实体或直接选择法术编号。
        Vec3 eye = caster.getEyePosition();
        Vec3 end = caster.pick(15, 1, false).getLocation();
        var box = caster.getBoundingBox().expandTowards(end.subtract(eye)).inflate(1);
        var hit = ProjectileUtil.getEntityHitResult(caster, eye, end, box,
                e -> !e.isSpectator() && e.isPickable(), eye.distanceToSqr(end));
        LivingEntity target = hit != null && hit.getEntity() instanceof LivingEntity living ? living : null;
        if (id.equals("invisibility") && (target == null || target.hasEffect(MobEffects.INVISIBILITY))) target = caster;
        if (target == null || !target.isAlive()) return false;
        if (target instanceof Player player && player != caster && (player.isCreative() || player.isSpectator()
                || !caster.canHarmPlayer(player))) return false;
        var damage = new DamageSource(level.registryAccess().lookupOrThrow(Registries.DAMAGE_TYPE).getOrThrow(DAMAGE), caster);
        switch (id) {
            case "lifedrain" -> {
                if (target.hurtServer(level, damage, 5)) {
                    caster.heal(5);
                    Vec3 from = Vec3.atCenterOf(caster.blockPosition().above());
                    Vec3 vector = Vec3.atCenterOf(target.blockPosition()).subtract(from);
                    Vec3 dir = vector.normalize();
                    for (int i = 0; i < vector.length() * 15; i++) {
                        var p = from.add(dir.scale(i / 15D));
                        level.sendParticles(ParticleTypes.FLAME, p.x, p.y, p.z, 0, dir.x * .1, .15, dir.z * .1, 1);
                    }
                }
            }
            case "graspofcthulhu" -> {
                target.setDeltaMovement(Vec3.ZERO);
                target.hurtMarked = true;
                target.setSprinting(false);
                target.setOnGround(true);
                target.makeStuckInBlock(Blocks.COBWEB.defaultBlockState(), new Vec3(.25, .05, .25));
                target.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, 10, 14, false, false));
                if (target.tickCount % 20 == 0 && target.getHealth() > 1) target.hurtServer(level, damage, 1);
            }
            case "invisibility" -> {
                if (target.hasEffect(MobEffects.INVISIBILITY)) return false;
                target.addEffect(new MobEffectInstance(MobEffects.INVISIBILITY, 6000, 0, false, false));
            }
            case "detachment" -> {
                var slots = new ArrayList<EquipmentSlot>();
                for (var slot : EquipmentSlot.values()) if (!target.getItemBySlot(slot).isEmpty()) slots.add(slot);
                if (slots.stream().noneMatch(slot -> slot.getType() == EquipmentSlot.Type.HUMANOID_ARMOR)) return false;
                var slot = slots.get(level.getRandom().nextInt(slots.size()));
                if (target.spawnAtLocation(level, target.getItemBySlot(slot).copy()) == null) return false;
                target.setItemSlot(slot, ItemStack.EMPTY);
            }
            case "stealvigor" -> {
                for (var effect : List.of(MobEffects.WEAKNESS, MobEffects.SLOWNESS, MobEffects.MINING_FATIGUE))
                    target.addEffect(new MobEffectInstance(effect, 1200, 1));
                for (var effect : List.of(MobEffects.STRENGTH, MobEffects.SPEED, MobEffects.HASTE))
                    caster.addEffect(new MobEffectInstance(effect, 1200, 1));
            }
            case "sirenssong" -> {
                if (target instanceof TamableAnimal pet && !pet.isOwnedBy(caster)) pet.tame(caster);
                else if (target instanceof AbstractHorse horse && (horse.getOwnerReference() == null
                        || !caster.getUUID().equals(horse.getOwnerReference().getUUID()))) horse.tameWithName(caster);
                else return false;
                target.setHealth(target.getMaxHealth());
            }
            case "undeathtodust" -> {
                if (!EnchantmentsAC.isUndead(target) || target.getType().builtInRegistryHolder().is(Tags.EntityTypes.BOSSES)
                        || target instanceof Player) return false;
                target.discard();
                level.sendParticles(ParticleTypes.EXPLOSION_EMITTER, target.getX(), target.getY() + 2, target.getZ(), 0, 0, 0, 0, 1);
            }
            case "teleporthostiles" -> {
                if (target.getType().getCategory() != MobCategory.CREATURE || !target.isBaby()) return false;
                if (target.hurtServer(level, damage, 200)) for (var mob : level.getEntitiesOfClass(LivingEntity.class,
                        caster.getBoundingBox().inflate(50), e -> e.getType().getCategory() == MobCategory.MONSTER))
                    scatter(level, caster, mob);
            }
            default -> throw new IllegalArgumentException("Unknown spell " + id);
        }
        return true;
    }

    private static void scatter(ServerLevel level, Player player, LivingEntity mob) {
        var rng = level.getRandom();
        double x = mob.getX() + (rng.nextDouble() - .5) * 64;
        double y = mob.getY() + rng.nextInt(64) - 32;
        double z = mob.getZ() + (rng.nextDouble() - .5) * 64;
        for (int tries = 0; tries < 20 && player.distanceToSqr(x, y, z) < 2500; tries++) {
            x = mob.getX() + (rng.nextDouble() - .5) * 96;
            y = mob.getY() + rng.nextInt(64) - 32;
            z = mob.getZ() + (rng.nextDouble() - .5) * 96;
            if (teleport(level, mob, x, y, z)) return;
        }
        teleport(level, mob, x, y, z);
    }
    static boolean teleport(ServerLevel world, LivingEntity mob, double x, double y, double z) {
        var event = EventHooks.onEnderTeleport(mob, x, y, z);
        Vec3 old = mob.position();
        if (event.isCanceled() || !mob.randomTeleport(event.getTargetX(), event.getTargetY(), event.getTargetZ(), true)) return false;
        world.playSound(null, old.x, old.y, old.z, SoundEvents.ENDERMAN_TELEPORT, SoundSource.PLAYERS, 1, 1);
        mob.playSound(SoundEvents.ENDERMAN_TELEPORT, 1, 1);
        return true;
    }
}
