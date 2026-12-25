package com.hp.compat.mod_abyssalcraft_modern_compat;

import net.minecraft.resources.Identifier;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.*;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.syncher.*;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.*;
import net.minecraft.world.DifficultyInstance;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.ai.attributes.*;
import net.minecraft.world.entity.ai.goal.*;
import net.minecraft.world.entity.ai.goal.target.*;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.*;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.neoforged.neoforge.common.ModConfigSpec;

final class Dreadguard extends ArmedUndead {
    private static final EntityDataAccessor<Integer> TIMER = SynchedEntityData.defineId(Dreadguard.class, EntityDataSerializers.INT);
    private static final AttributeModifier HOLIDAY = new AttributeModifier(Identifier.fromNamespaceAndPath(Catalog.NS, "halloween_attack_boost"),
            5, AttributeModifier.Operation.ADD_VALUE);
    private static ModConfigSpec.DoubleValue health, attack;
    private boolean initialized;

    Dreadguard(EntityType<? extends Dreadguard> type, Level world) { super(type, world); }
    static void configure(ModConfigSpec.Builder config) {
        config.push("dreadguard");
        health = config.defineInRange("health", 120.0, 1.0, 512.0);
        attack = config.defineInRange("attackDamage", 10.0, 0.0, 1024.0);
        config.pop();
    }
    static AttributeSupplier.Builder attributes() {
        return createMonsterAttributes().add(Attributes.MOVEMENT_SPEED, .23F).add(Attributes.MAX_HEALTH, 120)
                .add(Attributes.ATTACK_DAMAGE, 10);
    }
    @Override protected void registerGoals() {
        goalSelector.addGoal(2, new MeleeAttackGoal(this, 1, true));
        goalSelector.addGoal(3, new MoveTowardsRestrictionGoal(this, 1));
        goalSelector.addGoal(4, new RandomStrollGoal(this, 1));
        goalSelector.addGoal(5, new RandomLookAroundGoal(this));
        goalSelector.addGoal(5, new LookAtPlayerGoal(this, Player.class, 8));
        targetSelector.addGoal(1, new HurtByTargetGoal(this));
        targetSelector.addGoal(2, new NearestAttackableTargetGoal<>(this, Player.class, true));
    }
    @Override protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(TIMER, 0);
    }
    @Override public int getArmorValue() { return Math.min(20, super.getArmorValue() + 2); }
    @Override public SpawnGroupData finalizeSpawn(ServerLevelAccessor world, DifficultyInstance difficulty, EntitySpawnReason reason,
            SpawnGroupData group) {
        if (initialized) return group;
        var result = super.finalizeSpawn(world, difficulty, reason, group);
        initialized = true;
        double factor = AbyssalMobs.hardcore.get() ? 2 : 1;
        getAttribute(Attributes.MAX_HEALTH).setBaseValue(health.get() * factor);
        getAttribute(Attributes.ATTACK_DAMAGE).setBaseValue(attack.get() * factor);
        setHealth(getMaxHealth());
        applyHoliday(HOLIDAY);
        if (getItemBySlot(EquipmentSlot.HEAD).isEmpty()) setItemSlot(EquipmentSlot.HEAD, item("dhelmet"));
        setItemSlot(EquipmentSlot.CHEST, item("dplate"));
        setItemSlot(EquipmentSlot.LEGS, item("dlegs"));
        setItemSlot(EquipmentSlot.FEET, item("dboots"));
        return result;
    }
    private static ItemStack item(String name) { return new ItemStack(Materials.items.get(name).get()); }
    @Override protected SoundEvent getAmbientSound() { return AbyssalMobs.GUARD_IDLE.get(); }
    @Override protected SoundEvent getHurtSound(DamageSource source) { return AbyssalMobs.GUARD_HIT.get(); }
    @Override protected SoundEvent getDeathSound() { return AbyssalMobs.GUARD_DEATH.get(); }
    @Override protected void playStepSound(BlockPos pos, BlockState state) { playSound(SoundEvents.ZOMBIE_STEP, .15F, 1); }

    private static void infect(LivingEntity target) {
        if (!Afflictions.DREAD.get().immune(target)) target.addEffect(new MobEffectInstance(Afflictions.DREAD, 100));
    }
    @Override public boolean doHurtTarget(ServerLevel level, Entity target) {
        boolean hit = super.doHurtTarget(level, target);
        if (hit && target instanceof LivingEntity living) infect(living);
        AbyssalMobs.pierce(this, target, (float)getAttribute(Attributes.ATTACK_DAMAGE).getBaseValue() * .15F);
        return hit;
    }
    private void spit(ServerLevel world, LivingEntity target) {
        float damage = (float)(getAttribute(Attributes.ATTACK_DAMAGE).getBaseValue() * Math.max(0, 4.5 - distanceTo(target)) / 10);
        if (damage <= 0) return;
        var holder = world.registryAccess().lookupOrThrow(Registries.DAMAGE_TYPE).getOrThrow(Afflictions.DREAD_DAMAGE);
        if (target.hurtServer(world, new DamageSource(holder), damage)) infect(target);
    }
    @Override public void aiStep() {
        if (level() instanceof ServerLevel world && isAlive()) {
            int timer = entityData.get(TIMER);
            if (timer <= -200 && getTarget() != null && distanceToSqr(getTarget()) <= 64) timer = 60;
            else if (timer > 0) {
                setDeltaMovement(getDeltaMovement().multiply(0, 1, 0));
                setSpeed(0);
                world.broadcastEntityEvent(this, (byte)23);
                if (timer > 30 && tickCount % 5 == 0) world.playSound(null, BlockPos.containing(getX() + .5, getEyeY(), getZ() + .5),
                        AbyssalMobs.GUARD_SPEW.get(), getSoundSource(), .7F + random.nextFloat(), random.nextFloat() * .5F + .2F);
                var target = BreathAttack.target(this, 4, 8, 4);
                if (target != null) {
                    for (var victim : world.getEntitiesOfClass(LivingEntity.class, target.getBoundingBox().inflate(2), Entity::isAlive))
                        if (random.nextInt(3) == 0) spit(world, victim);
                    spit(world, target);
                }
            }
            entityData.set(TIMER, Math.max(-200, timer - 1));
        }
        super.aiStep();
    }
    @Override public void handleEntityEvent(byte id) {
        if (id != 23) { super.handleEntityEvent(id); return; }
        var look = getLookAngle();
        var shard = new ItemParticleOption(ParticleTypes.ITEM, Materials.items.get("dreadshard").get());
        var fragment = new ItemParticleOption(ParticleTypes.ITEM, Materials.items.get("dreadfragment").get());
        for (int i = 0; i < 15; i++) {
            double spread = (5 + random.nextDouble() * 2.5) * .0075;
            double speed = .5 + random.nextDouble() * .5;
            var v = look.add(random.nextGaussian() * spread, random.nextGaussian() * spread, random.nextGaussian() * spread).scale(speed);
            level().addParticle(shard, getX() + random.nextDouble() - .5, getEyeY() + random.nextDouble() - .5,
                    getZ() + random.nextDouble() - .5, v.x, v.y, v.z);
            level().addParticle(fragment, getX() + random.nextDouble() - .5, getEyeY() + random.nextDouble() - .5,
                    getZ() + random.nextDouble() - .5, v.x, v.y, v.z);
        }
    }
    @Override protected void addAdditionalSaveData(ValueOutput output) {
        super.addAdditionalSaveData(output);
        output.putBoolean("AbyssalSpawnApplied", initialized);
        output.putInt("BarfTimer", entityData.get(TIMER));
    }
    @Override protected void readAdditionalSaveData(ValueInput input) {
        super.readAdditionalSaveData(input);
        initialized = input.getBooleanOr("AbyssalSpawnApplied", false);
        entityData.set(TIMER, input.getIntOr("BarfTimer", 0));
    }
}
