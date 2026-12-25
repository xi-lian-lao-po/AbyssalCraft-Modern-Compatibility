package com.hp.compat.mod_abyssalcraft_modern_compat;

import java.time.LocalDate;
import java.util.*;
import net.minecraft.ChatFormatting;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.*;
import net.minecraft.resources.Identifier;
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
import net.minecraft.world.entity.animal.FlyingAnimal;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.monster.*;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.hurtingprojectile.WitherSkull;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.*;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.ModConfigSpec;
import net.neoforged.neoforge.common.Tags;
import net.neoforged.neoforge.entity.PartEntity;

final class Jzahar extends Monster implements RangedAttackMob {
    private static final String[] KEYS = {"EarthquakeTime", "BlackHoleTime", "ImplosionTime", "ShoutTime", "CooldownTime"};
    private static final AttributeModifier HOLIDAY = new AttributeModifier(Identifier.fromNamespaceAndPath(Catalog.NS, "halloween_attack_boost"),
            10, AttributeModifier.Operation.ADD_VALUE);
    private static final Set<UUID> AUTHORS = Set.of(UUID.fromString("a5d8abca-0979-4bb0-825a-f1ccda0b350b"),
            UUID.fromString("08f3211c-d425-47fd-afd8-f0e7f94152c4"));
    private static final EntityDataAccessor<Integer> DEATH = SynchedEntityData.defineId(Jzahar.class, EntityDataSerializers.INT);
    private static ModConfigSpec.DoubleValue health, attack;
    private static ModConfigSpec.IntValue pace, healing;
    private static ModConfigSpec.BooleanValue noHoles, fourthWall;
    private final ServerBossEvent bar = new ServerBossEvent(getUUID(), getDisplayName(), BossEvent.BossBarColor.BLUE, BossEvent.BossBarOverlay.PROGRESS);
    private final int[] timers = new int[KEYS.length];
    private final Goal melee = new MeleeAttackGoal(this, .35, true);
    private final Goal ranged = new RangedAttackGoal(this, .4, 40, 20);
    private Goal active;
    private int invulnerability, speechDelay, windup;
    private boolean initialized;

