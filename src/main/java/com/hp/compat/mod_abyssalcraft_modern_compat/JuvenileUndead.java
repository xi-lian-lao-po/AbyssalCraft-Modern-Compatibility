package com.hp.compat.mod_abyssalcraft_modern_compat;

import net.minecraft.resources.Identifier;
import net.minecraft.network.syncher.*;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.ai.attributes.*;
import net.minecraft.world.level.*;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;

abstract class JuvenileUndead extends ArmedUndead {
    private static final EntityDataAccessor<Boolean> CHILD = SynchedEntityData.defineId(JuvenileUndead.class, EntityDataSerializers.BOOLEAN);
    private static final AttributeModifier SPEED = new AttributeModifier(Identifier.fromNamespaceAndPath(Catalog.NS, "baby_speed_boost"),
            0.5, AttributeModifier.Operation.ADD_MULTIPLIED_BASE);
    protected static final AttributeModifier HOLIDAY = new AttributeModifier(Identifier.fromNamespaceAndPath(Catalog.NS, "halloween_attack_boost"),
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
        if (!level().isClientSide()) {
            var speed = getAttribute(Attributes.MOVEMENT_SPEED);
            speed.removeModifier(SPEED.id());
            if (baby) speed.addTransientModifier(SPEED);
        }
    }

    @Override protected void addAdditionalSaveData(ValueOutput output) {
        super.addAdditionalSaveData(output);
        output.putBoolean("IsBaby", isBaby());
        output.putBoolean("AbyssalSpawnApplied", initialized);
    }

    @Override protected void readAdditionalSaveData(ValueInput input) {
        super.readAdditionalSaveData(input);
        setBaby(input.getBooleanOr("IsBaby", false));
        initialized = input.getBooleanOr("AbyssalSpawnApplied", false);
    }
}
