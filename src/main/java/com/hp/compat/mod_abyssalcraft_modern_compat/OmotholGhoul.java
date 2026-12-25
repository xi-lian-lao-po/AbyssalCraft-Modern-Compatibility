package com.hp.compat.mod_abyssalcraft_modern_compat;

import net.minecraft.resources.Identifier;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.*;
import net.minecraft.world.*;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.*;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.ai.attributes.*;
import net.minecraft.world.entity.ai.goal.*;
import net.minecraft.world.entity.ai.goal.target.*;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.*;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.neoforged.neoforge.common.ModConfigSpec;

final class OmotholGhoul extends ArmedUndead {
    private static final AttributeModifier HOLIDAY = new AttributeModifier(Identifier.fromNamespaceAndPath(Catalog.NS, "halloween_attack_boost"),
            5, AttributeModifier.Operation.ADD_VALUE);
    private static ModConfigSpec.DoubleValue health, damage;
    private boolean initialized;

    OmotholGhoul(EntityType<? extends OmotholGhoul> type, Level level) { super(type, level); }

    static void configure(ModConfigSpec.Builder config) {
        config.push("omotholGhoul");
        health = config.defineInRange("health", 150.0, 1.0, 512.0);
        damage = config.defineInRange("attackDamage", 15.0, 0.0, 1024.0);
        config.pop();
    }

    static AttributeSupplier.Builder attributes() {
        return createMonsterAttributes().add(Attributes.FOLLOW_RANGE, 64).add(Attributes.KNOCKBACK_RESISTANCE, 0.2)
                .add(Attributes.MAX_HEALTH, 150).add(Attributes.ATTACK_DAMAGE, 15);
    }

    @Override protected void registerGoals() {
        goalSelector.addGoal(0, new FloatGoal(this));
        goalSelector.addGoal(2, new MeleeAttackGoal(this, 0.35, false));
        goalSelector.addGoal(3, new MoveTowardsRestrictionGoal(this, 0.35));
        goalSelector.addGoal(4, new RandomStrollGoal(this, 0.35));
        goalSelector.addGoal(7, new RandomLookAroundGoal(this));
        goalSelector.addGoal(7, new LookAtPlayerGoal(this, Player.class, 8));
        targetSelector.addGoal(1, new HurtByTargetGoal(this));
        targetSelector.addGoal(2, new NearestAttackableTargetGoal<>(this, Player.class, true));
    }

    @Override public SpawnGroupData finalizeSpawn(ServerLevelAccessor world, DifficultyInstance difficulty, EntitySpawnReason type,
            SpawnGroupData group) {
        if (initialized) return group;
        var result = super.finalizeSpawn(world, difficulty, type, group);
        initialized = true;
        double factor = AbyssalMobs.hardcore.get() ? 2 : 1;
        getAttribute(Attributes.MAX_HEALTH).setBaseValue(health.get() * factor);
        getAttribute(Attributes.ATTACK_DAMAGE).setBaseValue(damage.get() * factor);
        setHealth(getMaxHealth());
        outfit(world, difficulty, HOLIDAY);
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

    @Override public boolean doHurtTarget(ServerLevel level, Entity target) {
        swing(InteractionHand.MAIN_HAND);
        swing(InteractionHand.OFF_HAND);
        boolean hit = super.doHurtTarget(level, target);
        if (hit && target instanceof LivingEntity victim) {
            victim.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, 100), this);
            victim.addEffect(new MobEffectInstance(MobEffects.BLINDNESS, 20), this);
            victim.addEffect(new MobEffectInstance(MobEffects.NIGHT_VISION, 20), this);
        }
        AbyssalMobs.pierce(this, target, (float)getAttribute(Attributes.ATTACK_DAMAGE).getBaseValue() * 0.1F);
        return hit;
    }

    @Override public boolean canBeAffected(MobEffectInstance effect) {
        return effect.getEffect() != MobEffects.POISON && super.canBeAffected(effect);
    }
    @Override public float getVoicePitch() { return random.nextFloat() - random.nextFloat() * 0.2F + 0.6F; }
    @Override protected SoundEvent getAmbientSound() { return AbyssalMobs.GHOUL_IDLE.get(); }
    @Override protected SoundEvent getHurtSound(DamageSource source) { return AbyssalMobs.GHOUL_HIT.get(); }
    @Override protected SoundEvent getDeathSound() { return AbyssalMobs.GHOUL_DEATH.get(); }
    @Override protected void playStepSound(BlockPos pos, BlockState block) { playSound(SoundEvents.ZOMBIE_STEP, 0.15F, 1); }
}
