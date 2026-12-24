package com.hp.compat.mod_abyssalcraft_modern_compat;

import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.HitResult;

final class BreathAttack {
    static LivingEntity target(LivingEntity actor, double min, double length, double expand) {
        double range = min + actor.getRandom().nextDouble() * length;
        var start = actor.getEyePosition();
        var look = actor.getLookAngle();
        var hit = actor.pick(range, 1, false);
        var size = hit.getType() == HitResult.Type.BLOCK ? BlockPos.containing(hit.getLocation()) : null;
        double x = size == null ? range : Math.min(range, Math.abs(actor.getX() - size.getX()));
        double y = size == null ? range : Math.min(range, Math.abs(actor.getY() - size.getY()));
        double z = size == null ? range : Math.min(range, Math.abs(actor.getZ() - size.getZ()));
        var area = actor.getBoundingBox().move(look.multiply(x, y, z)).inflate(expand);
        var end = start.add(look.scale(range));
        LivingEntity closest = null;
        double distance = 0;
        for (var other : actor.level().getEntities(actor, area)) {
            if (!(other instanceof LivingEntity target)) continue;
            if (actor instanceof Chagaroth && Afflictions.DREAD.get().immune(target)) continue;
            var box = other.getBoundingBox().inflate(other.getPickRadius());
            var point = box.contains(start) ? start : box.clip(start, end).orElse(null);
            if (point == null) continue;
            double d = point.distanceToSqr(start);
            if (distance == 0 || d < distance) {
                closest = target;
                distance = d;
            }
        }
        return closest;
    }
}
