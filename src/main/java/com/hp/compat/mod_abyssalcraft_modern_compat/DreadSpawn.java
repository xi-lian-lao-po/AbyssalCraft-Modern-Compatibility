package com.hp.compat.mod_abyssalcraft_modern_compat;

import net.minecraft.core.BlockPos;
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
import net.minecraft.world.entity.ai.navigation.*;
import net.minecraft.world.entity.animal.FlyingAnimal;
import net.minecraft.world.entity.monster.Ghast;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.monster.Phantom;
import net.minecraft.world.entity.monster.RangedAttackMob;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.*;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.neoforged.neoforge.common.ModConfigSpec;

final class DreadSpawn extends Monster implements RangedAttackMob {
    private static final EntityDataAccessor<Boolean> CLIMB = SynchedEntityData.defineId(DreadSpawn.class, EntityDataSerializers.BOOLEAN);
    enum Rank {
        SMALL(20, 6, .3), GREATER(100, 12, .4), BEAST(300, 18, .35);
        final double life, power, speed;
        ModConfigSpec.DoubleValue health, damage;
        Rank(double life, double power, double speed) {
            this.life = life;
            this.power = power;
            this.speed = speed;
        }

        AttributeSupplier.Builder attributes() {
            return createMonsterAttributes().add(Attributes.MAX_HEALTH, life).add(Attributes.ATTACK_DAMAGE, power)
                    .add(Attributes.KNOCKBACK_RESISTANCE, ordinal() * .2).add(Attributes.MOVEMENT_SPEED, speed);
        }
    }
    private Goal melee, ranged;
    private boolean initialized, shooting;

    DreadSpawn(EntityType<? extends DreadSpawn> type, Level level) { super(type, level); }
    private Rank rank() {
        return getType() == AbyssalMobs.BEAST.get() ? Rank.BEAST :
                getType() == AbyssalMobs.GREATER.get() ? Rank.GREATER : Rank.SMALL;
    }
    static void configure(ModConfigSpec.Builder config) {
        config.push("dreadSpawn");
        for (Rank rank : Rank.values()) {
            config.push(rank.name().toLowerCase(java.util.Locale.ROOT));
            rank.health = config.defineInRange("health", rank.life, 1.0, 512.0);
            rank.damage = config.defineInRange("attackDamage", rank.power, 0.0, 1024.0);
            config.pop();
        }
        config.pop();
    }
    @Override protected void registerGoals() {
        double speed = rank() == Rank.GREATER ? .4 : .35;
        melee = new MeleeAttackGoal(this, .35, true);
        if (rank() != Rank.SMALL) ranged = new RangedAttackGoal(this, .4, 20, rank() == Rank.BEAST ? 15 : 8);
        goalSelector.addGoal(2, melee);
        goalSelector.addGoal(3, new MoveTowardsRestrictionGoal(this, speed));
        goalSelector.addGoal(4, new RandomStrollGoal(this, speed));
        goalSelector.addGoal(5, new RandomLookAroundGoal(this));
        goalSelector.addGoal(5, new LookAtPlayerGoal(this, Player.class, 8));
        targetSelector.addGoal(1, new HurtByTargetGoal(this));
        targetSelector.addGoal(2, new NearestAttackableTargetGoal<>(this, Player.class, true));
    }

