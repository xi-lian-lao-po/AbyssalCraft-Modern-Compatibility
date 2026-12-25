package com.hp.compat.mod_abyssalcraft_modern_compat;

import net.minecraft.core.BlockPos;
import net.minecraft.network.syncher.*;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.*;
import net.minecraft.world.*;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.*;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.*;
import net.minecraft.world.entity.ai.goal.target.*;
import net.minecraft.world.entity.ai.navigation.*;
import net.minecraft.world.entity.animal.golem.IronGolem;
import net.minecraft.world.entity.monster.spider.Spider;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.*;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

final class AntiSpider extends AntiBeast {
    private static final EntityDataAccessor<Boolean> CLIMB = SynchedEntityData.defineId(AntiSpider.class, EntityDataSerializers.BOOLEAN);
    AntiSpider(EntityType<? extends AntiSpider> type, Level world) { super(type, world); }
    @Override protected void registerGoals() {
        goalSelector.addGoal(1, new FloatGoal(this));
        goalSelector.addGoal(3, new LeapAtTargetGoal(this, .4F));
        goalSelector.addGoal(4, new MeleeAttackGoal(this, 1, true) {
            @Override public boolean canContinueToUse() {
                if (getLightLevelDependentMagicValue() >= .5F && random.nextInt(100) == 0) {
                    setTarget(null);
                    return false;
                }
                return super.canContinueToUse();
            }
            @Override protected boolean canPerformAttack(LivingEntity target) {
                return isTimeToAttack() && mob.distanceToSqr(target) <= 4 + target.getBbWidth()
                        && mob.getSensing().hasLineOfSight(target);
            }
        });
        goalSelector.addGoal(5, new RandomStrollGoal(this, .8));
        goalSelector.addGoal(6, new LookAtPlayerGoal(this, Player.class, 8));
        goalSelector.addGoal(6, new RandomLookAroundGoal(this));
        targetSelector.addGoal(1, new HurtByTargetGoal(this));
        nightTarget(2, Spider.class);
        nightTarget(3, Player.class);
        nightTarget(4, IronGolem.class);
    }
    private <T extends LivingEntity> void nightTarget(int priority, Class<T> type) {
        targetSelector.addGoal(priority, new NearestAttackableTargetGoal<T>(this, type, true) {
            @Override public boolean canUse() { return getLightLevelDependentMagicValue() < .5F && super.canUse(); }
        });
    }
    @Override protected SpawnGroupData initializeGroup(ServerLevelAccessor world, DifficultyInstance difficulty, EntitySpawnReason reason,
            SpawnGroupData group) {
        var rng = world.getRandom();
        if (rng.nextInt(100) == 0) {
            var rider = AbyssalMobs.ANTI_SKELETON.get().create(level(), reason);
            if (rider != null) {
                rider.snapTo(getX(), getY(), getZ(), getYRot(), 0);
                rider.finalizeSpawn(world, difficulty, reason, null);
                rider.startRiding(this);
            }
        }
        if (group == null) {
            var buffs = new Spider.SpiderEffectsGroupData();
            if (world.getDifficulty() == Difficulty.HARD && rng.nextFloat() < .1F * difficulty.getSpecialMultiplier())
                buffs.setRandomEffect(rng);
            group = buffs;
        }
        if (group instanceof Spider.SpiderEffectsGroupData buffs && buffs.effect != null)
            addEffect(new MobEffectInstance(buffs.effect, Integer.MAX_VALUE));
        return group;
    }
    @Override protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(CLIMB, false);
    }
    @Override public void tick() { super.tick(); if (!level().isClientSide()) entityData.set(CLIMB, horizontalCollision); }
    @Override public boolean onClimbable() { return entityData.get(CLIMB); }
    @Override protected PathNavigation createNavigation(Level world) { return new WallClimberNavigation(this, world); }
    @Override protected Vec3 getPassengerAttachmentPoint(Entity passenger, EntityDimensions dimensions, float scale) {
        return new Vec3(0, dimensions.height() * .5, 0);
    }
    @Override protected EntityDimensions getDefaultDimensions(Pose pose) {
        return super.getDefaultDimensions(pose).withEyeHeight(.65F);
    }
    @Override public boolean canBeAffected(MobEffectInstance effect) {
        return effect.getEffect() != MobEffects.POISON && super.canBeAffected(effect);
    }
    @Override public void makeStuckInBlock(BlockState state, Vec3 speed) {
        if (!state.is(Blocks.COBWEB)) super.makeStuckInBlock(state, speed);
    }
    @Override public boolean doHurtTarget(ServerLevel level, Entity target) {
        AbyssalMobs.pierce(this, target, (float)getAttribute(Attributes.ATTACK_DAMAGE).getBaseValue() * .75F);
        return super.doHurtTarget(level, target);
    }
    @Override protected void doPush(Entity other) {
        if (!Antimatter.collide(this, other, Spider.class)) super.doPush(other);
    }
    @Override protected SoundEvent getAmbientSound() { return SoundEvents.SPIDER_AMBIENT; }
    @Override protected SoundEvent getHurtSound(DamageSource source) { return SoundEvents.SPIDER_HURT; }
    @Override protected SoundEvent getDeathSound() { return SoundEvents.SPIDER_DEATH; }
    @Override protected void playStepSound(BlockPos pos, BlockState state) { playSound(SoundEvents.SPIDER_STEP, .15F, 1); }
}
