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
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.*;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;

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
    @Override public boolean checkSpawnRules(LevelAccessor world, EntitySpawnReason reason) {
        if (level().isBrightOutside() || getY() < world.getSeaLevel()) return false;
        float moon = world instanceof ServerLevel server ? server.getMoonBrightness(blockPosition()) : 1F;
        return (moon == 0 || random.nextFloat() + .01F > moon) && super.checkSpawnRules(world, reason);
    }
    @Override public SpawnGroupData finalizeSpawn(ServerLevelAccessor world, DifficultyInstance difficulty, EntitySpawnReason reason,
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
    @Override protected void addAdditionalSaveData(ValueOutput output) {
        super.addAdditionalSaveData(output);
        output.putBoolean("AbyssalSpawnApplied", initialized);
    }
    @Override protected void readAdditionalSaveData(ValueInput input) {
        super.readAdditionalSaveData(input);
        initialized = input.getBooleanOr("AbyssalSpawnApplied", false);
    }
    @Override public boolean doHurtTarget(ServerLevel level, Entity target) {
        AbyssalMobs.pierce(this, target, (float)getAttribute(Attributes.ATTACK_DAMAGE).getBaseValue() * .1875F);
        return super.doHurtTarget(level, target);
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
