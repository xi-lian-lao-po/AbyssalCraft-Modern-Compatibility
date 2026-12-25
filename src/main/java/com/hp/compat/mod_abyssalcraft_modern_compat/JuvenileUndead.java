package com.hp.compat.mod_abyssalcraft_modern_compat;

import net.minecraft.resources.ResourceLocation;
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
    private static final AttributeModifier SPEED = new AttributeModifier(ResourceLocation.fromNamespaceAndPath(Catalog.NS, "baby_speed_boost"),
            0.5, AttributeModifier.Operation.ADD_MULTIPLIED_BASE);
    protected static final AttributeModifier HOLIDAY = new AttributeModifier(ResourceLocation.fromNamespaceAndPath(Catalog.NS, "halloween_attack_boost"),
            3.0, AttributeModifier.Operation.ADD_VALUE);
    protected record Group(boolean baby) implements SpawnGroupData {}
    protected boolean initialized;

    JuvenileUndead(EntityType<? extends JuvenileUndead> type, Level level) { super(type, level); }

    @Override protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(CHILD, false);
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
            speed.removeModifier(SPEED.id());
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
