package com.hp.compat.mod_abyssalcraft_modern_compat;

import java.time.LocalDate;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.particles.*;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.*;
import net.minecraft.server.level.*;
import net.minecraft.sounds.*;
import net.minecraft.util.Mth;
import net.minecraft.world.*;
import net.minecraft.world.damagesource.*;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.ai.attributes.*;
import net.minecraft.world.entity.ai.goal.*;
import net.minecraft.world.entity.ai.goal.target.*;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.*;
import net.minecraft.world.level.material.PushReaction;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.ModConfigSpec;
import org.jspecify.annotations.Nullable;

final class Chagaroth extends Monster {
    private static final List<EntityDataAccessor<Integer>> TARGETS = List.of(
            SynchedEntityData.defineId(Chagaroth.class, EntityDataSerializers.INT),
            SynchedEntityData.defineId(Chagaroth.class, EntityDataSerializers.INT),
            SynchedEntityData.defineId(Chagaroth.class, EntityDataSerializers.INT));
    private static final EntityDataAccessor<Integer> TIMER = SynchedEntityData.defineId(Chagaroth.class, EntityDataSerializers.INT);
    private static ModConfigSpec.DoubleValue health, attack;
    private static ModConfigSpec.IntValue interval, amount;
    private final ServerBossEvent bar = new ServerBossEvent(getUUID(), getDisplayName(), BossEvent.BossBarColor.BLUE, BossEvent.BossBarOverlay.PROGRESS);
    private final int[] nextShot = new int[2];
    final float[] headYaw = new float[2], headPitch = new float[2];
    private boolean initialized;

    static void configure(ModConfigSpec.Builder config) {
        config.push("chagaroth");
        health = config.defineInRange("health", 1000.0, 1.0, 1000000.0);
        attack = config.defineInRange("attackDamage", 15.0, 0.0, 1024.0);
        interval = config.defineInRange("healingPace", 200, 20, 1200);
        amount = config.defineInRange("healingAmount", 1, 0, 100);
        config.pop();
    }

    Chagaroth(EntityType<? extends Chagaroth> type, Level level) {
        super(type, level);
        bar.setDarkenScreen(true);
    }
    static AttributeSupplier.Builder attributes() {
        return createMonsterAttributes().add(Attributes.KNOCKBACK_RESISTANCE, 1)
                .add(Attributes.MOVEMENT_SPEED, 0).add(Attributes.MAX_HEALTH, 1000)
                .add(Attributes.ATTACK_DAMAGE, 15).add(Attributes.ARMOR, 10);
    }

    @Override public double getAttributeValue(Holder<Attribute> attribute) {
        double value = super.getAttributeValue(attribute);
        if (attribute != Attributes.MAX_HEALTH || value < 1024) return value;
        // 只对本实体按原顺序计算超出原版上限的生命值，不改共享属性对象。
        var instance = getAttribute(attribute);
        double base = instance.getBaseValue();
        var mods = instance.getModifiers();
        for (var mod : mods) if (mod.operation() == AttributeModifier.Operation.ADD_VALUE) base += mod.amount();
        double max = base;
        for (var mod : mods) if (mod.operation() == AttributeModifier.Operation.ADD_MULTIPLIED_BASE) max += base * mod.amount();
        for (var mod : mods) if (mod.operation() == AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL) max *= 1 + mod.amount();
        return Math.max(value, max);
    }