    static void configure(ModConfigSpec.Builder config) {
        config.push("jzahar");
        health = config.defineInRange("health", 500.0, 1.0, 512.0);
        attack = config.defineInRange("attackDamage", 30.0, 0.0, 1024.0);
        pace = config.defineInRange("healingPace", 200, 20, 1200);
        healing = config.defineInRange("healingAmount", 1, 0, 100);
        noHoles = config.define("disableBlackHoles", false);
        fourthWall = config.comment("允许创造模式攻击触发切换生存、致命反击及二次攻击前清空头盔。").define("jzaharBreaksFourthWall", true);
        config.pop();
    }
    Jzahar(EntityType<? extends Jzahar> type, Level level) {
        super(type, level);
        bar.setDarkenScreen(true);
    }
    static AttributeSupplier.Builder attributes() {
        return createMonsterAttributes().add(Attributes.FOLLOW_RANGE, 32).add(Attributes.MAX_HEALTH, 500)
                .add(Attributes.ATTACK_DAMAGE, 30).add(Attributes.ARMOR, 10).add(Attributes.MOVEMENT_SPEED, .7);
    }
    @Override protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(DEATH, 0);
    }
    @Override protected void registerGoals() {
        goalSelector.addGoal(0, new FloatGoal(this));
        goalSelector.addGoal(3, new MoveTowardsRestrictionGoal(this, .35));
        goalSelector.addGoal(4, new RandomStrollGoal(this, .35));
        goalSelector.addGoal(5, new RandomLookAroundGoal(this));
        goalSelector.addGoal(5, new LookAtPlayerGoal(this, Player.class, 8));
        targetSelector.addGoal(1, new HurtByTargetGoal(this));
        targetSelector.addGoal(2, new NearestAttackableTargetGoal<>(this, Player.class, true));
    }
    @Override public SpawnGroupData finalizeSpawn(ServerLevelAccessor level, DifficultyInstance difficulty, EntitySpawnReason reason,
            SpawnGroupData group) {
        if (initialized) return group;
        var result = super.finalizeSpawn(level, difficulty, reason, group);
        initialized = true;
        int factor = AbyssalMobs.hardcore.get() ? 2 : 1;
        getAttribute(Attributes.MAX_HEALTH).setBaseValue(health.get() * factor);
        getAttribute(Attributes.ATTACK_DAMAGE).setBaseValue(attack.get() * factor);
        setHealth(getMaxHealth());
        var now = LocalDate.now();
        var strength = getAttribute(Attributes.ATTACK_DAMAGE);
        if (now.getMonthValue() == 10 && now.getDayOfMonth() == 31 && !strength.hasModifier(HOLIDAY.id()))
            strength.addPermanentModifier(HOLIDAY);
        return result;
    }
    @Override public Component getName() { return super.getName().copy().withStyle(ChatFormatting.BLUE); }
    @Override public void checkDespawn() {}
    @Override protected EntityDimensions getDefaultDimensions(Pose pose) {
        EntityDimensions dimensions = super.getDefaultDimensions(pose);
        return dimensions.withEyeHeight(dimensions.height() * .9F);
    }
    @Override public boolean canBeAffected(MobEffectInstance effect) { return false; }
    @Override public boolean causeFallDamage(double distance, float multiplier, DamageSource source) { return false; }
    @Override protected float getSoundVolume() { return 5; }
    @Override protected SoundEvent getAmbientSound() { return SoundEvents.BLAZE_AMBIENT; }
    @Override protected SoundEvent getHurtSound(DamageSource source) { return SoundEvents.ENDER_DRAGON_HURT; }
    @Override protected SoundEvent getDeathSound() { return SoundEvents.WITHER_DEATH; }
    @Override public void startSeenByPlayer(ServerPlayer player) {
        super.startSeenByPlayer(player);
        bar.addPlayer(player);
    }
    @Override public void stopSeenByPlayer(ServerPlayer player) {
        super.stopSeenByPlayer(player);
        bar.removePlayer(player);
    }
    @Override protected void customServerAiStep(ServerLevel level) {
        super.customServerAiStep(level);
        var enemy = getTarget();
        if (enemy != null && enemy.isAlive() && (tickCount + getId()) % 20 == 0
                && distanceToSqr(enemy) < getBbWidth() * getBbWidth() + enemy.getBbWidth() * enemy.getBbWidth() + 36)
            doHurtTarget(level, enemy);
        float ratio = getHealth() / getMaxHealth();
        bar.setName(getDisplayName());
        bar.setProgress(ratio);
        if (ratio > .75F) bar.setColor(BossEvent.BossBarColor.BLUE);
        else if (ratio < .75F && ratio > .5F) bar.setColor(BossEvent.BossBarColor.GREEN);
        else if (ratio < .5F && ratio > .25F) bar.setColor(BossEvent.BossBarColor.YELLOW);
        else if (ratio < .25F && ratio > 0) bar.setColor(BossEvent.BossBarColor.RED);
    }
    @Override public void performRangedAttack(LivingEntity enemy, float power) {
        level().levelEvent(1014, blockPosition(), 0);
        var start = position().add(0, 3, 0);
        var delta = enemy.position().add(0, enemy.getEyeHeight() * .35, 0).subtract(start);
        var skull = new WitherSkull(level(), this, delta);
        skull.setDangerous(random.nextFloat() < .001F);
        skull.setPos(start);
        level().addFreshEntity(skull);
    }
    @Override public boolean doHurtTarget(ServerLevel level, Entity victim) {
        swing(InteractionHand.MAIN_HAND);
        boolean success = super.doHurtTarget(level, victim);
        AbyssalMobs.pierce(this, victim, (float)getAttributeValue(Attributes.ATTACK_DAMAGE) * .075F);
        return success;
    }
    private void speak(Component message) {
        if (level() instanceof ServerLevel world) for (var p : world.players())
            p.sendSystemMessage(Component.literal("J'zahar: ").append(message));
    }
    @Override public boolean hurtServer(ServerLevel level, DamageSource source, float damage) {
        if (source.is(DamageTypes.GENERIC_KILL)) return super.hurtServer(level, source, damage);
        if (damage >= 20) damage = 5 + random.nextInt(5);
        if (source.is(DamageTypeTags.IS_FIRE) || source.is(DamageTypeTags.IS_EXPLOSION)
                || source.is(DamageTypes.MAGIC) || source.is(DamageTypes.INDIRECT_MAGIC) || Afflictions.radiation(source)) return false;
        if (source.is(DamageTypes.FELL_OUT_OF_WORLD) && getY() <= 0) {
            discard();
            return false;
        }
        // 旧版先取整再乘一百，满血和受伤后分别为百分之一与十分之一。
        if (source.getEntity() instanceof ServerPlayer p && p.isCreative() && fourthWall.get()
                && random.nextInt(getHealth() >= getMaxHealth() ? 100 : 10) == 0 && p.setGameMode(GameType.SURVIVAL)) {
            var holder = level.registryAccess().lookupOrThrow(Registries.DAMAGE_TYPE).getOrThrow(AbyssalMobs.PIERCING);
            var retaliation = new DamageSource(holder, this);
            p.hurtServer(level, retaliation, Integer.MAX_VALUE);
            if (p.isAlive()) {
                p.setItemSlot(EquipmentSlot.HEAD, ItemStack.EMPTY);
                p.hurtServer(level, retaliation, Integer.MAX_VALUE);
            }
            if (Sacthoth.dialogs.get()) speak(Component.literal("Whoops, I slipped!"));
        }
        if (invulnerability > 10) return false;
        if (damage > 0) invulnerability = 30;
        return super.hurtServer(level, source, damage);
    }
    private void banish(ServerLevel world) {
        for (Entity other : world.getEntities(this, getBoundingBox().inflate(64), e -> e instanceof LivingEntity && e.isAlive())) {
            if (other instanceof ServerPlayer p) {
                if (!p.isCreative() || speechDelay > 0 || distanceToSqr(p) > 25) continue;
                speechDelay = 1200;
                if (!Sacthoth.dialogs.get()) continue;
                if (AUTHORS.contains(p.getUUID())) p.sendSystemMessage(Component.literal("J'zahar: <insert generic text here>"));
                else if (fourthWall.get()) for (int i = 1; i <= 2; i++)
                    p.sendSystemMessage(Component.literal("J'zahar: ").append(Component.translatable("message.jzahar.creative." + i, p.getName())));
                continue;
            }
            String type;
            if (other instanceof Jzahar) type = "jzh";
            else if (other.getType() == EntityType.ENDER_DRAGON || other.getType() == EntityType.WITHER) type = "vanilla";
            else if (other instanceof AbyssDragon.Asorah || other instanceof Sacthoth || other instanceof Chagaroth) type = "ac";
            else if (!(other instanceof Player) && other.getType().builtInRegistryHolder().is(Tags.EntityTypes.BOSSES)) type = "other";
            else continue;
            if (SurfaceOres.ENTITY_PARTICLES.get()) world.sendParticles(ParticleTypes.EXPLOSION_EMITTER,
                    other.getX(), other.getY() + 2, other.getZ(), 1, 4, 2, 4, 0);
            other.discard();
            if (Sacthoth.dialogs.get()) speak(Component.translatable("message.jzahar.banish." + type));
            if (other instanceof Jzahar) {
                if (SurfaceOres.ENTITY_PARTICLES.get()) world.sendParticles(ParticleTypes.EXPLOSION_EMITTER,
                        getX(), getY() + 2, getZ(), 1, 4, 2, 4, 0);
                discard();
                if (random.nextBoolean()) {
                    var next = AbyssalMobs.JZAHAR.get().create(world, EntitySpawnReason.TRIGGERED);
                    if (next != null) {
                        next.snapTo(getX(), getY(), getZ(), getYRot(), getXRot());
                        next.finalizeSpawn(world, world.getCurrentDifficultyAt(blockPosition()), EntitySpawnReason.TRIGGERED, null);
                        world.addFreshEntity(next);
                    }
                }
                return;
            }
        }
    }
    @Override public void aiStep() {
        if (level() instanceof ServerLevel world && isAlive()) {
            if (healing.get() > 0 && tickCount % pace.get() == 0) heal(healing.get());
            if (speechDelay > 0) speechDelay--;
            if (invulnerability > 0) invulnerability--;
            var enemy = getTarget();
            if (enemy != null) {
                boolean flying = enemy instanceof FlyingAnimal || enemy instanceof Ghast || enemy instanceof Phantom;
                Goal chosen = distanceToSqr(enemy) > 28 || flying || enemy.getY() > getY() + 4 ? ranged : melee;
                if (active != chosen) {
                    if (active != null) goalSelector.removeGoal(active);
                    goalSelector.addGoal(2, chosen);
                    active = chosen;
                }
            }
            banish(world);
            if (isRemoved()) return;
            if (getDeltaMovement().y > .42) setDeltaMovement(getDeltaMovement().with(net.minecraft.core.Direction.Axis.Y, .42));
            for (int i = 0; i < timers.length; i++) if (timers[i] > -1) timers[i]--;
            if (timers[0] > 600) quake(world);
            if (timers[3] < 0 && random.nextInt(20) == 0 && enemy != null && distanceToSqr(enemy) <= 9216 && windup == 0 && timers[4] < 0) {
                playSound(AbyssalMobs.JZ_SHOUT.get(), 5, 1);
                speak(Component.literal("Uftoin..."));
                windup = 32;
                timers[4] = 100;
            }
            if (windup > 0 && --windup == 0) shout(world);
            if (timers[0] < 0 && random.nextInt(400) == 0 && enemy != null && enemy.onGround() && timers[4] < 0) {
                swing(InteractionHand.MAIN_HAND);
                timers[0] = 1000;
                playSound(AbyssalMobs.JZ_EARTHQUAKE.get(), 5, 1);
                speak(Component.literal("Shugnah throd!"));
                timers[4] = 100;
            }
            if (timers[2] < 0 && enemy != null && timers[4] < 0) cast(world, enemy, false);
            if (timers[1] < 0 && random.nextInt(800) == 0 && enemy != null && timers[4] < 0 && !noHoles.get()) cast(world, enemy, true);
        }
        super.aiStep();
    }
    private float skill(float base) {
        return base * (float)getAttributeValue(Attributes.ATTACK_DAMAGE) / 30F;
    }
    private void quake(ServerLevel world) {
        for (var e : world.getEntitiesOfClass(LivingEntity.class, getBoundingBox().inflate(64),
                e -> e.onGround() && GatekeeperForce.affected(e))) {
            double x = random.nextDouble() * .1 - .05, y = random.nextDouble() * .1 - .05, z = random.nextDouble() * .1 - .05;
            e.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, 20, 3));
            if (random.nextInt(5) == 0) e.addEffect(new MobEffectInstance(MobEffects.NAUSEA, 20, 3));
            e.setXRot(e.getXRot() + random.nextFloat() * 4 - 2);
            e.setYRot(e.getYRot() + random.nextFloat() * 4 - 2);
            if (random.nextInt(5) == 0) {
                y = .5 - e.getDeltaMovement().y;
                e.hurtServer(world, damageSources().hotFloor(), skill(1));
            }
            GatekeeperForce.impulse(e, new Vec3(x, y, z));
        }
    }
    private int offset(int min) { return (min + random.nextInt(10)) * (random.nextBoolean() ? 1 : -1); }
    private void cast(ServerLevel world, LivingEntity enemy, boolean hole) {
        swing(InteractionHand.MAIN_HAND);
        timers[hole ? 1 : 2] = hole ? 1600 : 1200;
        playSound((hole ? AbyssalMobs.JZ_BLACK_HOLE : AbyssalMobs.JZ_IMPLOSION).get(), 5, 1);
        speak(Component.literal(hole ? "Ph'nilgh'ri n'ghft!" : "Nilgh'ri mtli!"));
        GatekeeperForce force = hole ? AbyssalMobs.BLACK_HOLE.get().create(world, EntitySpawnReason.MOB_SUMMONED)
                : AbyssalMobs.IMPLOSION.get().create(world, EntitySpawnReason.MOB_SUMMONED);
        int min = hole ? 5 : 0;
        var point = enemy.blockPosition().offset(offset(min), 2, offset(min));
        world.levelEvent(3000, point, 0);
        if (force != null) force.launch(this, Vec3.atLowerCornerOf(point));
        timers[4] = 100;
    }
    private double spread() { return random.nextGaussian() * .075; }
    private void shout(ServerLevel world) {
        world.broadcastEntityEvent(this, (byte)23);
        timers[3] = 400;
        playSound(AbyssalMobs.JZ_BLAST.get(), 5, 1);
        speak(Component.literal("...mglagln!"));
        Vec3 look = getLookAngle();
        for (var e : world.getEntities(this, getBoundingBox().inflate(64).move(look.scale(32)), GatekeeperForce::affected)) {
            double velocity = 2 + random.nextDouble() * 8;
            // 旧版冲击的竖向分量取自视线的南北分量。
            GatekeeperForce.impulse(e, new Vec3(look.x + spread(), (look.z + spread()) * .25, look.z + spread()).scale(velocity));
            e.hurtServer(world, damageSources().flyIntoWall(), skill((float)velocity * 2));
        }
    }
    @Override public void handleEntityEvent(byte id) {
        if (id != 23) { super.handleEntityEvent(id); return; }
        if (!SurfaceOres.ENTITY_PARTICLES.get()) return;
        Vec3 look = getLookAngle(), origin = getEyePosition().add(look.scale(5));
        for (int i = 0; i < 1000; i++) {
            var motion = look.add(spread(), spread(), spread()).scale(2 + random.nextDouble() * 18);
            level().addParticle(ParticleTypes.POOF, origin.x + random.nextDouble() - .5, origin.y + random.nextDouble() - .5,
                    origin.z + random.nextDouble() - .5, motion.x, motion.y, motion.z);
        }
    }
    @Override public void die(DamageSource source) {
        bar.setProgress(0);
        super.die(source);
    }
    private void collapse(ServerLevel world) {
        GatekeeperForce.disturb(world, this, this, 9, false);
        for (var e : world.getEntities(this, getBoundingBox().inflate(3, 1, 3))) {
            if (e instanceof ServerPlayer p && p.isAlive()) {
                p.setHealth(1);
                for (var effect : List.of(MobEffects.BLINDNESS, MobEffects.NIGHT_VISION, MobEffects.NAUSEA, MobEffects.SLOWNESS,
                        MobEffects.MINING_FATIGUE, MobEffects.WEAKNESS, MobEffects.HUNGER, MobEffects.POISON))
                    p.addEffect(new MobEffectInstance(effect, 2400, 5));
                GatekeeperForce.transfer(p, world, false);
            } else if (!(e instanceof Player) && (e instanceof LivingEntity || e instanceof ItemEntity)) e.discard();
        }
        if (world.getNearestPlayer(this, 48) != null) {
            var drop = AbyssalMobs.ESSENCE.get().create(world, EntitySpawnReason.MOB_SUMMONED);
            if (drop != null) {
                drop.setItem(new ItemStack(Materials.items.get("gatekeeperessence").get()));
                drop.setPos(position());
                world.addFreshEntity(drop);
            }
        }
    }
    private void smoke() {
        if (!SurfaceOres.ENTITY_PARTICLES.get()) return;
        if (deathTime < 400) {
            level().addParticle(ParticleTypes.LARGE_SMOKE, getX(), getY() + 2.5, getZ(), 0, 0, 0);
            double x = getX() + (random.nextFloat() - .5) * 3, y = getY() + (random.nextFloat() - .5) * 2,
                    z = getZ() + (random.nextFloat() - .5) * 3;
            if (deathTime >= 100) level().addParticle(ParticleTypes.SMOKE, x, y, z, 0, 0, 0);
            if (deathTime >= 200) {
                level().addParticle(ParticleTypes.LARGE_SMOKE, x, y, z, 0, 0, 0);
                level().addParticle(ParticleTypes.LAVA, getX(), getY() + 2.5, getZ(), 0, 0, 0);
            }
        }
        level().addParticle(ParticleTypes.LARGE_SMOKE, getX(), getY() + 1.5, getZ(), 0, 0, 0);
        if (deathTime >= 790) level().addParticle(ParticleTypes.EXPLOSION_EMITTER, getX(), getY() + 1.5, getZ(), 0, 0, 0);
    }
    @Override protected void tickDeath() {
        setDeltaMovement(Vec3.ZERO);
        deathTime++;
        if (!(level() instanceof ServerLevel world)) {
            deathTime = Math.max(deathTime, entityData.get(DEATH));
            smoke();
            return;
        }
        if (deathTime % 20 == 0 || deathTime == 1) entityData.set(DEATH, deathTime);
        if (deathTime == 410) playSound(AbyssalMobs.JZ_CHARGE.get(), 1, 1);
        if (deathTime >= 790) playSound(SoundEvents.GENERIC_EXPLODE.value(), 4, (1 + (random.nextFloat() - random.nextFloat()) * .2F) * .7F);
        if (deathTime > 400 && deathTime < 800) {
            double speed = .05 + (deathTime - 401) * .0001;
            for (var e : world.getEntities(this, getBoundingBox().inflate(32), e -> !(e instanceof PartEntity<?>))) {
                var delta = position().subtract(e.position());
                GatekeeperForce.impulse(e, delta.normalize().scale(speed * (32 - delta.length()) / 32));
            }
        }
        if (deathTime > 750 && deathTime <= 800 && deathTime % 5 == 0) ExperienceOrb.award(world, position(), 500);
        if (deathTime == 790) collapse(world);
        if (Sacthoth.dialogs.get()) {
            if (deathTime <= 660 && deathTime % 80 == 20)
                speak(Component.translatable("message.jzahar.death." + (1 + deathTime / 80)));
            if (deathTime == 800) speak(Component.translatable("message.jzahar.death.10"));
        }
        if (deathTime >= 800) remove(RemovalReason.KILLED);
    }
    @Override protected void addAdditionalSaveData(ValueOutput output) {
        super.addAdditionalSaveData(output);
        for (int i = 0; i < KEYS.length; i++) output.putInt(KEYS[i], timers[i]);
        output.putInt("DeathTicks", deathTime);
        output.putInt("Windup", windup);
        output.putInt("SpeechDelay", speechDelay);
        output.putInt("Protection", invulnerability);
        output.putBoolean("Configured", initialized);
    }
    @Override protected void readAdditionalSaveData(ValueInput input) {
        super.readAdditionalSaveData(input);
        for (int i = 0; i < KEYS.length; i++) timers[i] = input.getIntOr(KEYS[i], 0);
        deathTime = input.getIntOr("DeathTicks", 0);
        entityData.set(DEATH, deathTime);
        windup = input.getIntOr("Windup", 0);
        speechDelay = input.getIntOr("SpeechDelay", 0);
        invulnerability = input.getIntOr("Protection", 0);
        initialized = input.getBooleanOr("Configured", false);
    }
}
