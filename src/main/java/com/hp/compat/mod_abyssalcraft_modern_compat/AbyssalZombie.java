package com.hp.compat.mod_abyssalcraft_modern_compat;

import net.minecraft.sounds.SoundEvent;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.ai.attributes.*;
import net.minecraft.world.entity.ai.goal.*;
import net.minecraft.world.entity.ai.goal.target.*;
import net.minecraft.world.entity.monster.skeleton.Skeleton;
import net.minecraft.world.entity.monster.zombie.Zombie;
import net.minecraft.world.entity.npc.villager.Villager;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;

final class AbyssalZombie extends CoralUndead {
    AbyssalZombie(EntityType<? extends AbyssalZombie> type, Level level) { super(type, level); }

    static AttributeSupplier.Builder attributes() {
        return createMonsterAttributes().add(Attributes.FOLLOW_RANGE, 42).add(Attributes.MOVEMENT_SPEED, 0.23)
                .add(Attributes.MAX_HEALTH, 25).add(Attributes.ATTACK_DAMAGE, 6);
    }

    @Override protected void registerGoals() {
        goalSelector.addGoal(0, new FloatGoal(this));
        goalSelector.addGoal(2, new MeleeAttackGoal(this, 1, true));
        goalSelector.addGoal(4, new FleeSunGoal(this, 1));
        goalSelector.addGoal(5, new MoveTowardsRestrictionGoal(this, 1));
        goalSelector.addGoal(6, new RandomStrollGoal(this, 1));
        goalSelector.addGoal(8, new RandomLookAroundGoal(this));
        goalSelector.addGoal(8, new LookAtPlayerGoal(this, Player.class, 8));
        goalSelector.addGoal(8, new LookAtPlayerGoal(this, AbyssalZombie.class, 8));
        goalSelector.addGoal(8, new LookAtPlayerGoal(this, Zombie.class, 8));
        goalSelector.addGoal(8, new LookAtPlayerGoal(this, DepthsGhoul.class, 8));
        goalSelector.addGoal(8, new LookAtPlayerGoal(this, Skeleton.class, 8));
        goalSelector.addGoal(8, new LookAtPlayerGoal(this, SkeletonGoliath.class, 8));
        targetSelector.addGoal(1, new HurtByTargetGoal(this));
        targetSelector.addGoal(2, new NearestAttackableTargetGoal<>(this, Zombie.class, true));
        targetSelector.addGoal(3, new NearestAttackableTargetGoal<>(this, Player.class, true));
        targetSelector.addGoal(3, new NearestAttackableTargetGoal<>(this, Villager.class, true));
    }

    @Override protected int sunFireSeconds() { return 16; }
    @Override public int getArmorValue() { return Math.min(20, super.getArmorValue() + 2); }
    @Override protected SoundEvent getAmbientSound() { return AbyssalMobs.IDLE.get(); }
    @Override protected SoundEvent getHurtSound(DamageSource damage) { return AbyssalMobs.HIT.get(); }
    @Override protected SoundEvent getDeathSound() { return AbyssalMobs.DEATH.get(); }
}
