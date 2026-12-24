package com.hp.compat.mod_abyssalcraft_modern_compat;

import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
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

abstract class CoralUndead extends JuvenileUndead {
    CoralUndead(EntityType<? extends CoralUndead> type, Level level) { super(type, level); }

    protected void chooseVariant(ServerLevelAccessor world) {}
    protected abstract int sunFireSeconds();

    @Override public void aiStep() {
        sunlight(sunFireSeconds());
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
