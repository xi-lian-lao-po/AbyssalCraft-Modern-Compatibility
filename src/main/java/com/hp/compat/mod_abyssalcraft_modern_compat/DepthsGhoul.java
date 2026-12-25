package com.hp.compat.mod_abyssalcraft_modern_compat;

import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.*;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.ai.attributes.*;
import net.minecraft.world.entity.ai.goal.*;
import net.minecraft.world.entity.ai.goal.target.*;
import net.minecraft.world.entity.monster.skeleton.Skeleton;
import net.minecraft.world.entity.monster.zombie.Zombie;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.*;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.level.storage.loot.LootTable;

final class DepthsGhoul extends CoralUndead {
    private static final EntityDataAccessor<Integer> VARIANT = SynchedEntityData.defineId(DepthsGhoul.class, EntityDataSerializers.INT);

    DepthsGhoul(EntityType<? extends DepthsGhoul> type, Level world) { super(type, world); }

    static AttributeSupplier.Builder attributes() {
        return createMonsterAttributes().add(Attributes.FOLLOW_RANGE, 42).add(Attributes.KNOCKBACK_RESISTANCE, 0.3)
                .add(Attributes.MOVEMENT_SPEED, 0.23F).add(Attributes.MAX_HEALTH, 30).add(Attributes.ATTACK_DAMAGE, 5);
    }

    @Override protected void registerGoals() {
        goalSelector.addGoal(0, new FloatGoal(this));
        goalSelector.addGoal(2, new MeleeAttackGoal(this, 1, false));
        goalSelector.addGoal(3, new FleeSunGoal(this, 1));
        goalSelector.addGoal(4, new MoveTowardsRestrictionGoal(this, 1));
        goalSelector.addGoal(5, new RandomStrollGoal(this, 1));
        goalSelector.addGoal(7, new RandomLookAroundGoal(this));
        goalSelector.addGoal(7, new LookAtPlayerGoal(this, Player.class, 8));
        goalSelector.addGoal(7, new LookAtPlayerGoal(this, DepthsGhoul.class, 8));
        goalSelector.addGoal(7, new LookAtPlayerGoal(this, AbyssalZombie.class, 8));
        goalSelector.addGoal(7, new LookAtPlayerGoal(this, Zombie.class, 8));
        goalSelector.addGoal(7, new LookAtPlayerGoal(this, Skeleton.class, 8));
        goalSelector.addGoal(7, new LookAtPlayerGoal(this, SkeletonGoliath.class, 8));
        targetSelector.addGoal(1, new HurtByTargetGoal(this));
        targetSelector.addGoal(2, new NearestAttackableTargetGoal<>(this, Player.class, true));
    }

    @Override protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(VARIANT, 0);
    }

    int variant() { return entityData.get(VARIANT); }
    @Override protected int sunFireSeconds() { return 8; }
    @Override protected void chooseVariant(ServerLevelAccessor world) {
        var rng = world.getRandom();
        entityData.set(VARIANT, rng.nextFloat() < 0.2F ? rng.nextInt(4) : 0);
    }

    @Override protected void addAdditionalSaveData(ValueOutput output) {
        super.addAdditionalSaveData(output);
        output.putInt("GhoulType", variant());
    }
    @Override protected void readAdditionalSaveData(ValueInput input) {
        super.readAdditionalSaveData(input);
        entityData.set(VARIANT, Mth.clamp(input.getIntOr("GhoulType", 0), 0, 3));
    }
    @Override public Component getName() {
        return switch (variant()) {
            case 1 -> Component.literal("Pete");
            case 2 -> Component.literal("Mr. Wilson");
            case 3 -> Component.literal("Dr. Orange");
            default -> super.getName();
        };
    }

    @Override public boolean doHurtTarget(ServerLevel level, Entity target) {
        swing(InteractionHand.MAIN_HAND);
        swing(InteractionHand.OFF_HAND);
        return super.doHurtTarget(level, target);
    }
    @Override protected void dropFromLootTable(ServerLevel level, DamageSource source, boolean playerKilled) {
        ResourceKey<LootTable> table = ResourceKey.create(Registries.LOOT_TABLE,
                Identifier.fromNamespaceAndPath(Catalog.NS, "entities/" + Catalog.GHOUL_VARIANTS.get(variant())));
        dropFromLootTable(level, source, playerKilled, table);
    }
    @Override protected SoundEvent getAmbientSound() {
        return switch (variant()) {
            case 1 -> AbyssalMobs.PETE.get();
            case 2 -> AbyssalMobs.WILSON.get();
            case 3 -> AbyssalMobs.ORANGE.get();
            default -> AbyssalMobs.GHOUL_IDLE.get();
        };
    }
    @Override protected SoundEvent getHurtSound(DamageSource source) { return AbyssalMobs.GHOUL_HIT.get(); }
    @Override protected SoundEvent getDeathSound() { return AbyssalMobs.GHOUL_DEATH.get(); }
}