    @Override protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        for (var head : TARGETS) builder.define(head, 0);
        builder.define(TIMER, 0);
    }
    @Override protected void registerGoals() {
        goalSelector.addGoal(2, new MeleeAttackGoal(this, 0, true) {
            @Override protected boolean canPerformAttack(LivingEntity target) {
                return isTimeToAttack()
                        && distanceToSqr(target) <= getBbWidth() * getBbWidth() * 2.25 + target.getBbWidth()
                        && mob.getSensing().hasLineOfSight(target);
            }
        });
        goalSelector.addGoal(3, new RandomLookAroundGoal(this));
        goalSelector.addGoal(3, new LookAtPlayerGoal(this, Player.class, 16));
        targetSelector.addGoal(1, new HurtByTargetGoal(this));
        targetSelector.addGoal(2, new NearestAttackableTargetGoal<>(this, LivingEntity.class, 0, true, false,
                (other, level) -> !Afflictions.listed(other, "dread_carriers")));
    }
    @Override public SpawnGroupData finalizeSpawn(ServerLevelAccessor level, DifficultyInstance difficulty, EntitySpawnReason reason,
            SpawnGroupData group) {
        if (initialized) return group;
        var result = super.finalizeSpawn(level, difficulty, reason, group);
        initialized = true;
        double factor = AbyssalMobs.hardcore.get() ? 2 : 1;
        getAttribute(Attributes.MAX_HEALTH).setBaseValue(health.get() * factor);
        setHealth(getMaxHealth());
        var strength = getAttribute(Attributes.ATTACK_DAMAGE);
        strength.setBaseValue(attack.get() * factor);
        var now = LocalDate.now();
        if (now.getMonthValue() == 10 && now.getDayOfMonth() == 31 && !strength.hasModifier(Sacthoth.HOLIDAY.id()))
            strength.addPermanentModifier(Sacthoth.HOLIDAY);
        return result;
    }
    @Override public boolean canBeAffected(MobEffectInstance effect) { return false; }
    @Override public void checkDespawn() {}
    @Override public boolean canBeCollidedWith(@Nullable Entity other) { return isAlive(); }
    @Override public PushReaction getPistonPushReaction() { return PushReaction.IGNORE; }
    @Override protected SoundEvent getAmbientSound() { return AbyssalMobs.GUARD_IDLE.get(); }
    @Override protected SoundEvent getHurtSound(DamageSource source) { return AbyssalMobs.GUARD_HIT.get(); }
    @Override protected SoundEvent getDeathSound() { return AbyssalMobs.GUARD_DEATH.get(); }
    @Override protected float getSoundVolume() { return 5; }
    @Override public void push(Entity other) {
        if (noPhysics || other.noPhysics || isPassengerOfSameVehicle(other)) return;
        double dx = other.getX() - getX(), dz = other.getZ() - getZ();
        double span = Math.max(Math.abs(dx), Math.abs(dz));
        if (span < .01) return;
        double scale = .2 / Math.max(Math.sqrt(span), span);
        double resistance = other instanceof LivingEntity living ? living.getAttributeValue(Attributes.KNOCKBACK_RESISTANCE) : 0;
        other.push(dx * scale * (1 - resistance), 0, dz * scale * (1 - resistance));
        push(dx * scale * .1, 0, dz * scale * .1);
    }

    @Override public boolean doHurtTarget(ServerLevel level, Entity target) {
        boolean hit = super.doHurtTarget(level, target);
        if (hit && target instanceof LivingEntity victim && !Afflictions.DREAD.get().immune(victim))
            victim.addEffect(new MobEffectInstance(Afflictions.DREAD, 100));
        AbyssalMobs.pierce(this, target, (float)getAttribute(Attributes.ATTACK_DAMAGE).getBaseValue() * .15F);
        return hit;
    }
    @Override public boolean hurtServer(ServerLevel level, DamageSource source, float amount) {
        if (source.is(DamageTypes.FELL_OUT_OF_WORLD) && getY() <= 0) {
            discard();
            return false;
        }
        if (amount > 30 && !source.is(DamageTypes.GENERIC_KILL)) amount = 10 + level.getRandom().nextInt(10);
        return super.hurtServer(level, source, amount);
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
    @Override protected void customServerAiStep(ServerLevel level) {
        super.customServerAiStep(level);
        float ratio = getHealth() / getMaxHealth();
        bar.setName(getDisplayName());
        bar.setProgress(ratio);
        if (ratio > .75F) bar.setColor(BossEvent.BossBarColor.BLUE);
        else if (ratio < .75F && ratio > .5F) bar.setColor(BossEvent.BossBarColor.GREEN);
        else if (ratio < .5F && ratio > .25F) bar.setColor(BossEvent.BossBarColor.YELLOW);
        else if (ratio < .25F && ratio > 0) bar.setColor(BossEvent.BossBarColor.RED);
        for (int i = 0; i < 2; i++) if (tickCount >= nextShot[i]) updateSide(i);
        entityData.set(TARGETS.get(0), getTarget() == null ? 0 : getTarget().getId());
    }
    private void updateSide(int side) {
        nextShot[side] = tickCount + 10 + random.nextInt(10);
        var key = TARGETS.get(side + 1);
        int id = entityData.get(key);
        if (id > 0) {
            if (level().getEntity(id) instanceof LivingEntity target && target.isAlive() && distanceToSqr(target) <= 48 * 48
                    && hasLineOfSight(target) && !(target instanceof Player player && player.getAbilities().invulnerable))
                nextShot[side] = tickCount + fire(side + 2, target);
            else entityData.set(key, 0);
            return;
        }
        var candidates = level().getEntitiesOfClass(LivingEntity.class, getBoundingBox().inflate(48),
                e -> !e.isSpectator() && !Afflictions.DREAD.get().immune(e));
        for (int attempt = 0; attempt < 10 && !candidates.isEmpty(); attempt++) {
            var entity = candidates.remove(random.nextInt(candidates.size()));
            if (entity == this || !entity.isAlive() || !hasLineOfSight(entity)) continue;
            if (!(entity instanceof Player player && player.getAbilities().invulnerable)) entityData.set(key, entity.getId());
            break;
        }
    }
    private Vec3 head(int index) {
        float angle = (yBodyRot + 180 * (index - 1)) * Mth.DEG_TO_RAD;
        return position().add(1.4 * Mth.cos(angle), .8 * getEyeHeight(), 1.4 * Mth.sin(angle));
    }
    private void aim(int side) {
        int id = entityData.get(TARGETS.get(side + 1));
        Entity target = id > 0 ? level().getEntity(id) : null;
        float yaw = yHeadRot, pitch = getXRot();
        if (target != null) {
            Vec3 delta = target.getEyePosition().subtract(head(side + 1));
            yaw = (float)Math.toDegrees(Math.atan2(delta.z, delta.x)) - 90;
            pitch = (float)-Math.toDegrees(Math.atan2(delta.y, delta.horizontalDistance()));
        }
        headYaw[side] = Mth.approachDegrees(headYaw[side], yaw, 10);
        headPitch[side] = Mth.approachDegrees(headPitch[side], pitch, 40);
    }

    private int fire(int head, LivingEntity victim) {
        Vec3 start = head(head);
        Vec3 delta = victim.position().add(0, .5, 0).subtract(start);
        shoot(start, delta, null);
        return switch (random.nextInt(5)) {
            case 0 -> {
                shoot(start, delta, null);
                yield 10;
            }
            case 1 -> {
                shoot(start, delta, AbyssalMobs.DREAD_SPAWN.get());
                yield 20;
            }
            case 2 -> {
                shoot(start, delta, AbyssalMobs.SPAWN.get());
                yield 20;
            }
            case 3 -> {
                shoot(start, delta, AbyssalMobs.FIST.get());
                yield 20;
            }
            default -> {
                level().levelEvent(1016, blockPosition(), 0);
                var charge = new DreadedCharge(this, delta.add(0, .5, 0));
                charge.setPos(start);
                level().addFreshEntity(charge);
                yield 100;
            }
        };
    }
    private void shoot(Vec3 start, Vec3 delta, EntityType<? extends Mob> passenger) {
        var slug = new DreadSlug(this, 15);
        slug.setPos(start);
        double rise = delta.horizontalDistance() * .2;
        if (passenger != null) rise += random.nextDouble() * 150;
        slug.shoot(delta.x, delta.y + rise, delta.z, passenger == null ? 1.75F : 1.3F, 1);
        if (passenger == null) slug.setDeltaMovement(slug.getDeltaMovement().add(delta.normalize().scale(.64)));
        if (!level().addFreshEntity(slug) || passenger == null || !(level() instanceof ServerLevel world)) return;
        Mob rider = passenger.create(world, null, slug.blockPosition(), EntitySpawnReason.MOB_SUMMONED, false, false);
        if (rider == null) return;
        rider.copyPosition(slug);
        if (world.addFreshEntity(rider)) rider.startRiding(slug);
    }

    @Override public void aiStep() {
        setSprinting(false);
        setDeltaMovement(0, Math.min(0, getDeltaMovement().y), 0);
        setOnGround(true);
        aim(0);
        aim(1);
        if (level() instanceof ServerLevel world && isAlive()) {
            if (amount.get() > 0 && tickCount % interval.get() == 0) heal(amount.get());
            if (tickCount % 40 == 0) DreadTaint.spread(world, blockPosition(), 3, 3);
            breathe(world);
            if (tickCount % 600 == 0) summon(world);
        }
        super.aiStep();
    }
    private void summon(ServerLevel world) {
        if (random.nextBoolean() && DreadSpawn.belowLimit(this, AbyssalMobs.DREAD_SPAWN.get(), 20))
            DreadSpawn.create(world, this, AbyssalMobs.DREAD_SPAWN.get(), 0);
        else if (DreadSpawn.belowLimit(this, AbyssalMobs.SPAWN.get(), 20))
            DreadSpawn.create(world, this, AbyssalMobs.SPAWN.get(), 0);
        if (tickCount % 1200 == 0) DreadSpawn.create(world, this, AbyssalMobs.FIST.get(), 0);
        if (tickCount % 2400 == 0) DreadSpawn.create(world, this, AbyssalMobs.GUARD.get(), 1);
        if (tickCount % 4800 == 0 && DreadSpawn.belowLimit(this, AbyssalMobs.GREATER.get(), 10))
            DreadSpawn.create(world, this, AbyssalMobs.GREATER.get(), 1);
    }
    boolean mouthOpen() { return entityData.get(TIMER) > 0; }
    private void breathe(ServerLevel world) {
        int timer = entityData.get(TIMER);
        if (timer <= -200 && getTarget() != null && distanceToSqr(getTarget()) <= 256) {
            entityData.set(TIMER, 149);
            return;
        }
        if (timer > 0) {
            world.broadcastEntityEvent(this, (byte)23);
            if (timer > 30 && tickCount % 5 == 0) {
                var mouth = BlockPos.containing(getX() + .5, getEyeY(), getZ() + .5);
                for (int i = 6; i >= 4; i--)
                    world.playSound(null, mouth, AbyssalMobs.GUARD_SPEW.get(), getSoundSource(),
                            .7F + random.nextFloat(), random.nextFloat() * (i * .1F) + .2F);
            }
            var target = BreathAttack.target(this, 8, 20, 8);
            if (target != null) {
                var type = world.registryAccess().lookupOrThrow(Registries.DAMAGE_TYPE).getOrThrow(Afflictions.DREAD_DAMAGE);
                var source = new DamageSource(type);
                for (var nearby : world.getEntitiesOfClass(LivingEntity.class, target.getBoundingBox().inflate(2), Entity::isAlive))
                    if (random.nextInt(3) == 0) infect(world, nearby, source);
                infect(world, target, source);
            }
        }
        if (timer > -200) entityData.set(TIMER, timer - 1);
    }
    private void infect(ServerLevel world, LivingEntity victim, DamageSource source) {
        float damage = (float)(getAttribute(Attributes.ATTACK_DAMAGE).getBaseValue() * Math.max(0, 7.5 - distanceTo(victim)) / 7.5);
        if (damage > 0 && victim.hurtServer(world, source, damage))
            victim.addEffect(new MobEffectInstance(Afflictions.DREAD, 200, 1));
    }
    @Override public void handleEntityEvent(byte id) {
        if (id != 23) { super.handleEntityEvent(id); return; }
        var look = getLookAngle();
        var origin = position().add(look.x * 1.5, getBbHeight() * .75, look.z * 1.5);
        var shard = new ItemParticleOption(ParticleTypes.ITEM, Materials.items.get("dreadshard").get());
        var fragment = new ItemParticleOption(ParticleTypes.ITEM, Materials.items.get("dreadfragment").get());
        for (int i = 0; i < 75; i++) {
            double spread = .0075 * (15 + random.nextDouble() * 5);
            double velocity = .5 + random.nextDouble();
            var motion = look.add(random.nextGaussian() * spread, random.nextGaussian() * .0075, random.nextGaussian() * spread).scale(velocity);
            particle(shard, origin, motion);
            particle(fragment, origin, motion);
        }
    }
    private void particle(ItemParticleOption item, Vec3 origin, Vec3 motion) {
        level().addParticle(item, origin.x + random.nextDouble() - .5, origin.y + random.nextDouble() - .5,
                origin.z + random.nextDouble() - .5, motion.x, motion.y, motion.z);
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
    @Override protected void tickDeath() {
        ++deathTime;
        if (!(level() instanceof ServerLevel world)) {
            if (deathTime <= 200 && SurfaceOres.ENTITY_PARTICLES.get()) {
                double x = getX() + (random.nextFloat() - .5) * 8;
                double y = getY() + random.nextFloat() * 4;
                double z = getZ() + (random.nextFloat() - .5) * 8;
                level().addParticle(ParticleTypes.FLAME, x, y, z, 0, 0, 0);
                level().addParticle(ParticleTypes.LAVA, x, y, z, 0, 0, 0);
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
                    scatter("dreadfragment", 4);
                    scatter("dreadchunk", 2);
                    scatter("dreadshard", 1);
                    scatter("dreadiumingot", 1);
                }
            }
        }
        if (Sacthoth.dialogs.get() && deathTime >= 20 && deathTime <= 200 && (deathTime - 20) % 60 == 0) {
            int line = 1 + (deathTime - 20) / 60;
            var text = Component.literal("Cha'garoth: ").append(Component.translatable("message.chagaroth.death." + line));
            for (var player : world.players()) player.sendSystemMessage(text);
        }
        if (deathTime >= 200) {
            world.addFreshEntity(new ItemEntity(world, getX(), getY(), getZ(), new ItemStack(Materials.items.get("dreadkey").get())));
            remove(RemovalReason.KILLED);
        }
    }
    @Override protected void addAdditionalSaveData(ValueOutput output) {
        super.addAdditionalSaveData(output);
        output.putBoolean("AbyssalSpawnApplied", initialized);
        output.putInt("BarfTimer", entityData.get(TIMER));
        output.putInt("DeathTicks", deathTime);
    }
    @Override protected void readAdditionalSaveData(ValueInput input) {
        super.readAdditionalSaveData(input);
        initialized = input.getBooleanOr("AbyssalSpawnApplied", false);
        entityData.set(TIMER, input.getIntOr("BarfTimer", 0));
        deathTime = input.getIntOr("DeathTicks", 0);
    }
}
