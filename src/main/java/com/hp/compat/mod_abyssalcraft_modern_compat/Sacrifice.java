package com.hp.compat.mod_abyssalcraft_modern_compat;

import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.effect.*;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;

final class Sacrifice {
    private final int threshold;
    private final int delay;
    private int collected;
    private int cooldown;
    private LivingEntity target;

    Sacrifice(Catalog.Potential spec) {
        threshold = spec.capacity() / 5;
        delay = 1200 - 200 * spec.tier();
    }
    boolean cooling() { return cooldown > 0; }
    void read(CompoundTag tag) {
        cooldown = Math.min(delay, Math.max(0, tag.getIntOr("CoolDown", 0)));
        collected = Math.min(threshold - 1, Math.max(0, tag.getIntOr("CollectionLimit", 0)));
        target = null;
    }
    void write(CompoundTag tag) {
        if (cooldown > 0) tag.putInt("CoolDown", cooldown);
        if (collected > 0) tag.putInt("CollectionLimit", collected);
    }
    private static boolean eligible(LivingEntity mob) {
        return !(mob instanceof Player || mob instanceof ArmorStand) && mob.isAlive() && !mob.isBaby()
                && !EnchantmentsAC.isUndead(mob) && !RendingStaff.Channel.SHADOW.matches(mob);
    }
    void tick(Level world, BlockPos pos, EnergyNode node) {
        if (cooldown > 0) {
            cooldown--;
            node.setChanged();
            if (cooldown == 0) node.syncDisplay();
        }
        if (target == null) {
            for (var nearby : world.getEntitiesOfClass(LivingEntity.class, new AABB(pos).inflate(8, 3, 8), Sacrifice::eligible)) {
                target = nearby;
                break;
            }
        }
        if (target == null) return;
        if (target.level() != world || target.isRemoved() && target.getRemovalReason() != Entity.RemovalReason.KILLED) {
            target = null;
            return;
        }
        if (target.isAlive()) {
            if (node.room() > 0) target.addEffect(new MobEffectInstance(MobEffects.GLOWING, 20, 0, false, false));
            return;
        }
        // 卸载、跨维度、直接移除不算献祭。保留原作选中后持续追踪至死亡的规则。
        var victim = target;
        target = null;
        if (!victim.isDeadOrDying() || victim.getLastDamageSource() == null || cooling() || node.room() <= 0) return;
        float health = victim.getMaxHealth();
        if (node.receive(health) <= 0) return;
        collected = (int)(collected + health);
        if (collected >= threshold) {
            collected = 0;
            cooldown = delay;
            node.syncDisplay();
        }
    }
}
