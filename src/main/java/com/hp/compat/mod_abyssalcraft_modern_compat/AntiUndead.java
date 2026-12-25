package com.hp.compat.mod_abyssalcraft_modern_compat;

import net.minecraft.core.BlockPos;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.*;
import net.minecraft.world.*;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.ai.attributes.*;
import net.minecraft.world.entity.ai.goal.*;
import net.minecraft.world.entity.ai.goal.target.*;
import net.minecraft.world.entity.ai.navigation.GroundPathNavigation;
import net.minecraft.world.entity.monster.zombie.Zombie;
import net.minecraft.world.entity.npc.villager.Villager;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.*;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;

abstract class AntiUndead extends JuvenileUndead {
    AntiUndead(EntityType<? extends AntiUndead> type, Level world) { super(type, world); }

    @Override protected void registerGoals() {
        boolean small = this instanceof Husk;
        boolean ghoul = this instanceof Ghoul;
        goalSelector.addGoal(0, new FloatGoal(this));
        goalSelector.addGoal(2, new MeleeAttackGoal(this, 1, this instanceof Abyssal));
        goalSelector.addGoal(ghoul ? 3 : 5, new MoveTowardsRestrictionGoal(this, 1));
        if (this instanceof Husk husk)
            goalSelector.addGoal(6, new MoveThroughVillageGoal(this, 1, false, 4, () -> husk.doors));
        goalSelector.addGoal(ghoul ? 4 : small ? 7 : 6, new RandomStrollGoal(this, 1));
        int watch = ghoul ? 6 : 8;
        goalSelector.addGoal(watch, new RandomLookAroundGoal(this));
        goalSelector.addGoal(watch, new LookAtPlayerGoal(this, Player.class, 8));
        if (!small) {
            goalSelector.addGoal(watch, new LookAtPlayerGoal(this, AntiFighter.Mirror.class, 8));
            goalSelector.addGoal(watch, new LookAtPlayerGoal(this, Abyssal.class, 8));
            goalSelector.addGoal(watch, new LookAtPlayerGoal(this, Husk.class, 8));
            goalSelector.addGoal(watch, new LookAtPlayerGoal(this, Ghoul.class, 8));
            goalSelector.addGoal(watch, new LookAtPlayerGoal(this, AntiFighter.Archer.class, 8));
        }
        var revenge = new HurtByTargetGoal(this);
        targetSelector.addGoal(1, small ? revenge.setAlertOthers() : revenge);
        if (small) {
            targetSelector.addGoal(2, new NearestAttackableTargetGoal<>(this, Zombie.class, true));
            targetSelector.addGoal(4, new NearestAttackableTargetGoal<>(this, Villager.class, false));
        } else if (ghoul) {
            targetSelector.addGoal(2, new NearestAttackableTargetGoal<>(this, DepthsGhoul.class, true));
        } else {
            targetSelector.addGoal(2, new NearestAttackableTargetGoal<>(this, Husk.class, true));
            targetSelector.addGoal(3, new NearestAttackableTargetGoal<>(this, AbyssalZombie.class, true));
        }
        targetSelector.addGoal(this instanceof Abyssal ? 4 : 3, new NearestAttackableTargetGoal<>(this, Player.class, true));
    }
    @Override protected void doPush(Entity other) {
        Class<? extends LivingEntity> opposite = this instanceof Husk ? Zombie.class : this instanceof Ghoul ? DepthsGhoul.class : AbyssalZombie.class;
        if (!Antimatter.collide(this, other, opposite)) super.doPush(other);
    }
    @Override protected void playStepSound(BlockPos pos, BlockState state) { playSound(SoundEvents.ZOMBIE_STEP, .15F, 1); }

    @Override public SpawnGroupData finalizeSpawn(ServerLevelAccessor world, DifficultyInstance difficulty, EntitySpawnReason reason,
            SpawnGroupData group) {
        if (initialized) return group;
        initialized = true;
        group = super.finalizeSpawn(world, difficulty, reason, group);
        if (AbyssalMobs.hardcore.get()) {
            var attr = getAttribute(this instanceof Husk ? Attributes.FOLLOW_RANGE : Attributes.MAX_HEALTH);
            attr.setBaseValue(attr.getBaseValue() * 2);
            var attack = getAttribute(Attributes.ATTACK_DAMAGE);
            attack.setBaseValue(attack.getBaseValue() * 2);
            setHealth(getMaxHealth());
        }
        if (this instanceof Husk) outfit(world, difficulty, HOLIDAY);
        if (!(this instanceof Ghoul)) {
            if (group == null) {
                group = new Group(Zombie.getSpawnAsBabyOdds(world.getRandom()));
                // 旧群组构造器还会消耗一次未使用的骑乘判定。
                world.getRandom().nextFloat();
            }
            if (group instanceof Group data) setBaby(data.baby());
        }
        if (this instanceof Husk husk) {
            husk.bonuses(difficulty.getSpecialMultiplier());
        } else outfit(world, difficulty, HOLIDAY);
        return group;
    }

