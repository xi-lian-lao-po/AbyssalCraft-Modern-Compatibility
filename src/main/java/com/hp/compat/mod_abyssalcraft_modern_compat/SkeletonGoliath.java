package com.hp.compat.mod_abyssalcraft_modern_compat;

import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.sounds.*;
import net.minecraft.world.*;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.entity.monster.*;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.ai.attributes.*;
import net.minecraft.world.entity.ai.goal.*;
import net.minecraft.world.entity.ai.goal.target.*;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.*;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraftforge.common.ForgeConfigSpec;

final class SkeletonGoliath extends ArmedUndead {
    private static final AttributeModifier HOLIDAY = new AttributeModifier(UUID.fromString("648d7064-6a60-4f59-8abe-c2c23a6dd7a9"),
            "Halloween attack boost", 5, AttributeModifier.Operation.ADDITION);
    private static ForgeConfigSpec.DoubleValue health, damage;
    private boolean initialized;

    SkeletonGoliath(EntityType<? extends SkeletonGoliath> type, Level level) { super(type, level); }

    static void configure(ForgeConfigSpec.Builder config) {
        config.push("skeletonGoliath");
        health = config.defineInRange("health", 100.0, 1.0, 512.0);
        damage = config.defineInRange("attackDamage", 20.0, 0.0, 1024.0);
        config.pop();
    }

    static AttributeSupplier.Builder attributes() {
        return createMonsterAttributes().add(Attributes.FOLLOW_RANGE, 32).add(Attributes.KNOCKBACK_RESISTANCE, 0.3)
                .add(Attributes.MOVEMENT_SPEED, 0.23F).add(Attributes.MAX_HEALTH, 100).add(Attributes.ATTACK_DAMAGE, 20);
    }

    @Override protected void registerGoals() {
        goalSelector.addGoal(2, new MeleeAttackGoal(this, 1, true));
        goalSelector.addGoal(3, new MoveTowardsRestrictionGoal(this, 1));
        goalSelector.addGoal(4, new RandomStrollGoal(this, 1));
        goalSelector.addGoal(5, new FleeSunGoal(this, 1));
        goalSelector.addGoal(7, new RandomLookAroundGoal(this));
        goalSelector.addGoal(7, new LookAtPlayerGoal(this, Player.class, 8));
        goalSelector.addGoal(7, new LookAtPlayerGoal(this, AbyssalZombie.class, 8));
        goalSelector.addGoal(7, new LookAtPlayerGoal(this, Zombie.class, 8));
        goalSelector.addGoal(7, new LookAtPlayerGoal(this, DepthsGhoul.class, 8));
        goalSelector.addGoal(7, new LookAtPlayerGoal(this, Skeleton.class, 8));
        goalSelector.addGoal(7, new LookAtPlayerGoal(this, SkeletonGoliath.class, 8));
        targetSelector.addGoal(1, new HurtByTargetGoal(this));
        targetSelector.addGoal(2, new NearestAttackableTargetGoal<>(this, Player.class, true));
    }

    @Override public SpawnGroupData finalizeSpawn(ServerLevelAccessor world, DifficultyInstance difficulty, MobSpawnType type,
            SpawnGroupData group, CompoundTag tag) {
        if (initialized) return group;
        var result = super.finalizeSpawn(world, difficulty, type, group, tag);
        initialized = true;
        double factor = AbyssalMobs.hardcore.get() ? 2 : 1;
        getAttribute(Attributes.MAX_HEALTH).setBaseValue(health.get() * factor);
        getAttribute(Attributes.ATTACK_DAMAGE).setBaseValue(damage.get() * factor);
        setHealth(getMaxHealth());
        applyHoliday(HOLIDAY);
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

    @Override public void aiStep() {
        sunlight(8);
        super.aiStep();
    }

    @Override public boolean doHurtTarget(Entity target) {
        AbyssalMobs.pierce(this, target, (float)getAttribute(Attributes.ATTACK_DAMAGE).getBaseValue() * 0.075F);
        return super.doHurtTarget(target);
    }

    // 棍棒属于右臂几何，手部查询仅提供物品视图，不写入装备槽或叠加装备掉落。
    @Override public ItemStack getItemInHand(InteractionHand hand) {
        return hand == InteractionHand.MAIN_HAND ? new ItemStack(Materials.items.get("cudgel").get()) : super.getItemInHand(hand);
    }

    @Override public float getVoicePitch() { return random.nextFloat() - random.nextFloat() * 0.2F + 0.6F; }
    @Override protected SoundEvent getAmbientSound() { return SoundEvents.SKELETON_AMBIENT; }
    @Override protected SoundEvent getHurtSound(DamageSource source) { return SoundEvents.SKELETON_HURT; }
    @Override protected SoundEvent getDeathSound() { return SoundEvents.SKELETON_DEATH; }
    @Override protected void playStepSound(BlockPos pos, BlockState state) { playSound(SoundEvents.SKELETON_STEP, 0.15F, 1); }
}