    @Override public SpawnGroupData finalizeSpawn(ServerLevelAccessor world, DifficultyInstance difficulty, EntitySpawnReason reason,
            SpawnGroupData group) {
        if (initialized) return group;
        var result = super.finalizeSpawn(world, difficulty, reason, group);
        initialized = true;
        double factor = AbyssalMobs.hardcore.get() ? 2 : 1;
        getAttribute(Attributes.MAX_HEALTH).setBaseValue(rank().health.get() * factor);
        getAttribute(Attributes.ATTACK_DAMAGE).setBaseValue(rank().damage.get() * factor);
        setHealth(getMaxHealth());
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
    @Override public boolean checkSpawnRules(LevelAccessor world, EntitySpawnReason reason) {
        return belowLimit(this, getType(), 4) && super.checkSpawnRules(world, reason);
    }
    static boolean belowLimit(Mob source, EntityType<?> type, int limit) {
        return source.level().getEntities(type, source.getBoundingBox().inflate(32), Entity::isAlive).size() < limit;
    }
    static boolean create(ServerLevel level, Mob source, EntityType<? extends Mob> type, double impulse) {
        var mob = type.create(level, null, source.blockPosition(), EntitySpawnReason.MOB_SUMMONED, false, false);
        if (mob == null) return false;
        mob.copyPosition(source);
        if (impulse != 0) mob.push(impulse, 0, 0);
        return level.addFreshEntity(mob);
    }

    @Override public void aiStep() {
        super.aiStep();
        if (!(level() instanceof ServerLevel world) || !isAlive()) return;
        LivingEntity target = getTarget();
        if (ranged != null && target != null) {
            boolean flying = target instanceof FlyingAnimal || target instanceof Ghast || target instanceof Phantom;
            boolean far = distanceToSqr(target) > 15 || flying || target.getY() > getY() + 4;
            if (far != shooting) {
                shooting = far;
                goalSelector.removeGoal(far ? melee : ranged);
                goalSelector.addGoal(2, far ? ranged : melee);
            }
        }
        Rank rank = rank();
        if (rank != Rank.BEAST) {
            boolean small = rank == Rank.SMALL;
            var others = world.getEntitiesOfClass(DreadSpawn.class, getBoundingBox().inflate(small ? 2 : 5),
                    e -> e != this && e.isAlive() && e.getType() == getType());
            EntityType<DreadSpawn> next = small ? AbyssalMobs.GREATER.get() : AbyssalMobs.BEAST.get();
            if (others.size() >= 4 && belowLimit(this, next, small ? 10 : 4) && create(world, this, next, 0)) {
                for (int i = 0; i < 4; i++) others.get(i).discard();
                discard();
                return;
            }
        }
        if (rank != Rank.SMALL && tickCount % (rank == Rank.GREATER ? 2000 : 400) == 0
                && belowLimit(this, AbyssalMobs.DREAD_SPAWN.get(), 20)) create(world, this, AbyssalMobs.DREAD_SPAWN.get(), 0);
        if (rank == Rank.BEAST && tickCount % 10000 == 0 && belowLimit(this, AbyssalMobs.GREATER.get(), 10))
            create(world, this, AbyssalMobs.GREATER.get(), 0);
    }
    @Override public void die(DamageSource source) {
        boolean split = !dead && rank() != Rank.SMALL;
        super.die(source);
        if (split && dead && level() instanceof ServerLevel world) {
            var next = rank() == Rank.BEAST ? AbyssalMobs.GREATER.get() : AbyssalMobs.DREAD_SPAWN.get();
            for (int i = 0; i < 2; i++) create(world, this, next, 0);
        }
    }
    @Override public boolean doHurtTarget(ServerLevel level, Entity target) {
        boolean hit = super.doHurtTarget(level, target);
        if (hit && target instanceof LivingEntity victim && !Afflictions.DREAD.get().immune(victim))
            victim.addEffect(new MobEffectInstance(Afflictions.DREAD, 100));
        AbyssalMobs.pierce(this, target, (float)getAttribute(Attributes.ATTACK_DAMAGE).getBaseValue() / (rank() == Rank.BEAST ? 12 : 8));
        return hit;
    }
    @Override public void performRangedAttack(LivingEntity target, float strength) {
        var slug = new DreadSlug(this, rank().power);
        double x = target.getX() - getX(), z = target.getZ() - getZ();
        slug.shoot(x, target.getEyeY() - 1.1 - slug.getY() + Math.sqrt(x * x + z * z) * .2, z, 1.6F, 12);
        playSound(SoundEvents.SKELETON_SHOOT, 1, 1 / (random.nextFloat() * .4F + .8F));
        level().addFreshEntity(slug);
    }
    @Override protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(CLIMB, false);
    }
    @Override public void tick() {
        super.tick();
        if (!level().isClientSide()) entityData.set(CLIMB, horizontalCollision);
    }
    @Override protected PathNavigation createNavigation(Level world) { return new WallClimberNavigation(this, world); }
    @Override public boolean onClimbable() { return entityData.get(CLIMB); }
    @Override public boolean causeFallDamage(double distance, float multiplier, DamageSource damage) { return false; }
    @Override public float getVoicePitch() { return rank() == Rank.SMALL ? super.getVoicePitch() : random.nextFloat() - random.nextFloat() * .2F + (rank() == Rank.BEAST ? .3F : .6F); }
    @Override protected SoundEvent getAmbientSound() { return AbyssalMobs.SPAWN_IDLE.get(); }
    @Override protected SoundEvent getHurtSound(DamageSource damage) { return AbyssalMobs.SPAWN_HIT.get(); }
    @Override protected SoundEvent getDeathSound() { return AbyssalMobs.SPAWN_DEATH.get(); }
    @Override protected void playStepSound(BlockPos pos, BlockState state) { playSound(SoundEvents.ZOMBIE_STEP, .15F, 1); }
}