    static final class Husk extends AntiUndead {
        private final BreakDoorGoal doorGoal = new BreakDoorGoal(this, d -> d == Difficulty.HARD);
        private boolean doors;
        Husk(EntityType<? extends Husk> type, Level world) {
            super(type, world);
            ((GroundPathNavigation)getNavigation()).setCanOpenDoors(true);
        }
        static AttributeSupplier.Builder attributes() {
            return createMonsterAttributes().add(Attributes.FOLLOW_RANGE, 40).add(Attributes.ATTACK_DAMAGE, 3)
                    .add(Attributes.MOVEMENT_SPEED, .23F).add(Attributes.SPAWN_REINFORCEMENTS_CHANCE);
        }
        private void doors(boolean enabled) {
            if (doors == enabled) return;
            doors = enabled;
            if (enabled) goalSelector.addGoal(1, doorGoal);
            else goalSelector.removeGoal(doorGoal);
        }
        private void bonuses(float factor) {
            var reinforcements = getAttribute(Attributes.SPAWN_REINFORCEMENTS_CHANCE);
            reinforcements.setBaseValue(random.nextDouble() * 0.1F);
            doors(random.nextFloat() < factor * .1F);
            getAttribute(Attributes.KNOCKBACK_RESISTANCE).addPermanentModifier(new AttributeModifier(
                    Identifier.fromNamespaceAndPath(Catalog.NS, "random_spawn_bonus"), random.nextDouble() * .05F, AttributeModifier.Operation.ADD_VALUE));
            double range = random.nextDouble() * 1.5 * factor;
            if (range > 1) getAttribute(Attributes.FOLLOW_RANGE).addPermanentModifier(new AttributeModifier(
                    Identifier.fromNamespaceAndPath(Catalog.NS, "random_zombie_spawn_bonus"), range, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL));
            if (random.nextFloat() < factor * .05F) {
                var leaderBonus = Identifier.fromNamespaceAndPath(Catalog.NS, "leader_zombie_bonus");
                reinforcements.addPermanentModifier(new AttributeModifier(leaderBonus,
                        random.nextDouble() * .25 + .5, AttributeModifier.Operation.ADD_VALUE));
                getAttribute(Attributes.MAX_HEALTH).addPermanentModifier(new AttributeModifier(leaderBonus,
                        random.nextDouble() * 3 + 1, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL));
                doors(true);
            }
        }
        @Override protected void addAdditionalSaveData(ValueOutput output) { super.addAdditionalSaveData(output); output.putBoolean("CanBreakDoors", doors); }
        @Override protected void readAdditionalSaveData(ValueInput input) { super.readAdditionalSaveData(input); doors(input.getBooleanOr("CanBreakDoors", false)); }
        @Override protected int getBaseExperienceReward(ServerLevel level) {
            return super.getBaseExperienceReward(level) + (isBaby() ? (int)(xpReward * 2.5F) - xpReward : 0);
        }
        @Override public void handleEntityEvent(byte id) {
            if (id == 16) level().playLocalSound(getX() + .5, getY() + .5, getZ() + .5, SoundEvents.ZOMBIE_VILLAGER_CURE,
                    getSoundSource(), 1 + random.nextFloat(), random.nextFloat() * .7F + .3F, false);
            else super.handleEntityEvent(id);
        }
        @Override public boolean doHurtTarget(ServerLevel level, Entity target) {
            boolean hit = super.doHurtTarget(level, target);
            int difficulty = level.getDifficulty().getId();
            if (hit && getMainHandItem().isEmpty() && isOnFire() && random.nextFloat() < difficulty * .3F)
                target.igniteForSeconds(2 * difficulty);
            AbyssalMobs.pierce(this, target, (float)getAttribute(Attributes.ATTACK_DAMAGE).getBaseValue() * .25F);
            return hit;
        }
        @Override protected SoundEvent getAmbientSound() { return SoundEvents.ZOMBIE_AMBIENT; }
        @Override protected SoundEvent getHurtSound(DamageSource source) { return SoundEvents.ZOMBIE_HURT; }
        @Override protected SoundEvent getDeathSound() { return SoundEvents.ZOMBIE_DEATH; }
    }

    static final class Abyssal extends AntiUndead {
        Abyssal(EntityType<? extends Abyssal> type, Level world) { super(type, world); }
        @Override public boolean doHurtTarget(ServerLevel level, Entity target) {
            AbyssalMobs.pierce(this, target, (float)getAttribute(Attributes.ATTACK_DAMAGE).getBaseValue() * .125F);
            return super.doHurtTarget(level, target);
        }
        @Override protected SoundEvent getAmbientSound() { return AbyssalMobs.IDLE.get(); }
        @Override protected SoundEvent getHurtSound(DamageSource source) { return AbyssalMobs.HIT.get(); }
        @Override protected SoundEvent getDeathSound() { return AbyssalMobs.DEATH.get(); }
    }

    static final class Ghoul extends AntiUndead {
        Ghoul(EntityType<? extends Ghoul> type, Level world) { super(type, world); }
        static AttributeSupplier.Builder attributes() {
            return createMonsterAttributes().add(Attributes.MAX_HEALTH, 60).add(Attributes.FOLLOW_RANGE, 42)
                    .add(Attributes.MOVEMENT_SPEED, .23F).add(Attributes.KNOCKBACK_RESISTANCE, .3).add(Attributes.ATTACK_DAMAGE, 5);
        }
        @Override public boolean doHurtTarget(ServerLevel level, Entity target) {
            swing(InteractionHand.MAIN_HAND);
            swing(InteractionHand.OFF_HAND);
            boolean hit = super.doHurtTarget(level, target);
            AbyssalMobs.pierce(this, target, (float)getAttribute(Attributes.ATTACK_DAMAGE).getBaseValue() * .15F);
            return hit;
        }
        @Override protected SoundEvent getAmbientSound() { return AbyssalMobs.GHOUL_IDLE.get(); }
        @Override protected SoundEvent getHurtSound(DamageSource source) { return AbyssalMobs.GHOUL_HIT.get(); }
        @Override protected SoundEvent getDeathSound() { return AbyssalMobs.GHOUL_DEATH.get(); }
    }
}
