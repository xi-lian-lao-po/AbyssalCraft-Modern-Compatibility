package com.hp.compat.mod_abyssalcraft_modern_compat;

import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.syncher.*;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.*;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.util.Mth;
import net.minecraft.world.*;
import net.minecraft.world.damagesource.*;
import net.minecraft.world.effect.*;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.ai.attributes.*;
import net.minecraft.world.entity.ai.goal.*;
import net.minecraft.world.entity.ai.goal.target.*;
import net.minecraft.world.entity.ai.navigation.*;
import net.minecraft.world.entity.ambient.AmbientCreature;
import net.minecraft.world.entity.animal.Animal;
import net.minecraft.world.entity.animal.fish.WaterAnimal;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.monster.skeleton.Skeleton;
import net.minecraft.world.entity.monster.spider.Spider;
import net.minecraft.world.entity.monster.zombie.Zombie;
import net.minecraft.world.entity.monster.zombie.ZombieVillager;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.*;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.neoforged.neoforge.common.ModConfigSpec;
import net.neoforged.neoforge.entity.PartEntity;
import net.neoforged.neoforge.event.EventHooks;

final class Shoggoth extends Monster {
    private static final EntityDataAccessor<Boolean> CHILD = SynchedEntityData.defineId(Shoggoth.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Boolean> CLIMB = SynchedEntityData.defineId(Shoggoth.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Integer> FORM = SynchedEntityData.defineId(Shoggoth.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> FOOD = SynchedEntityData.defineId(Shoggoth.class, EntityDataSerializers.INT);
    private static final AttributeModifier SPEED = new AttributeModifier(Identifier.fromNamespaceAndPath(Catalog.NS, "baby_speed_boost"),
            .3, AttributeModifier.Operation.ADD_MULTIPLIED_BASE);
    private static final List<String> LOOT = List.of("lessershoggoth", "lesser_abyssal_shoggoth", "lesser_dreaded_shoggoth",
            "lesser_omothol_shoggoth", "lesser_shadow_shoggoth");
    private record Family(boolean baby) implements SpawnGroupData {}
    static ModConfigSpec.IntValue cooldown, frequency;
    static ModConfigSpec.BooleanValue glowing, consume, spread, shields, protect, vulnerable;
    static ModConfigSpec.DoubleValue hardness, health, damage;
    int timer;
    boolean building, assisting;
    private boolean initialized;
    private MonolithGoal monolith;
    private final Segment[] segments = {new Segment(this, 1.6F, 1.2F), new Segment(this, 1.8F, 2.2F)};

    static void configure(ModConfigSpec.Builder cfg) {
        cfg.push("shoggoth");
        health = cfg.defineInRange("health", 100D, 1D, 1024D);
        damage = cfg.defineInRange("damage", 8D, 0D, 1024D);
        cooldown = cfg.defineInRange("monolithBuildingCooldown", 1500, 0, 2400);
        frequency = cfg.defineInRange("acidSpitFrequency", 120, 0, 300);
        consume = cfg.define("consumeItems", false);
        glowing = cfg.define("shoggothGlowingEyes", true);
        spread = cfg.define("shoggothOoze", true);
        shields = cfg.define("shieldsBlockAcid", true);
        protect = cfg.define("no_acid_breaking_blocks", false);
        vulnerable = cfg.define("no_projectile_damage_immunity", false);
        hardness = cfg.defineInRange("acidResistanceHardness", 3D, 2.1, 51D);
        cfg.pop();
    }
    Shoggoth(EntityType<? extends Shoggoth> type, Level world) {
        super(type, world);
        setId(ENTITY_COUNTER.getAndAdd(segments.length + 1) + 1);
    }
    static AttributeSupplier.Builder attributes() {
        return createMonsterAttributes().add(Attributes.KNOCKBACK_RESISTANCE, .2)
                .add(Attributes.MAX_HEALTH, 100).add(Attributes.ATTACK_DAMAGE, 8);
    }
    @Override public boolean isMultipartEntity() { return true; }
    @Override public PartEntity<?>[] getParts() { return segments; }
    @Override public void setId(int id) {
        super.setId(id);
        if (segments != null) for (int i = 0; i < segments.length; i++) segments[i].setId(id + i + 1);
    }
    static final class Segment extends PartEntity<Shoggoth> {
        private final EntityDimensions size;
        Segment(Shoggoth owner, float w, float h) {
            super(owner);
            size = EntityDimensions.scalable(w,h);
            refreshDimensions();
        }
        @Override public EntityDimensions getDimensions(Pose pose) { return size.scale(getParent().getScale()); }
        @Override protected void defineSynchedData(SynchedEntityData.Builder builder) {}
        @Override protected void readAdditionalSaveData(ValueInput input) {}
        @Override protected void addAdditionalSaveData(ValueOutput output) {}
        @Override public boolean isPickable() { return getParent().isAlive(); }
        @Override public boolean hurtServer(ServerLevel level, DamageSource source, float amount) {
            return !isInvulnerableToBase(source) && getParent().hurtServer(level, source, amount);
        }
        @Override public boolean is(Entity other) { return other == this || other == getParent(); }
        @Override public boolean shouldBeSaved() { return false; }
        void follow(double x, double y, double z) {
            setOldPosAndRot();
            setPos(x, y, z);
        }
    }
    @Override protected PathNavigation createNavigation(Level world) { return new WallClimberNavigation(this, world); }
    @Override public boolean onClimbable() { return entityData.get(CLIMB); }
    @Override public boolean isPushedByFluid() { return false; }
    @Override public boolean causeFallDamage(double dist, float factor, DamageSource source) { return false; }
    @Override public boolean canBeAffected(MobEffectInstance effect) {
        return effect.getEffect() != MobEffects.POISON && super.canBeAffected(effect);
    }
    @Override protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(CHILD, false);
        builder.define(CLIMB, false);
        builder.define(FORM, 0);
        builder.define(FOOD, 0);
    }
    int variant() { return entityData.get(FORM); }
    @Override protected void dropFromLootTable(ServerLevel level, DamageSource source, boolean playerKilled) {
        dropFromLootTable(level, source, playerKilled, ResourceKey.create(Registries.LOOT_TABLE,
                Identifier.fromNamespaceAndPath(Catalog.NS, "entities/" + LOOT.get(variant()))));
    }
    @Override public void onSyncedDataUpdated(EntityDataAccessor<?> key) {
        super.onSyncedDataUpdated(key);
        if (key.equals(CHILD)) {
            refreshDimensions();
            if (segments != null) for (var segment : segments) segment.refreshDimensions();
        }
    }
    @Override public boolean isBaby() { return entityData.get(CHILD); }
    private void updateSpeed() {
        if (level().isClientSide()) return;
        var speed = getAttribute(Attributes.MOVEMENT_SPEED);
        speed.removeModifier(SPEED.id());
        if (isBaby()) speed.addTransientModifier(SPEED);
    }
    @Override public void setBaby(boolean baby) {
        if (baby == isBaby()) return;
        entityData.set(CHILD, baby);
        updateSpeed();
        if (level().isClientSide()) return;
        // 成长按现有基础值成比例变化，读档时不再次套用配置。
        for (var key : List.of(Attributes.MAX_HEALTH, Attributes.ATTACK_DAMAGE)) {
            var attr = getAttribute(key);
            attr.setBaseValue(attr.getBaseValue() * (baby ? .5 : 2));
        }
        setHealth(getMaxHealth());
    }
    @Override public SpawnGroupData finalizeSpawn(ServerLevelAccessor world, DifficultyInstance difficulty, EntitySpawnReason reason,
            SpawnGroupData group) {
        if (initialized) return group;
        group = super.finalizeSpawn(world, difficulty, reason, group);
        initialized = true;
        int factor = AbyssalMobs.hardcore.get() ? 2 : 1;
        getAttribute(Attributes.MAX_HEALTH).setBaseValue(health.get() * factor);
        getAttribute(Attributes.ATTACK_DAMAGE).setBaseValue(damage.get() * factor);
        setHealth(getMaxHealth());
        entityData.set(FORM, Math.max(0, GatewayRoute.WORLDS.indexOf(level().dimension().identifier().toString())));
        if (group == null) group = new Family(Zombie.getSpawnAsBabyOdds(world.getRandom()));
        if (group instanceof Family family) setBaby(family.baby);
        return group;
    }
    @Override protected void addAdditionalSaveData(ValueOutput output) {
        super.addAdditionalSaveData(output);
        output.putBoolean("AbyssalSpawnApplied", initialized);
        output.putBoolean("IsBaby", isBaby());
        output.putInt("ShoggothType", variant());
        output.putInt("FoodLevel", entityData.get(FOOD));
        output.putInt("MonolithTimer", timer);
    }
    @Override protected void readAdditionalSaveData(ValueInput input) {
        super.readAdditionalSaveData(input);
        initialized = input.getBooleanOr("AbyssalSpawnApplied", false);
        entityData.set(CHILD, input.getBooleanOr("IsBaby", false));
        updateSpeed();
        entityData.set(FORM, Mth.clamp(input.getIntOr("ShoggothType", 0), 0, 4));
        entityData.set(FOOD, Math.max(0, input.getIntOr("FoodLevel", 0)));
        timer = Math.max(0, input.getIntOr("MonolithTimer", 0));
    }

    static boolean edible(LivingEntity victim) {
        return CompatMessages.listed("food",victim.getType()) || victim instanceof Animal || victim instanceof AmbientCreature || victim instanceof WaterAnimal
                || victim instanceof WarpedAnimal || victim instanceof Spider;
    }
    @Override protected void registerGoals() {
        goalSelector.addGoal(0, new FloatGoal(this));
        goalSelector.addGoal(2, new Hunt());
        goalSelector.addGoal(3, new FleeSunGoal(this, .35));
        goalSelector.addGoal(4, new MoveTowardsRestrictionGoal(this, .35));
        goalSelector.addGoal(5, new RandomStrollGoal(this, .35));
        goalSelector.addGoal(7, new RandomLookAroundGoal(this));
        for (Class<? extends LivingEntity> type : List.of(Player.class, DepthsGhoul.class, AbyssalZombie.class, Zombie.class,
                Skeleton.class, SkeletonGoliath.class, Golem.Dreadling.class, DreadSpawn.class,
                Dreadguard.class, OmotholGhoul.class, Remnant.class, Shoggoth.class, GatekeeperMinion.class))
            goalSelector.addGoal(7, new LookAtPlayerGoal(this, type, 8));
        goalSelector.addGoal(7, new LookAtPlayerGoal(this, WarpedAnimal.class, 8) {
            @Override public boolean canUse() {
                return super.canUse() && lookAt instanceof WarpedAnimal animal && animal.demon && animal.species == WarpedAnimal.Species.PIG;
            }
        });
        goalSelector.addGoal(8, monolith = new MonolithGoal(this));
        goalSelector.addGoal(9, new WorshipGoal(this));
        targetSelector.addGoal(1, new HurtByTargetGoal(this));
        targetSelector.addGoal(2, new NearestAttackableTargetGoal<>(this, LivingEntity.class, 20, true, false,
                (target, level) -> Shoggoth.edible(target)));
        targetSelector.addGoal(2, new NearestAttackableTargetGoal<>(this, Player.class, true));
        targetSelector.addGoal(2, new NearestAttackableTargetGoal<>(this, Zombie.class, 10, true, false,
                (e, level) -> !(e instanceof ZombieVillager)));
        targetSelector.addGoal(2, new NearestAttackableTargetGoal<>(this, Skeleton.class, true));
    }
    @Override public void remove(RemovalReason reason) {
        if (monolith != null && building) monolith.stop();
        super.remove(reason);
    }
    private final class Hunt extends MeleeAttackGoal {
        private int melee, ranged;
        Hunt() { super(Shoggoth.this, .35, true); }
        @Override protected void checkAndPerformAttack(LivingEntity target) {
            if (!(level() instanceof ServerLevel server)) return;
            double distance = mob.distanceToSqr(target);
            float reach = getBbWidth() * 1.5F;
            if (--melee <= 0) {
                melee = 20;
                if (distance <= reach * reach + target.getBbWidth()) {
                    swing(InteractionHand.MAIN_HAND);
                    doHurtTarget(server, target);
                } else if (getDeltaMovement().horizontalDistanceSqr() == 0 && EventHooks.canEntityGrief(server, Shoggoth.this))
                    AcidSpit.spray(Shoggoth.this, target.getY() >= getY());
            }
            if ((!isBaby() || AbyssalMobs.hardcore.get()) && frequency.get() > 0 && --ranged <= 0 && distanceToSqr(target) > 32) {
                ranged = frequency.get();
                AcidSpit.fire(Shoggoth.this, target, null);
            }
        }
    }
    @Override public boolean doHurtTarget(ServerLevel level, Entity target) {
        boolean hit = super.doHurtTarget(level, target);
        if (hit && target instanceof LivingEntity living) {
            Holder<MobEffect> effect = switch (variant()) {
                case 1 -> Afflictions.CORAL.get().immune(living) ? null : Afflictions.CORAL;
                case 2 -> Afflictions.DREAD.get().immune(living) ? null : Afflictions.DREAD;
                case 3 -> MobEffects.SLOWNESS;
                case 4 -> MobEffects.BLINDNESS;
                default -> null;
            };
            if (effect != null) living.addEffect(new MobEffectInstance(effect, 100), this);
        }
        AbyssalMobs.pierce(this, target, (float)getAttribute(Attributes.ATTACK_DAMAGE).getBaseValue() * (isBaby() ? .375F : .1875F));
        return hit;
    }
    @Override public boolean hurtServer(ServerLevel level, DamageSource source, float amount) {
        if (source.is(DamageTypeTags.IS_PROJECTILE) && !vulnerable.get()) {
            playSound(SoundEvents.SLIME_JUMP, getSoundVolume(), ((random.nextFloat() - random.nextFloat()) * .2F + 1) / .8F);
            return false;
        }
        if (source.is(DamageTypes.IN_WALL)) {
            if (level.getBlockState(blockPosition()).is(Vegetation.block("monolithstone"))
                    || !EventHooks.canEntityGrief(level, this)) return false;
            AcidSpit.spray(this, true);
        }
        if (source.is(DamageTypes.CACTUS)) return false;
        if (Afflictions.radiation(source)) return false;
        return super.hurtServer(level, source, amount);
    }
    @Override public boolean killedEntity(ServerLevel world, LivingEntity target, DamageSource source) {
        boolean result = super.killedEntity(world, target, source);
        if (edible(target)) eat(Mth.ceil(target.getBbHeight() * target.getBbWidth() * 4));
        return result;
    }
    private void eat(int amount) {
        entityData.set(FOOD, entityData.get(FOOD) + amount);
        playSound(AbyssalMobs.SHOG_CONSUME.get(), getSoundVolume(), getVoicePitch());
    }
    private void grow(ServerLevel world) {
        entityData.set(FOOD, entityData.get(FOOD) - 8);
        if (isBaby()) {
            setBaby(false);
            return;
        }
        var child = AbyssalMobs.SHOGGOTH.get().create(world, EntitySpawnReason.BREEDING);
        if (child == null) return;
        child.copyPosition(this);
        child.finalizeSpawn(world, world.getCurrentDifficultyAt(blockPosition()), EntitySpawnReason.BREEDING, null);
        child.setBaby(true);
        child.entityData.set(FORM, variant());
        if (!world.addFreshEntity(child)) return;
        playSound(AbyssalMobs.SHOG_BIRTH.get(), 1, (random.nextFloat() - random.nextFloat()) * .2F + 1);
        if (getTarget() != null && getTarget().isAlive() && random.nextInt(3) == 0) AcidSpit.fire(this, getTarget(), child);
    }
    private void ooze(BlockPos pos) {
        var world = level();
        if (!world.hasChunkAt(pos)) return;
        var state = world.getBlockState(pos);
        if (state.getBlock() instanceof ShoggothOoze) {
            int layers = state.getValue(ShoggothOoze.LAYERS);
            if (layers < 8 && tickCount % 10 == 0 && random.nextInt(5) == 0)
                world.setBlockAndUpdate(pos, state.setValue(ShoggothOoze.LAYERS, layers + 1));
        } else if (state.canBeReplaced() && state.getFluidState().isEmpty() && !state.hasBlockEntity()) {
            var layer = Vegetation.block("shoggothblock").defaultBlockState();
            if (layer.canSurvive(world, pos)) world.setBlockAndUpdate(pos, layer);
        }
    }
    @Override public void tick() {
        super.tick();
        if (!isAlive()) return;
        if (isInWater()) setDeltaMovement(getDeltaMovement().add(getLookAngle().scale(.005)));
        float angle = getYRot() * Mth.DEG_TO_RAD;
        double dx = -Mth.sin(angle) * .5 * getScale(), dz = Mth.cos(angle) * .5 * getScale();
        segments[0].follow(getX() + dx, getY() + 1.5 * getScale(), getZ() + dz);
        segments[1].follow(getX() - dx, getY(), getZ() - dz);
        if (!(level() instanceof ServerLevel world)) {
            if (variant() == 4 && SurfaceOres.ENTITY_PARTICLES.get()) {
                float light = getLightLevelDependentMagicValue();
                if (light > .1F) for (int i = 0; i < 2 * light; i++) level().addParticle(ParticleTypes.LARGE_SMOKE,
                        getRandomX(.5), getRandomY(), getRandomZ(.5), 0, 0, 0);
            }
            return;
        }
        entityData.set(CLIMB, horizontalCollision);
        if (!isBaby() && timer < Integer.MAX_VALUE) timer++;
        if (tickCount % 20 == 0 && entityData.get(FOOD) >= 8) grow(world);
        if (spread.get() && EventHooks.canEntityGrief(world, this)) {
            var origin = BlockPos.containing(getX() - .25, getY(), getZ() - .25);
            ooze(origin);
            if (!isBaby()) {
                ooze(origin.west());
                ooze(origin.north());
                ooze(origin.west().north());
            }
        }
        if (tickCount % 40 == 0 && consume.get())
            for (var item : world.getEntitiesOfClass(ItemEntity.class, getBoundingBox())) {
                if (!item.isAlive()) continue;
                var stack = item.getItem();
                if (stack.has(DataComponents.FOOD)) eat(stack.getCount());
                else playSound(SoundEvents.ITEM_BREAK.value(), getSoundVolume(), 1);
                item.discard();
            }
    }
    @Override public void handleEntityEvent(byte id) {
        if (id != 23) { super.handleEntityEvent(id); return; }
        var box = getBoundingBox();
        var look = getLookAngle();
        for (int x = (int)box.minX; x < box.maxX + 1; x++)
            for (int y = (int)box.minY; y < box.maxY + 1; y++)
                for (int z = (int)box.minZ; z < box.maxZ + 1; z++) {
                    double spread = (5 + random.nextDouble() * 2.5) * .0075;
                    double speed = .5 + random.nextDouble() * .5;
                    level().addParticle(ParticleTypes.ITEM_SLIME, x, y, z, (look.x + random.nextGaussian() * spread) * speed,
                            (look.y + random.nextGaussian() * spread) * speed, (look.z + random.nextGaussian() * spread) * speed);
                }
    }
    @Override protected SoundEvent getAmbientSound() { return AbyssalMobs.SHOG_IDLE.get(); }
    @Override protected SoundEvent getHurtSound(DamageSource source) { return AbyssalMobs.SHOG_HIT.get(); }
    @Override protected SoundEvent getDeathSound() { return AbyssalMobs.SHOG_DEATH.get(); }
    @Override protected void playStepSound(BlockPos pos, BlockState state) { playSound(AbyssalMobs.SHOG_STEP.get(), .15F, 1); }
}
