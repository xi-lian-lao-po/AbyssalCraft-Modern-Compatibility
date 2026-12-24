package com.hp.compat.mod_abyssalcraft_modern_compat;

import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.*;
import net.minecraft.sounds.*;
import net.minecraft.world.*;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.ai.attributes.*;
import net.minecraft.world.entity.monster.*;
import net.minecraft.world.item.*;
import net.minecraft.world.level.*;
import net.minecraft.world.level.block.state.BlockState;

abstract class CoralUndead extends ArmedUndead {
    private static final EntityDataAccessor<Boolean> CHILD = SynchedEntityData.defineId(CoralUndead.class, EntityDataSerializers.BOOLEAN);
    private static final AttributeModifier SPEED = new AttributeModifier(UUID.fromString("b9766b59-9566-4402-bc1f-2ee2a276d836"),
            "Baby speed boost", 0.5, AttributeModifier.Operation.MULTIPLY_BASE);
    private static final AttributeModifier HOLIDAY = new AttributeModifier(UUID.fromString("648d7064-6a60-4f59-8abe-c2c23a6dd7a9"),
            "Halloween attack boost", 3.0, AttributeModifier.Operation.ADDITION);
    private record Group(boolean baby) implements SpawnGroupData {}
    private boolean initialized;

    CoralUndead(EntityType<? extends CoralUndead> type, Level level) { super(type, level); }

    @Override protected void defineSynchedData() {
        super.defineSynchedData();
        entityData.define(CHILD, false);
    }

    @Override public void onSyncedDataUpdated(EntityDataAccessor<?> key) {
        super.onSyncedDataUpdated(key);
        if (key.equals(CHILD)) refreshDimensions();
    }

    @Override public boolean isBaby() { return entityData.get(CHILD); }
    @Override public void setBaby(boolean baby) {
        entityData.set(CHILD, baby);
        if (!level().isClientSide) {
            var speed = getAttribute(Attributes.MOVEMENT_SPEED);
            speed.removeModifier(SPEED);
            if (baby) speed.addTransientModifier(SPEED);
        }
    }

    @Override public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        tag.putBoolean("IsBaby", isBaby());
        tag.putBoolean("AbyssalSpawnApplied", initialized);
    }

    @Override public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        setBaby(tag.getBoolean("IsBaby"));
        initialized = tag.getBoolean("AbyssalSpawnApplied");
    }

    protected void chooseVariant(ServerLevelAccessor world) {}
    protected abstract int sunFireSeconds();

    private boolean wasteland() { return level().dimension().location().toString().equals(GatewayRoute.WORLDS.get(1)); }

    @Override public void aiStep() {
        if (!level().isClientSide && !isBaby() && !wasteland() && isSunBurnTick()) {
            ItemStack head = getItemBySlot(EquipmentSlot.HEAD);
            if (head.isEmpty()) setSecondsOnFire(sunFireSeconds());
            else if (head.isDamageableItem() && random.nextBoolean()) {
                head.setDamageValue(head.getDamageValue() + 1);
                if (head.getDamageValue() >= head.getMaxDamage()) {
                    broadcastBreakEvent(EquipmentSlot.HEAD);
                    setItemSlot(EquipmentSlot.HEAD, ItemStack.EMPTY);
                }
            }
        }
        super.aiStep();
    }

    @Override public boolean doHurtTarget(Entity target) {
        boolean hit = super.doHurtTarget(target);
        if (hit) {
            if (target instanceof LivingEntity living && (wasteland() || AbyssalMobs.infect.get())
                    && !Afflictions.CORAL.get().immune(living))
                living.addEffect(new MobEffectInstance(Afflictions.CORAL.get(), 100), this);
            int difficulty = level().getDifficulty().getId();
            if (getMainHandItem().isEmpty() && isOnFire() && random.nextFloat() < difficulty * 0.3F)
                target.setSecondsOnFire(2 * difficulty);
        }
        AbyssalMobs.pierce(this, target, 1.5F);
        return hit;
    }

    @Override public SpawnGroupData finalizeSpawn(ServerLevelAccessor world, DifficultyInstance difficulty, MobSpawnType type,
            SpawnGroupData group, CompoundTag tag) {
        if (initialized) return group;
        initialized = true;
        var data = super.finalizeSpawn(world, difficulty, type, group, tag);
        chooseVariant(world);
        if (data == null) data = new Group(Zombie.getSpawnAsBabyOdds(world.getRandom()));
        if (data instanceof Group g) setBaby(g.baby());
        boolean hardcore = AbyssalMobs.hardcore.get();
        if (hardcore) {
            getAttribute(Attributes.MAX_HEALTH).setBaseValue(getAttribute(Attributes.MAX_HEALTH).getBaseValue() * 2);
            getAttribute(Attributes.ATTACK_DAMAGE).setBaseValue(getAttribute(Attributes.ATTACK_DAMAGE).getBaseValue() * 2);
            setHealth(getMaxHealth());
        }
        outfit(difficulty, HOLIDAY);
        return data;
    }

    @Override protected void playStepSound(BlockPos pos, BlockState state) { playSound(SoundEvents.ZOMBIE_STEP, 0.15F, 1); }
}
