package com.hp.compat.mod_abyssalcraft_modern_compat;

import java.time.LocalDate;
import java.util.UUID;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.*;
import net.minecraft.server.level.*;
import net.minecraft.sounds.*;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.*;
import net.minecraft.world.damagesource.*;
import net.minecraft.world.effect.*;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.ai.attributes.*;
import net.minecraft.world.entity.ai.goal.*;
import net.minecraft.world.entity.ai.goal.target.*;
import net.minecraft.world.entity.ai.navigation.*;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.*;
import net.minecraft.world.phys.HitResult;
import net.minecraftforge.common.ForgeConfigSpec;
import net.minecraftforge.event.ForgeEventFactory;

final class Sacthoth extends Monster {
    private static final EntityDataAccessor<Boolean> CLIMB = SynchedEntityData.defineId(Sacthoth.class, EntityDataSerializers.BOOLEAN);
    private static final AttributeModifier HOLIDAY = new AttributeModifier(UUID.fromString("648d7064-6a60-4f59-8abe-c2c23a6dd7a9"),
            "Halloween attack boost", 8, AttributeModifier.Operation.ADDITION);
    private static ForgeConfigSpec.DoubleValue health, attack;
    private static ForgeConfigSpec.IntValue interval, amount;
    private static ForgeConfigSpec.BooleanValue dialogs;
    private final ServerBossEvent bar = new ServerBossEvent(getDisplayName(), BossEvent.BossBarColor.BLUE, BossEvent.BossBarOverlay.PROGRESS);
    private int breath;
    private boolean initialized;

    static void configure(ForgeConfigSpec.Builder config) {
        dialogs = config.define("showBossDialogs", true);
        config.push("sacthoth");
        health = config.defineInRange("health", 300.0, 1.0, 512.0);
        attack = config.defineInRange("attackDamage", 15.0, 0.0, 1024.0);
        interval = config.defineInRange("healingPace", 200, 20, 1200);
        amount = config.defineInRange("healingAmount", 1, 0, 100);
        config.pop();
    }

