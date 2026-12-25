package com.hp.compat.mod_abyssalcraft_modern_compat;

import java.time.LocalDate;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.*;
import net.minecraft.world.DifficultyInstance;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.ai.attributes.*;
import net.minecraft.world.entity.ai.goal.*;
import net.minecraft.world.entity.ai.goal.target.*;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.*;
import net.minecraft.world.level.*;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;

abstract class Golem extends Monster {
    private boolean initialized;
    Golem(EntityType<? extends Golem> type, Level level) { super(type, level); }

    static AttributeSupplier.Builder attributes(boolean dreadling) {
        return createMonsterAttributes().add(Attributes.MAX_HEALTH, dreadling ? 30 : 20)
                .add(Attributes.ATTACK_DAMAGE, dreadling ? 6 : 4);
    }

    @Override protected void registerGoals() {
        int move = this instanceof Dreadling ? 3 : 4;
        goalSelector.addGoal(2, new MeleeAttackGoal(this, .35, true));
        goalSelector.addGoal(move, new MoveTowardsRestrictionGoal(this, .35));
        goalSelector.addGoal(move + 1, new RandomStrollGoal(this, .35));
        goalSelector.addGoal(move + 2, new RandomLookAroundGoal(this));
        goalSelector.addGoal(move + 2, new LookAtPlayerGoal(this, Player.class, 8));
        if (this instanceof Dreadling) {
            targetSelector.addGoal(1, new HurtByTargetGoal(this));
            targetSelector.addGoal(2, new NearestAttackableTargetGoal<>(this, Player.class, true));
        } else {
            targetSelector.addGoal(1, new HurtByTargetGoal(this).setAlertOthers());
            if (this instanceof Abyssal) targetSelector.addGoal(2, new NearestAttackableTargetGoal<>(this, Dreaded.class, true));
            else {
                targetSelector.addGoal(2, new NearestAttackableTargetGoal<>(this, Abyssal.class, true));
                targetSelector.addGoal(3, new NearestAttackableTargetGoal<>(this, Player.class, true));
            }
        }
    }
    @Override public boolean doHurtTarget(ServerLevel level, Entity target) {
        boolean dreadling = this instanceof Dreadling;
        float power = (float)getAttribute(Attributes.ATTACK_DAMAGE).getBaseValue();
        if (!dreadling) AbyssalMobs.pierce(this, target, power * .1875F);
        boolean hit = super.doHurtTarget(level, target);
        if (dreadling) {
            if (hit && target instanceof LivingEntity victim && !Afflictions.DREAD.get().immune(victim))
                victim.addEffect(new MobEffectInstance(Afflictions.DREAD, 100));
            AbyssalMobs.pierce(this, target, power * .125F);
        }
        return hit;
    }
    @Override public SpawnGroupData finalizeSpawn(ServerLevelAccessor level, DifficultyInstance difficulty, EntitySpawnReason reason,
            SpawnGroupData group) {
        if (initialized) return group;
        var result = super.finalizeSpawn(level, difficulty, reason, group);
        initialized = true;
        boolean dreadling = this instanceof Dreadling;
        if (AbyssalMobs.hardcore.get()) {
            getAttribute(Attributes.MAX_HEALTH).setBaseValue(dreadling ? 60 : 40);
            getAttribute(Attributes.ATTACK_DAMAGE).setBaseValue(dreadling ? 12 : 8);
            setHealth(getMaxHealth());
        }
        var now = LocalDate.now();
        if (now.getMonthValue() == 10 && now.getDayOfMonth() == 31) {
            if (getItemBySlot(EquipmentSlot.HEAD).isEmpty() && random.nextFloat() < .25F) {
                setItemSlot(EquipmentSlot.HEAD, new ItemStack(random.nextFloat() < .1F ? Items.JACK_O_LANTERN : Items.CARVED_PUMPKIN));
                setDropChance(EquipmentSlot.HEAD, 0);
            }
            if (dreadling && !getAttribute(Attributes.ATTACK_DAMAGE).hasModifier(Dreadling.HOLIDAY.id()))
                getAttribute(Attributes.ATTACK_DAMAGE).addPermanentModifier(Dreadling.HOLIDAY);
        }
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
    @Override protected SoundEvent getAmbientSound() { return AbyssalMobs.GOLEM_IDLE.get(); }
    @Override protected SoundEvent getHurtSound(DamageSource source) { return AbyssalMobs.GOLEM_HIT.get(); }
    @Override protected SoundEvent getDeathSound() { return AbyssalMobs.GOLEM_DEATH.get(); }
    @Override protected void playStepSound(BlockPos pos, BlockState state) { playSound(SoundEvents.ZOMBIE_STEP, .15F, 1); }

    static final class Abyssal extends Golem {
        Abyssal(EntityType<? extends Abyssal> type, Level level) { super(type, level); }
    }
    static final class Dreaded extends Golem {
        Dreaded(EntityType<? extends Dreaded> type, Level level) { super(type, level); }
    }
    static final class Dreadling extends Golem {
        private static final AttributeModifier HOLIDAY = new AttributeModifier(Sacthoth.HOLIDAY.id(),
                3, AttributeModifier.Operation.ADD_VALUE);
        Dreadling(EntityType<? extends Dreadling> type, Level level) { super(type, level); }
        @Override protected SoundEvent getAmbientSound() { return SoundEvents.ZOMBIE_AMBIENT; }
        @Override protected SoundEvent getHurtSound(DamageSource source) { return SoundEvents.ZOMBIE_HURT; }
        @Override protected SoundEvent getDeathSound() { return SoundEvents.ZOMBIE_DEATH; }
    }
}
