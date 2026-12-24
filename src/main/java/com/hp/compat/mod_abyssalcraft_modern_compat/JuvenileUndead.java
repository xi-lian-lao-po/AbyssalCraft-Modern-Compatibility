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

abstract class JuvenileUndead extends ArmedUndead {
    private static final EntityDataAccessor<Boolean> CHILD = SynchedEntityData.defineId(JuvenileUndead.class, EntityDataSerializers.BOOLEAN);
    private static final AttributeModifier SPEED = new AttributeModifier(UUID.fromString("b9766b59-9566-4402-bc1f-2ee2a276d836"),
            "Baby speed boost", 0.5, AttributeModifier.Operation.MULTIPLY_BASE);
    protected static final AttributeModifier HOLIDAY = new AttributeModifier(UUID.fromString("648d7064-6a60-4f59-8abe-c2c23a6dd7a9"),
            "Halloween attack boost", 3.0, AttributeModifier.Operation.ADDITION);
    protected record Group(boolean baby) implements SpawnGroupData {}
    protected boolean initialized;

    JuvenileUndead(EntityType<? extends JuvenileUndead> type, Level level) { super(type, level); }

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
}