    Sacthoth(EntityType<? extends Sacthoth> type, Level level) {
        super(type, level);
        noCulling = true;
        bar.setDarkenScreen(true);
    }
    static AttributeSupplier.Builder attributes() {
        return createMonsterAttributes().add(Attributes.FOLLOW_RANGE, 160).add(Attributes.KNOCKBACK_RESISTANCE, .4)
                .add(Attributes.MOVEMENT_SPEED, .799).add(Attributes.MAX_HEALTH, 300).add(Attributes.ATTACK_DAMAGE, 15)
                .add(Attributes.ARMOR, 20);
    }
    @Override protected void registerGoals() {
        goalSelector.addGoal(2, new MeleeAttackGoal(this, .35, true));
        goalSelector.addGoal(3, new MoveTowardsRestrictionGoal(this, .35));
        goalSelector.addGoal(4, new RandomStrollGoal(this, .35));
        goalSelector.addGoal(5, new RandomLookAroundGoal(this));
        goalSelector.addGoal(5, new LookAtPlayerGoal(this, Player.class, 8));
        targetSelector.addGoal(1, new HurtByTargetGoal(this));
        targetSelector.addGoal(2, new NearestAttackableTargetGoal<>(this, Player.class, true));
    }
    @Override public SpawnGroupData finalizeSpawn(ServerLevelAccessor level, DifficultyInstance difficulty, MobSpawnType reason,
            SpawnGroupData group, CompoundTag tag) {
        if (initialized) return group;
        var result = super.finalizeSpawn(level, difficulty, reason, group, tag);
        initialized = true;
        double factor = AbyssalMobs.hardcore.get() ? 2 : 1;
        getAttribute(Attributes.MAX_HEALTH).setBaseValue(health.get() * factor);
        setHealth(getMaxHealth());
        var strength = getAttribute(Attributes.ATTACK_DAMAGE);
        strength.setBaseValue(attack.get() * factor);
        var now = LocalDate.now();
        if (now.getMonthValue() == 10 && now.getDayOfMonth() == 31 && !strength.hasModifier(HOLIDAY))
            strength.addPermanentModifier(HOLIDAY);
        if (level instanceof ServerLevel world && world.isDay()) world.setDayTime(14000);
        return result;
    }
    static void announce(ServerLevel world) {
        if (dialogs.get()) for (var player : world.players()) speak(player, "spawn.1");
    }
    private static void speak(Player player, String key) {
        player.displayClientMessage(Component.literal("Sacthoth: ").append(Component.translatable("message.sacthoth." + key)), false);
    }
    @Override public Component getName() { return super.getName().copy().withStyle(ChatFormatting.DARK_RED); }
    @Override public void startSeenByPlayer(ServerPlayer player) {
        super.startSeenByPlayer(player);
        bar.addPlayer(player);
    }
    @Override public void stopSeenByPlayer(ServerPlayer player) {
        super.stopSeenByPlayer(player);
        bar.removePlayer(player);
    }
    @Override protected void customServerAiStep() {
        super.customServerAiStep();
        float ratio = getHealth() / getMaxHealth();
        bar.setName(getDisplayName());
        bar.setProgress(ratio);
        if (ratio > .75F) bar.setColor(BossEvent.BossBarColor.BLUE);
        else if (ratio < .75F && ratio > .5F) bar.setColor(BossEvent.BossBarColor.GREEN);
        else if (ratio < .5F && ratio > .25F) bar.setColor(BossEvent.BossBarColor.YELLOW);
        else if (ratio < .25F && ratio > 0) bar.setColor(BossEvent.BossBarColor.RED);
    }
    @Override protected void defineSynchedData() {
        super.defineSynchedData();
        entityData.define(CLIMB, false);
    }
    @Override public void tick() {
        super.tick();
        if (!level().isClientSide) entityData.set(CLIMB, horizontalCollision);
    }
    @Override protected PathNavigation createNavigation(Level level) { return new WallClimberNavigation(this, level); }
    @Override public boolean onClimbable() { return entityData.get(CLIMB); }
    @Override public void checkDespawn() {}
    @Override public boolean canBreatheUnderwater() { return true; }
    @Override public boolean canBeAffected(MobEffectInstance effect) { return false; }
    @Override public boolean causeFallDamage(float distance, float multiplier, DamageSource source) { return false; }
    @Override public MobType getMobType() { return EnchantmentsAC.SHADOW; }
    @Override public float getVoicePitch() { return random.nextFloat() - random.nextFloat() * .2F + .6F; }
    @Override protected float getSoundVolume() { return 5; }
    @Override protected SoundEvent getAmbientSound() { return SoundEvents.BLAZE_AMBIENT; }
    @Override protected SoundEvent getHurtSound(DamageSource source) { return SoundEvents.BLAZE_HURT; }
    @Override protected SoundEvent getDeathSound() { return AbyssalMobs.BOSS_DEATH.get(); }

