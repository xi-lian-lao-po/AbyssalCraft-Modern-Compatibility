package com.hp.compat.mod_abyssalcraft_modern_compat;

import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.sounds.*;
import net.minecraft.world.DifficultyInstance;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.*;
import net.minecraft.world.entity.ai.goal.target.*;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.*;
import net.minecraft.world.level.block.state.BlockState;

final class DarkOffspring extends Monster {
    private boolean initialized;
    DarkOffspring(EntityType<? extends DarkOffspring> type, Level world) { super(type, world); }
    @Override protected void registerGoals() {
        goalSelector.addGoal(0, new FloatGoal(this));
        goalSelector.addGoal(3, new MeleeAttackGoal(this, .35, true));
        goalSelector.addGoal(4, new MoveTowardsRestrictionGoal(this, .35));
        goalSelector.addGoal(5, new RandomStrollGoal(this, .35));
        goalSelector.addGoal(6, new RandomLookAroundGoal(this));
        goalSelector.addGoal(6, new LookAtPlayerGoal(this, Player.class, 8));
        targetSelector.addGoal(1, new HurtByTargetGoal(this).setAlertOthers());
        targetSelector.addGoal(2, new NearestAttackableTargetGoal<>(this, Player.class, true));
    }
    @Override public boolean checkSpawnRules(LevelAccessor world, MobSpawnType reason) {
        if (level().isDay() || getY() < world.getSeaLevel()) return false;
        float moon = world.getMoonBrightness();
        return (moon == 0 || random.nextFloat() + .01F > moon) && super.checkSpawnRules(world, reason);
    }
    @Override public SpawnGroupData finalizeSpawn(ServerLevelAccessor world, DifficultyInstance difficulty, MobSpawnType reason,
            SpawnGroupData group) {
        if (initialized) return group;
        var data = super.finalizeSpawn(world, difficulty, reason, group);
        initialized = true;
        if (AbyssalMobs.hardcore.get()) {
            getAttribute(Attributes.MAX_HEALTH).setBaseValue(80);
            getAttribute(Attributes.ATTACK_DAMAGE).setBaseValue(8);
            setHealth(getMaxHealth());
        }
        return data;
    }
    @Override public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        tag.putBoolean("AbyssalSpawnApplied", initialized);
    }
    @Override public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        initialized = tag.getBoolean("AbyssalSpawnApplied");
    }
    @Override public boolean doHurtTarget(Entity target) {
        AbyssalMobs.pierce(this, target, (float)getAttribute(Attributes.ATTACK_DAMAGE).getBaseValue() * .1875F);
        return super.doHurtTarget(target);
    }
    @Override protected EntityDimensions getDefaultDimensions(Pose pose) {
        EntityDimensions dimensions = super.getDefaultDimensions(pose);
        return dimensions.withEyeHeight(dimensions.height() * .7F);
    }
    @Override protected float getSoundVolume() { return 3; }
    @Override public float getVoicePitch() {
        float base = random.nextBoolean() ? 1.5F : .5F;
        return base + (random.nextFloat() - random.nextFloat()) * .2F;
    }
    @Override protected SoundEvent getAmbientSound() { return SoundEvents.SHEEP_AMBIENT; }
    @Override protected SoundEvent getHurtSound(DamageSource source) { return SoundEvents.SHEEP_HURT; }
    @Override protected SoundEvent getDeathSound() { return SoundEvents.SHEEP_DEATH; }
    @Override protected void playStepSound(BlockPos pos, BlockState state) { playSound(SoundEvents.SHEEP_STEP, .15F, 1); }
}
