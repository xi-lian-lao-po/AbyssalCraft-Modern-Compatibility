package com.hp.compat.mod_abyssalcraft_modern_compat;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.*;
import net.minecraft.world.DifficultyInstance;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.*;
import net.minecraft.world.entity.ai.goal.target.*;
import net.minecraft.world.entity.ambient.Bat;
import net.minecraft.world.entity.monster.*;
import net.minecraft.world.entity.monster.skeleton.Skeleton;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.arrow.Arrow;
import net.minecraft.world.item.*;
import net.minecraft.world.item.enchantment.*;
import net.minecraft.world.level.*;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;

abstract class AntiFighter extends ArmedUndead {
    private boolean initialized;
    AntiFighter(EntityType<? extends AntiFighter> type, Level level) { super(type, level); }
    @Override public SpawnGroupData finalizeSpawn(ServerLevelAccessor world, DifficultyInstance difficulty, EntitySpawnReason reason,
            SpawnGroupData group) {
        if (initialized) return group;
        var result = super.finalizeSpawn(world, difficulty, reason, group);
        initialized = true;
        boolean hard = AbyssalMobs.hardcore.get();
        boolean archer = this instanceof Archer;
        if (hard) {
            getAttribute(Attributes.MAX_HEALTH).setBaseValue(80);
            if (!archer) getAttribute(Attributes.ATTACK_DAMAGE).setBaseValue(4);
            setHealth(getMaxHealth());
            suitUp(archer);
        } else {
            populateDefaultEquipmentSlots(random, difficulty);
            if (archer) setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(Items.BOW));
            populateDefaultEquipmentEnchantments(world, random, difficulty);
        }
        setCanPickUpLoot(hard || (archer ? random.nextFloat() < .55F * difficulty.getSpecialMultiplier() : AbyssalMobs.antiLoot.get()));
        applyHoliday(null);
        return result;
    }
    @Override protected void addAdditionalSaveData(ValueOutput output) {
        super.addAdditionalSaveData(output);
        output.putBoolean("AbyssalSpawnApplied", initialized);
    }
    @Override protected void readAdditionalSaveData(ValueInput input) {
        super.readAdditionalSaveData(input);
        initialized = input.getBooleanOr("AbyssalSpawnApplied", false);
    }

    static final class Mirror extends AntiFighter {
        Mirror(EntityType<? extends Mirror> type, Level level) { super(type, level); }
        @Override protected void registerGoals() {
            goalSelector.addGoal(0, new FloatGoal(this));
            goalSelector.addGoal(2, new MeleeAttackGoal(this, .35, true));
            goalSelector.addGoal(3, new MoveTowardsRestrictionGoal(this, .35));
            goalSelector.addGoal(4, new RandomStrollGoal(this, .35));
            goalSelector.addGoal(5, new RandomLookAroundGoal(this));
            goalSelector.addGoal(5, new LookAtPlayerGoal(this, Player.class, 8));
            targetSelector.addGoal(1, new HurtByTargetGoal(this));
            targetSelector.addGoal(2, new NearestAttackableTargetGoal<>(this, Player.class, true));
            targetSelector.addGoal(3, new NearestAttackableTargetGoal<>(this, Mob.class, 10, true, false,
                    (e, lvl) -> e instanceof Bat && !(e instanceof Antimatter.Flying) || e instanceof Witch));
            targetSelector.addGoal(4, new NearestAttackableTargetGoal<>(this, Mob.class, 100, true, false,
                    (e, lvl) -> !(e instanceof Mirror)));
        }
        @Override public boolean doHurtTarget(ServerLevel level, Entity target) {
            AbyssalMobs.pierce(this, target, (float)getAttribute(Attributes.ATTACK_DAMAGE).getBaseValue() * .375F);
            return super.doHurtTarget(level, target);
        }
        @Override protected void doPush(Entity other) {
            if (!AbyssalMobs.hardcore.get() || !Antimatter.collide(this, other, Player.class)) super.doPush(other);
        }
        @Override protected SoundEvent getHurtSound(DamageSource source) { return AbyssalMobs.ANTI_HIT.get(); }
        @Override protected void playStepSound(BlockPos pos, BlockState state) { playSound(SoundEvents.ZOMBIE_STEP, .15F, 1); }
    }

    static final class Archer extends AntiFighter implements RangedAttackMob {
        Archer(EntityType<? extends Archer> type, Level level) { super(type, level); }
        @Override protected void registerGoals() {
            goalSelector.addGoal(1, new FloatGoal(this));
            goalSelector.addGoal(2, new RestrictSunGoal(this));
            goalSelector.addGoal(4, new RangedBowAttackGoal<Archer>(this, 1, 20, 15));
            goalSelector.addGoal(5, new RandomStrollGoal(this, 1));
            goalSelector.addGoal(6, new LookAtPlayerGoal(this, Player.class, 8));
            goalSelector.addGoal(6, new RandomLookAroundGoal(this));
            targetSelector.addGoal(1, new HurtByTargetGoal(this));
            targetSelector.addGoal(2, new NearestAttackableTargetGoal<>(this, Skeleton.class, true));
            targetSelector.addGoal(3, new NearestAttackableTargetGoal<>(this, Player.class, true));
        }
        @Override public void rideTick() {
            super.rideTick();
            if (getVehicle() instanceof PathfinderMob mount) yBodyRot = mount.yBodyRot;
        }
        @Override public void performRangedAttack(LivingEntity target, float strength) {
            var weapon = getMainHandItem();
            var arrow = new Arrow(level(), this, new ItemStack(Items.ARROW), weapon.isEmpty() ? null : weapon);
            double x = target.getX() - getX(), z = target.getZ() - getZ();
            double y = target.getBoundingBox().minY + target.getBbHeight() / 3 - arrow.getY();
            int difficulty = level().getDifficulty().getId();
            arrow.shoot(x, y + Math.sqrt(x * x + z * z) * .2F, z, 1.6F, 14 - difficulty * 4);
            int power = EnchantmentsAC.level(weapon, Enchantments.POWER);
            double base = getAttribute(Attributes.ATTACK_DAMAGE).getBaseValue();
            arrow.setBaseDamage(strength * base + random.nextGaussian() * .25 + difficulty * .11F + (power > 0 ? power * .5 + .5 : 0));
            // 击退由箭矢携带的 weapon 物品组件（Enchantments.PUNCH）自动结算。
            if (EnchantmentsAC.level(weapon, Enchantments.FLAME) > 0) arrow.igniteForSeconds(100);
            playSound(SoundEvents.SKELETON_SHOOT, 1, 1 / (random.nextFloat() * .4F + .8F));
            level().addFreshEntity(arrow);
        }
        @Override protected void doPush(Entity other) {
            if (!Antimatter.collide(this, other, Skeleton.class)) super.doPush(other);
        }
        @Override protected SoundEvent getAmbientSound() { return SoundEvents.SKELETON_AMBIENT; }
        @Override protected SoundEvent getHurtSound(DamageSource source) { return SoundEvents.SKELETON_HURT; }
        @Override protected SoundEvent getDeathSound() { return SoundEvents.SKELETON_DEATH; }
        @Override protected void playStepSound(BlockPos pos, BlockState state) { playSound(SoundEvents.SKELETON_STEP, .15F, 1); }
    }
}