    @Override public boolean doHurtTarget(Entity target) {
        boolean hit = super.doHurtTarget(target);
        if (hit && target instanceof LivingEntity living) living.addEffect(new MobEffectInstance(MobEffects.CONFUSION, 60));
        AbyssalMobs.pierce(this, target, (float)getAttribute(Attributes.ATTACK_DAMAGE).getBaseValue() * .15F);
        return hit;
    }
    @Override public boolean hurt(DamageSource source, float damage) {
        if (source.is(DamageTypes.GENERIC_KILL)) return super.hurt(source, damage);
        if (damage > 30) damage = 10 + random.nextInt(10);
        if (source.is(DamageTypes.IN_WALL)) {
            shift(getX() + (random.nextDouble() - .5) * 64, getY() + random.nextInt(64) - 32, getZ() + (random.nextDouble() - .5) * 64);
            return false;
        }
        boolean blast = source.is(DamageTypeTags.IS_EXPLOSION);
        if (blast || source.is(DamageTypeTags.IS_PROJECTILE)) {
            if (dialogs.get() && source.getEntity() instanceof ServerPlayer player)
                speak(player, blast ? "damage.explosion" : "damage.projectile");
            return false;
        }
        if (source.is(DamageTypes.FELL_OUT_OF_WORLD) && getY() <= level().getMinBuildHeight()) {
            if (!level().isClientSide) discard();
            return false;
        }
        return super.hurt(source, damage);
    }
    private void shift(double x, double y, double z) {
        if (!(level() instanceof ServerLevel world)) return;
        var event = ForgeEventFactory.onEnderTeleport(this, x, y, z);
        var start = position();
        if (event.isCanceled() || !randomTeleport(event.getTargetX(), event.getTargetY(), event.getTargetZ(), false)) return;
        if (SurfaceOres.ENTITY_PARTICLES.get()) for (int i = 0; i < 128; i++) {
            var p = start.lerp(position(), i / 127.0);
            world.sendParticles(ParticleTypes.LARGE_SMOKE, p.x + (random.nextDouble() - .5) * getBbWidth() * 2,
                    p.y + random.nextDouble() * getBbHeight(), p.z + (random.nextDouble() - .5) * getBbWidth() * 2, 0,
                    random.nextFloat() - .5, random.nextFloat() - .5, random.nextFloat() - .5, .2);
        }
        world.playSound(null, start.x, start.y, start.z, SoundEvents.ENDERMAN_TELEPORT, getSoundSource(), 1, 1);
        playSound(SoundEvents.ENDERMAN_TELEPORT, 1, 1);
    }
    private LivingEntity gaze() {
        double range = 4 + random.nextDouble() * 8;
        var start = getEyePosition();
        var look = getLookAngle();
        var hit = pick(range, 1, false);
        var size = hit.getType() == HitResult.Type.BLOCK ? BlockPos.containing(hit.getLocation()) : null;
        double x = size == null ? range : Math.min(range, Math.abs(getX() - size.getX()));
        double y = size == null ? range : Math.min(range, Math.abs(getY() - size.getY()));
        double z = size == null ? range : Math.min(range, Math.abs(getZ() - size.getZ()));
        var area = getBoundingBox().move(look.multiply(x, y, z)).inflate(4);
        var end = start.add(look.scale(range));
        LivingEntity closest = null;
        double distance = 0;
        for (var other : level().getEntities(this, area)) {
            if (!(other instanceof LivingEntity target)) continue;
            var box = other.getBoundingBox().inflate(other.getPickRadius());
            var point = box.contains(start) ? start : box.clip(start, end).orElse(null);
            if (point == null) continue;
            double d = point.distanceToSqr(start);
            if (distance == 0 || d < distance) {
                closest = target;
                distance = d;
            }
        }
        return closest;
    }
    private void burn(LivingEntity target, int duration) {
        float damage = (float)(getAttribute(Attributes.ATTACK_DAMAGE).getBaseValue() * Math.max(0, 7.5 - distanceTo(target)) / 15);
        if (damage <= 0) return;
        var type = level().registryAccess().registryOrThrow(Registries.DAMAGE_TYPE).getHolderOrThrow(Afflictions.SHADOW);
        if (!target.hurt(new DamageSource(type), damage)) return;
        target.addEffect(new MobEffectInstance(MobEffects.BLINDNESS, duration));
        target.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, duration, 1));
    }
    private void combat(ServerLevel world) {
        if (amount.get() > 0 && tickCount % interval.get() == 0) heal(amount.get());
        for (var player : world.getEntitiesOfClass(Player.class, getBoundingBox().inflate(30)))
            if (player.isAlive() && !player.isCreative() && !player.isSpectator())
                player.addEffect(new MobEffectInstance(MobEffects.BLINDNESS, 40));
        var p = world.getNearestPlayer(this, 160);
        if (p != null && !p.isCreative() && distanceToSqr(p) >= 2500) {
            if (p.getX() - getX() > 50) shift(p.getX() + 30, p.getY(), p.getZ());
            if (p.getX() - getX() < -50) shift(p.getX() - 30, p.getY(), p.getZ());
            if (p.getZ() - getZ() > 50) shift(p.getX(), p.getY(), p.getZ() - 30);
            if (p.getZ() - getZ() < -50) shift(p.getX(), p.getY(), p.getZ() + 30);
            if (Math.abs(p.getY() - getY()) > 50) shift(p.getX(), p.getY(), p.getZ());
        }
        if (getTarget() != null && distanceToSqr(getTarget()) <= 64 && breath <= -300) breath = 100;
        if (breath-- <= 0) return;
        setDeltaMovement(getDeltaMovement().multiply(.05, 1, .05));
        world.broadcastEntityEvent(this, (byte)23);
        if (tickCount % 5 == 0) world.playSound(null, BlockPos.containing(getX() + .5, getEyeY(), getZ() + .5),
                SoundEvents.GHAST_SHOOT, getSoundSource(), .5F + random.nextFloat(), random.nextFloat() * .7F + .3F);
        var target = gaze();
        if (target == null) return;
        for (var nearby : world.getEntitiesOfClass(LivingEntity.class, target.getBoundingBox().inflate(2), Entity::isAlive))
            if (random.nextInt(3) == 0) burn(nearby, 100);
        burn(target, 200);
    }
    @Override public void aiStep() {
        if (isAlive() && level() instanceof ServerLevel world) combat(world);
        if (level().isClientSide && SurfaceOres.ENTITY_PARTICLES.get()) {
            float light = getLightLevelDependentMagicValue();
            for (int i = 0; light > .1F && i < 2 * light; i++)
                level().addParticle(ParticleTypes.LARGE_SMOKE, getRandomX(.5), getRandomY(), getRandomZ(.5), 0, 0, 0);
        }
        super.aiStep();
    }
    @Override public void handleEntityEvent(byte id) {
        if (id != 23) { super.handleEntityEvent(id); return; }
        if (!SurfaceOres.ENTITY_PARTICLES.get()) return;
        var look = getLookAngle();
        for (int i = 0; i < 45; i++) {
            double spread = (5 + random.nextDouble() * 2.5) * .0075;
            double speed = .5 + random.nextDouble() * .5;
            var v = look.add(random.nextGaussian() * spread, random.nextGaussian() * spread, random.nextGaussian() * spread).scale(speed);
            level().addParticle(ParticleTypes.LARGE_SMOKE, getX() + random.nextDouble() - .5,
                    getEyeY() + random.nextDouble() - .5, getZ() + random.nextDouble() - .5, v.x, v.y, v.z);
        }
    }
    @Override public void die(DamageSource source) {
        super.die(source);
        bar.setProgress(getHealth() / getMaxHealth());
    }
    @Override protected void pushEntities() { if (deathTime == 0) super.pushEntities(); }
    private int offset() { return (random.nextBoolean() ? 1 : -1) * random.nextInt(3); }
    private void scatter(String id, int count) {
        level().addFreshEntity(new ItemEntity(level(), getX() + offset(), getY() + random.nextInt(3), getZ() + offset(),
                new ItemStack(Materials.items.get(id).get(), count)));
    }
    private void summon(ShadowMob.Form form) {
        var minion = AbyssalMobs.SHADOWS.get(form).get().create(level());
        if (minion == null) return;
        minion.copyPosition(this);
        level().addFreshEntity(minion);
    }
    @Override protected void tickDeath() {
        ++deathTime;
        if (!(level() instanceof ServerLevel world)) {
            if (deathTime <= 200 && SurfaceOres.ENTITY_PARTICLES.get()) {
                double x = getX() + (random.nextFloat() - .5) * 8;
                double y = getY() + random.nextFloat() * 4;
                double z = getZ() + (random.nextFloat() - .5) * 8;
                level().addParticle(ParticleTypes.SMOKE, x, y, z, 0, 0, 0);
                level().addParticle(ParticleTypes.LARGE_SMOKE, x, y, z, 0, 0, 0);
                level().addParticle(ParticleTypes.POOF, x, y, z, 0, 0, 0);
                if (deathTime >= 190) level().addParticle(ParticleTypes.EXPLOSION_EMITTER, x, y, z, 0, 0, 0);
            }
            return;
        }
        if (deathTime > 150 && deathTime <= 200 && deathTime % 5 == 0) {
            // 原掉落位于经验球拆分循环内，只有第 160 和 180 刻能进入这段分支。
            for (int left = 500; left > 0;) {
                int value = ExperienceOrb.getExperienceValue(left);
                left -= value;
                world.addFreshEntity(new ExperienceOrb(world, getX(), getY(), getZ(), value));
                if (deathTime == 160 || deathTime == 180) {
                    scatter("shadowfragment", 4);
                    scatter("shadowshard", 2);
                    scatter("shadowgem", 1);
                    scatter("oblivionshard", 1);
                }
            }
        }
        if (deathTime >= 100 && deathTime <= 110) summon(ShadowMob.Form.CREATURE);
        if (deathTime >= 160 && deathTime <= 165) summon(ShadowMob.Form.MONSTER);
        if (deathTime >= 200) {
            summon(ShadowMob.Form.BEAST);
            world.addFreshEntity(new ItemEntity(world, getX(), getY(), getZ(), new ItemStack(Materials.items.get("soulreaper").get())));
            remove(RemovalReason.KILLED);
        }
    }
    @Override public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        tag.putBoolean("AbyssalSpawnApplied", initialized);
        tag.putInt("BreathTimer", breath);
        tag.putInt("DeathTicks", deathTime);
    }
    @Override public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        initialized = tag.getBoolean("AbyssalSpawnApplied");
        breath = tag.getInt("BreathTimer");
        if (tag.contains("DeathTicks")) deathTime = tag.getInt("DeathTicks");
    }
}
