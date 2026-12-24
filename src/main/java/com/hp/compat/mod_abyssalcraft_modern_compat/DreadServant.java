package com.hp.compat.mod_abyssalcraft_modern_compat;

import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.*;
import net.minecraft.sounds.*;
import net.minecraft.world.DifficultyInstance;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.ai.attributes.*;
import net.minecraft.world.entity.ai.goal.*;
import net.minecraft.world.entity.ai.goal.target.*;
import net.minecraft.world.entity.ai.navigation.*;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.*;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraftforge.common.ForgeConfigSpec;

abstract class DreadServant extends Monster {
    private static ForgeConfigSpec.DoubleValue fistHealth, spawnHealth, fistPower, spawnPower;
    private boolean initialized;
    DreadServant(EntityType<? extends DreadServant> type, Level world) { super(type, world); }

    static void configure(ForgeConfigSpec.Builder config) {
        config.push("chagarothMinions");
        fistHealth = config.defineInRange("fistHealth", 50.0, 1.0, 512.0);
        spawnHealth = config.defineInRange("spawnHealth", 40.0, 1.0, 512.0);
        fistPower = config.defineInRange("fistAttackDamage", 7.5, 0.0, 1024.0);
        spawnPower = config.defineInRange("spawnAttackDamage", 8.0, 0.0, 1024.0);
        config.pop();
    }
    static AttributeSupplier.Builder attributes(boolean spawn) {
        return createMonsterAttributes().add(Attributes.KNOCKBACK_RESISTANCE, spawn ? .1 : .3)
                .add(Attributes.MOVEMENT_SPEED, spawn ? .45 : .23F).add(Attributes.MAX_HEALTH, spawn ? 40 : 50)
                .add(Attributes.ATTACK_DAMAGE, spawn ? 8 : 7.5);
    }
    @Override protected void registerGoals() {
        double speed = this instanceof Spawn ? .35 : 1;
        int priority = this instanceof Spawn ? 1 : 2;
        goalSelector.addGoal(priority, new MeleeAttackGoal(this, speed, true));
        goalSelector.addGoal(priority + 1, new MoveTowardsRestrictionGoal(this, speed));
        goalSelector.addGoal(priority + 2, new RandomStrollGoal(this, speed));
        goalSelector.addGoal(priority + 3, new RandomLookAroundGoal(this));
        goalSelector.addGoal(priority + 3, new LookAtPlayerGoal(this, Player.class, 8));
        targetSelector.addGoal(1, new HurtByTargetGoal(this));
        targetSelector.addGoal(2, new NearestAttackableTargetGoal<>(this, Player.class, true));
    }

    @Override public SpawnGroupData finalizeSpawn(ServerLevelAccessor world, DifficultyInstance difficulty, MobSpawnType reason,
            SpawnGroupData group, CompoundTag tag) {
        if (initialized) return group;
        var result = super.finalizeSpawn(world, difficulty, reason, group, tag);
        initialized = true;
        double factor = AbyssalMobs.hardcore.get() ? 2 : 1;
        getAttribute(Attributes.MAX_HEALTH).setBaseValue((this instanceof Spawn ? spawnHealth : fistHealth).get() * factor);
        getAttribute(Attributes.ATTACK_DAMAGE).setBaseValue((this instanceof Spawn ? spawnPower : fistPower).get() * factor);
        setHealth(getMaxHealth());
        return result;
    }
    @Override public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        tag.putBoolean("AbyssalSpawnApplied", initialized);
    }
    @Override public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        initialized = tag.getBoolean("AbyssalSpawnApplied");
    }

    static final class Fist extends DreadServant {
        Fist(EntityType<? extends Fist> type, Level level) { super(type, level); }
        @Override public boolean doHurtTarget(Entity target) {
            AbyssalMobs.pierce(this, target, (float)getAttribute(Attributes.ATTACK_DAMAGE).getBaseValue() * .2F);
            return super.doHurtTarget(target);
        }
        @Override protected void playStepSound(BlockPos pos, BlockState state) { playSound(SoundEvents.SPIDER_STEP, .15F, 1); }
    }

    static final class Spawn extends DreadServant {
        private static final EntityDataAccessor<Boolean> CLIMB = SynchedEntityData.defineId(Spawn.class, EntityDataSerializers.BOOLEAN);
        Spawn(EntityType<? extends Spawn> type, Level level) { super(type, level); }
        @Override public boolean doHurtTarget(Entity target) {
            boolean hit = super.doHurtTarget(target);
            if (hit && target instanceof LivingEntity victim) victim.addEffect(new MobEffectInstance(Afflictions.DREAD.get(), 100));
            AbyssalMobs.pierce(this, target, (float)getAttribute(Attributes.ATTACK_DAMAGE).getBaseValue() * .1875F);
            return hit;
        }
        @Override protected void defineSynchedData() {
            super.defineSynchedData();
            entityData.define(CLIMB, false);
        }
        @Override public void tick() {
            super.tick();
            if (!level().isClientSide) entityData.set(CLIMB, horizontalCollision);
        }
        @Override protected PathNavigation createNavigation(Level world) { return new WallClimberNavigation(this, world); }
        @Override public boolean onClimbable() { return entityData.get(CLIMB); }
        @Override public boolean canBreatheUnderwater() { return true; }
        @Override public boolean causeFallDamage(float distance, float multiplier, DamageSource damage) { return false; }
        @Override public MobType getMobType() { return MobType.ARTHROPOD; }
        @Override public float getVoicePitch() { return random.nextFloat() - random.nextFloat() * .2F + .6F; }
        @Override protected SoundEvent getAmbientSound() { return AbyssalMobs.SPAWN_IDLE.get(); }
        @Override protected SoundEvent getHurtSound(DamageSource damage) { return AbyssalMobs.SPAWN_HIT.get(); }
        @Override protected SoundEvent getDeathSound() { return AbyssalMobs.SPAWN_DEATH.get(); }
        @Override protected void playStepSound(BlockPos pos, BlockState state) { playSound(SoundEvents.ZOMBIE_STEP, .15F, 1); }
    }
}
