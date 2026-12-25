package com.hp.compat.mod_abyssalcraft_modern_compat;

import net.minecraft.world.DifficultyInstance;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.level.*;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;

abstract class AntiBeast extends Monster {
    private boolean initialized;
    AntiBeast(EntityType<? extends AntiBeast> type, Level level) { super(type, level); }
    @Override public SpawnGroupData finalizeSpawn(ServerLevelAccessor world, DifficultyInstance difficulty, EntitySpawnReason reason,
            SpawnGroupData group) {
        if (initialized) return group;
        var result = super.finalizeSpawn(world, difficulty, reason, group);
        initialized = true;
        if (AbyssalMobs.hardcore.get()) {
            var health = getAttribute(Attributes.MAX_HEALTH);
            health.setBaseValue(health.getBaseValue() * 2);
            setHealth(getMaxHealth());
        }
        return initializeGroup(world, difficulty, reason, result);
    }
    protected SpawnGroupData initializeGroup(ServerLevelAccessor world, DifficultyInstance difficulty, EntitySpawnReason reason,
            SpawnGroupData group) { return group; }
    @Override protected void addAdditionalSaveData(ValueOutput output) {
        super.addAdditionalSaveData(output);
        output.putBoolean("AbyssalSpawnApplied", initialized);
    }
    @Override protected void readAdditionalSaveData(ValueInput input) {
        super.readAdditionalSaveData(input);
        initialized = input.getBooleanOr("AbyssalSpawnApplied", false);
    }
}
