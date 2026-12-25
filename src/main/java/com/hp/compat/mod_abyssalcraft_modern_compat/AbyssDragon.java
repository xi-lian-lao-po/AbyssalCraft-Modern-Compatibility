package com.hp.compat.mod_abyssalcraft_modern_compat;

import java.util.*;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.*;
import net.minecraft.server.level.*;
import net.minecraft.sounds.*;
import net.minecraft.tags.*;
import net.minecraft.util.Mth;
import net.minecraft.world.*;
import net.minecraft.world.damagesource.*;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.ai.attributes.*;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.*;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.ModConfigSpec;
import net.neoforged.neoforge.entity.PartEntity;

abstract class AbyssDragon extends Monster {
    private static final EntityDataAccessor<Integer> LINK = SynchedEntityData.defineId(AbyssDragon.class, EntityDataSerializers.INT);
    static ModConfigSpec.BooleanValue disableSpectral;
    private static ModConfigSpec.DoubleValue bossHealth, minionHealth, bite;
    private final Segment[] parts;
    private final double[] yawHistory = new double[64], heights = new double[64];
    private int pointer = -1;
    private double tx, ty = 100, tz;
    private float turn;
    private Player prey;
    private AbyssDragon partner;
    private boolean initialized;
    final boolean boss;
    float previousFlap, flap;

    static void configure(ModConfigSpec.Builder cfg) {
        cfg.push("dragons");
        disableSpectral = cfg.define("no_spectral_dragons", false);
        bossHealth = cfg.defineInRange("asorahHealth", 400D, 1D, 1024D);
        minionHealth = cfg.defineInRange("spectralHealth", 30D, 1D, 1024D);
        bite = cfg.defineInRange("asorahAttack", 10D, 0D, 2048D);
        cfg.pop();
    }
    static AttributeSupplier.Builder attributes(boolean boss) {
        return createMonsterAttributes().add(Attributes.MAX_HEALTH, boss ? 400 : 30)
                .add(Attributes.KNOCKBACK_RESISTANCE, boss ? 1 : 0).add(Attributes.ATTACK_DAMAGE, boss ? 10 : 1);
    }
    AbyssDragon(EntityType<? extends AbyssDragon> type, Level level, boolean boss) {
        super(type, level);
        this.boss = boss;
        noPhysics = !boss;
        float size = boss ? 3 : 1;
        parts = new Segment[]{new Segment(this, 1.5F * size, 1.5F * size), new Segment(this, 2.5F * size, 1.5F * size),
                new Segment(this, size, size), new Segment(this, size, size), new Segment(this, size, size),
                new Segment(this, 2 * size, size), new Segment(this, 2 * size, size)};
        setId(ENTITY_COUNTER.getAndAdd(parts.length + 1) + 1);
    }
    @Override public SpawnGroupData finalizeSpawn(ServerLevelAccessor world, DifficultyInstance difficulty,
            EntitySpawnReason reason, SpawnGroupData group) {
        if (initialized) return group;
        initialized = true;
        var data = super.finalizeSpawn(world, difficulty, reason, group);
        getAttribute(Attributes.MAX_HEALTH).setBaseValue((boss ? bossHealth : minionHealth).get() * (AbyssalMobs.hardcore.get() ? 2 : 1));
        if (boss) getAttribute(Attributes.ATTACK_DAMAGE).setBaseValue(bite.get());
        setHealth(getMaxHealth());
        return data;
    }
    @Override protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(LINK, -1);
    }
    @Override protected void addAdditionalSaveData(ValueOutput output) {
        super.addAdditionalSaveData(output);
        output.putBoolean("AbyssalSpawnApplied", initialized);
        if (deathTime > 0) output.putInt("DeathTicks", deathTime);
    }
    @Override protected void readAdditionalSaveData(ValueInput input) {
        super.readAdditionalSaveData(input);
        initialized = input.getBooleanOr("AbyssalSpawnApplied", false);
        deathTime = input.getIntOr("DeathTicks", 0);
    }
    @Override public boolean isMultipartEntity() { return true; }
    @Override public PartEntity<?>[] getParts() { return parts; }
    @Override public void setId(int id) {
        super.setId(id);
        if (parts != null) for (int i = 0; i < parts.length; i++) parts[i].setId(id + 1 + i);
    }
    @Override public boolean isPickable() { return false; }
    @Override public boolean isPushable() { return false; }
    @Override protected SoundEvent getAmbientSound() { return SoundEvents.ENDER_DRAGON_AMBIENT; }
    @Override protected SoundEvent getHurtSound(DamageSource source) { return SoundEvents.ENDER_DRAGON_HURT; }
    @Override public boolean hurtServer(ServerLevel level, DamageSource source, float amount) {
        if (boss && source.is(DamageTypes.FELL_OUT_OF_WORLD) && getY() <= 0) discard();
        return false;
    }
    @Override public void kill(ServerLevel level) { super.hurtServer(level, damageSources().genericKill(), Float.MAX_VALUE); }
    private boolean hit(Segment part, ServerLevel level, DamageSource source, float amount) {
        if (!isAlive()) return false;
        if (part != parts[0]) amount = amount / (boss ? 4 : 2) + 1;
        if (boss && amount > 30) amount = 10 + level.getRandom().nextInt(10);
        float angle = getYRot() * Mth.DEG_TO_RAD;
        tx = getX() + Mth.sin(angle) * 5 + (random.nextFloat() - .5F) * 2;
        ty = getY() + random.nextFloat() * 3 + 1;
        tz = getZ() - Mth.cos(angle) * 5 + (random.nextFloat() - .5F) * 2;
        prey = null;
        if (source.getEntity() instanceof Player || source.is(DamageTypeTags.IS_EXPLOSION)) super.hurtServer(level, source, amount);
        return true;
    }
    private static final class Segment extends PartEntity<AbyssDragon> {
        private final EntityDimensions size;
        Segment(AbyssDragon owner, float width, float height) {
            super(owner);
            size = EntityDimensions.scalable(width, height);
            refreshDimensions();
        }
        @Override public EntityDimensions getDimensions(Pose pose) { return size; }
        @Override protected void defineSynchedData(SynchedEntityData.Builder builder) {}
        @Override protected void readAdditionalSaveData(ValueInput input) {}
        @Override protected void addAdditionalSaveData(ValueOutput output) {}
        @Override public boolean isPickable() { return getParent().isAlive(); }
        @Override public boolean hurtServer(ServerLevel level, DamageSource source, float amount) {
            return !isInvulnerableToBase(source) && getParent().hit(this, level, source, amount);
        }
        @Override public boolean is(Entity other) { return other == this || other == getParent(); }
        @Override public boolean shouldBeSaved() { return false; }
        void follow(double x, double y, double z) {
            setOldPosAndRot();
            setPos(getParent().getX() + x, getParent().getY() + y, getParent().getZ() + z);
        }
    }
    double yawAt(int offset, float partial) {
        if (pointer < 0) return getYRot();
        int index = (pointer - offset) & 63;
        double now = yawHistory[index];
        return now + Mth.wrapDegrees(yawHistory[(index - 1) & 63] - now) * (isAlive() ? 1 - partial : 1);
    }
    double heightAt(int offset, float partial) {
        if (pointer < 0) return getY();
        int index = (pointer - offset) & 63;
        return Mth.lerp(isAlive() ? partial : 0, heights[(index - 1) & 63], heights[index]);
    }
    Entity beamEnd() { return level().getEntity(entityData.get(LINK)); }
    private void updateLink(ServerLevel server) {
        if (partner != null) {
            if (partner.isRemoved() || partner.level() != server) {
                if (!boss && partner.isDeadOrDying()) hit(parts[0], server, damageSources().explosion(null, null), 100);
                partner = null;
                entityData.set(LINK, -1);
            } else if (tickCount % 10 == 0) {
                if (boss && getHealth() < getMaxHealth()) setHealth(getHealth() + 1);
                if (!boss && partner.getHealth() < partner.getMaxHealth()) {
                    if (getHealth() <= 1) super.hurtServer(server, damageSources().genericKill(), 1);
                    else setHealth(getHealth() - 1);
                }
            }
        }
        if (random.nextInt(10) != 0) return;
        double nearest = Double.MAX_VALUE;
        partner = null;
        for (var dragon : server.getEntitiesOfClass(AbyssDragon.class, getBoundingBox().inflate(32), e -> e.boss != boss)) {
            double distance = distanceToSqr(dragon);
            if (distance < nearest) { partner = dragon; nearest = distance; }
        }
        entityData.set(LINK, partner == null ? -1 : partner.getId());
    }
    @Override public void aiStep() {
        var velocity = getDeltaMovement();
        if (level().isClientSide() && Mth.cos(previousFlap * Mth.TWO_PI) <= -.3F && Mth.cos(flap * Mth.TWO_PI) >= -.3F)
            level().playLocalSound(getX(), getY(), getZ(), SoundEvents.ENDER_DRAGON_FLAP, getSoundSource(), 5, .8F + random.nextFloat() * .3F, false);
        previousFlap = flap;
        if (!isAlive()) {
            if (level().isClientSide() && SurfaceOres.ENTITY_PARTICLES.get()) burst(ParticleTypes.EXPLOSION);
            return;
        }
        if (level() instanceof ServerLevel server) updateLink(server);
        if (!isAlive()) return;
        flap += .2F / ((float)velocity.horizontalDistance() * 10 + 1) * (float)Math.pow(2, velocity.y);
        setYRot(Mth.wrapDegrees(getYRot()));
        if (pointer < 0) {
            Arrays.fill(yawHistory, getYRot());
            Arrays.fill(heights, getY());
        }
        pointer = (pointer + 1) & 63;
        yawHistory[pointer] = getYRot();
        heights[pointer] = getY();
        if (level().isClientSide()) {
            if (boss && SurfaceOres.ENTITY_PARTICLES.get())
                for (int i = 0; i < 2; i++) level().addParticle(Storage.CORAL_DUST.get(), getRandomX(.5), getRandomY() - .25,
                        getRandomZ(.5), (random.nextDouble() - .5) * 2, -random.nextDouble(), (random.nextDouble() - .5) * 2);
            var interp = getInterpolation();
            if (interp != null) interp.interpolate();
        } else if (!isNoAi()) fly(velocity);
        yBodyRot = getYRot();
        positionParts();
    }
    void burst(net.minecraft.core.particles.SimpleParticleType particle) {
        level().addParticle(particle, getX() + (random.nextFloat() - .5F) * 8, getY() + random.nextFloat() * 4,
                getZ() + (random.nextFloat() - .5F) * 8, 0, 0, 0);
    }
    private void fly(Vec3 velocity) {
        double x = tx - getX(), y = ty - getY(), z = tz - getZ();
        double distance = x*x + y*y + z*z;
        if (prey != null && prey.isAlive() && prey.level() == level()) {
            tx = prey.getX();
            tz = prey.getZ();
            ty = prey.getBoundingBox().minY + Math.min(10, .4F + Math.hypot(tx - getX(), tz - getZ()) / 80 - 1);
        } else {
            prey = null;
            tx += random.nextGaussian() * 2;
            tz += random.nextGaussian() * 2;
        }
        if (distance < 100 || distance > 22500 || horizontalCollision || verticalCollision) redirect();
        double rise = Mth.clamp(y / Math.max(1E-7, Math.hypot(x, z)), -.6F, .6F) * .1F;
        double change = Mth.clamp(Mth.wrapDegrees(180 - Math.toDegrees(Math.atan2(x, z)) - getYRot()), -50, 50);
        Vec3 aim = new Vec3(tx - getX(), ty - getY(), tz - getZ()).normalize();
        float angle = getYRot() * Mth.DEG_TO_RAD;
        Vec3 facing = new Vec3(Mth.sin(angle), velocity.y + rise, -Mth.cos(angle)).normalize();
        float alignment = Math.max(0, (float)(facing.dot(aim) + .5) / 1.5F);
        double speed = velocity.horizontalDistance() + 1, capped = Math.min(speed, 40);
        turn = (float)(turn * .8F + change * (.7F / capped / speed));
        setYRot(getYRot() + turn * .1F);
        float acceleration = (float)(2 / (capped + 1));
        setDeltaMovement(velocity.add(0, rise, 0));
        moveRelative(.06F * (alignment * acceleration + (1 - acceleration)), new Vec3(0, 0, -1));
        move(MoverType.SELF, getDeltaMovement());
        if (!boss) repelPortal();
        var motion = getDeltaMovement();
        float drag = .8F + .15F * (float)(motion.normalize().dot(facing) + 1) / (boss ? 2 : 2.5F);
        setDeltaMovement(motion.multiply(drag, .91F, drag));
    }
    private void redirect() {
        var players = level().players();
        if (random.nextInt(2) == 0 && !players.isEmpty()) {
            prey = players.get(random.nextInt(players.size()));
        } else {
            do {
                ty = 70 + random.nextFloat() * 50;
                tx = random.nextFloat() * 120 - 60;
                tz = random.nextFloat() * 120 - 60;
            } while (distanceToSqr(tx, ty, tz) <= 100);
            prey = null;
        }
    }
    private void repelPortal() {
        var box = getBoundingBox().deflate(.001);
        var low = BlockPos.containing(box.minX, box.minY, box.minZ);
        var high = BlockPos.containing(box.maxX, box.maxY, box.maxZ);
        if (!level().hasChunksAt(low, high)) return;
        for (var pos : BlockPos.betweenClosed(low, high)) {
            var state = level().getBlockState(pos);
            if (!state.is(BlockTags.PORTALS) && !(state.getBlock() instanceof Gateway)) continue;
            var velocity = getDeltaMovement();
            push(velocity.x > 0 ? -3 : 3, velocity.y > 0 ? -3 : 3, velocity.z > 0 ? -3 : 3);
        }
    }
    private void positionParts() {
        float slope = (float)(heightAt(5, 1) - heightAt(10, 1)) * 10 * Mth.DEG_TO_RAD;
        float flat = Mth.cos(slope), vertical = -Mth.sin(slope);
        float yaw = getYRot() * Mth.DEG_TO_RAD, sin = Mth.sin(yaw), cos = Mth.cos(yaw);
        float body = boss ? 1.5F : .1F, wing = boss ? 6.5F : 2.2F;
        parts[1].follow(sin * body, 0, -cos * body);
        parts[5].follow(cos * wing, boss ? 2 : 1, sin * wing);
        parts[6].follow(-cos * wing, boss ? 2 : 1, -sin * wing);
        if (level() instanceof ServerLevel server && hurtTime == 0 && tickCount > 1) contact(server);
        float heading = yaw - turn * .01F, length = boss ? 9.2F : 2.5F;
        double anchor = heightAt(5, 1);
        parts[0].follow(Mth.sin(heading) * length * flat, heightAt(0, 1) - anchor + vertical * length,
                -Mth.cos(heading) * length * flat);
        for (int i = 0; i < 3; i++) {
            int delay = 12 + i * 2;
            float bend = yaw + (float)Mth.wrapDegrees(yawAt(delay, 1) - yawAt(5, 1)) * Mth.DEG_TO_RAD;
            float back = (i + 1) * (boss ? 3 : 1.5F);
            parts[2+i].follow(-(sin * body + Mth.sin(bend) * back) * flat,
                    heightAt(delay, 1) - anchor - (back + body) * vertical + (boss ? 1.5 : 1),
                    (cos * body + Mth.cos(bend) * back) * flat);
        }
    }
    private void contact(ServerLevel server) {
        if (boss || AbyssalMobs.hardcore.get()) for (int i = 5; i <= 6; i++) {
            double xz = boss ? 5 : 1, y = boss ? 4 : .5;
            var box = parts[i].getBoundingBox().inflate(xz, y, xz).move(0, -y, 0);
            for (var entity : server.getEntitiesOfClass(LivingEntity.class, box, e -> e != this && e.isAlive() && !e.isSpectator())) {
                double dx = entity.getX() - parts[1].getX(), dz = entity.getZ() - parts[1].getZ();
                double dist = Math.hypot(dx, dz);
                if (dist < 1E-5) continue;
                double resistance = Mth.clamp(1 - entity.getAttributeValue(Attributes.KNOCKBACK_RESISTANCE), 0, 1);
                double force = Math.min(.65, 4 / dist) * resistance / dist;
                entity.push(dx * force, .2 * resistance, dz * force);
            }
        }
        var head = parts[0].getBoundingBox().inflate(boss ? 1.5 : .25);
        for (var target : server.getEntitiesOfClass(LivingEntity.class, head, e -> e != this && e.isAlive() && !e.isSpectator())) {
            float power = (float)getAttributeValue(Attributes.ATTACK_DAMAGE);
            if (boss) {
                target.hurtServer(server, damageSources().mobAttack(this), power);
                AbyssalMobs.pierce(this, target, power * .1F);
            } else {
                if (!Afflictions.CORAL.get().immune(target)) target.addEffect(new MobEffectInstance(Afflictions.CORAL, 200), this);
                if (target instanceof Player && AbyssalMobs.hardcore.get()) {
                    var type = server.registryAccess().lookupOrThrow(Registries.DAMAGE_TYPE).getOrThrow(AbyssalMobs.PIERCING);
                    target.hurtServer(server, new DamageSource(type, this), power);
                }
            }
        }
    }
    static final class Spectral extends AbyssDragon {
        Spectral(EntityType<? extends Spectral> type, Level level) { super(type, level, false); }
        @Override public int getMaxSpawnClusterSize() { return 1; }
    }

    static final class Asorah extends AbyssDragon {
        private final ServerBossEvent bar = new ServerBossEvent(getUUID(), getDisplayName(), BossEvent.BossBarColor.BLUE, BossEvent.BossBarOverlay.PROGRESS);
        Asorah(EntityType<? extends Asorah> type, Level level) {
            super(type, level, true);
            bar.setDarkenScreen(true);
        }
        @Override public Component getName() { return super.getName().copy().withStyle(ChatFormatting.AQUA); }
        @Override public boolean canBeAffected(MobEffectInstance effect) { return false; }
        @Override public void checkDespawn() {}
        @Override protected float getSoundVolume() { return 5; }
        @Override public void startSeenByPlayer(ServerPlayer player) { super.startSeenByPlayer(player); bar.addPlayer(player); }
        @Override public void stopSeenByPlayer(ServerPlayer player) { super.stopSeenByPlayer(player); bar.removePlayer(player); }
        @Override public void aiStep() {
            super.aiStep();
            if (level().isClientSide()) return;
            float ratio = getHealth() / getMaxHealth();
            bar.setProgress(Mth.clamp(ratio, 0, 1));
            if (ratio > .75F) bar.setColor(BossEvent.BossBarColor.BLUE);
            if (ratio < .75F && ratio > .5F) bar.setColor(BossEvent.BossBarColor.GREEN);
            if (ratio < .5F && ratio > .25F) bar.setColor(BossEvent.BossBarColor.YELLOW);
            if (ratio < .25F && ratio > 0) bar.setColor(BossEvent.BossBarColor.RED);
        }
        private int offset() { return (random.nextBoolean() ? 1 : -1) * random.nextInt(3); }
        private void scatter(String id) {
            level().addFreshEntity(new ItemEntity(level(), getX() + offset(), getY() + random.nextInt(3), getZ() + offset(),
                    new ItemStack(Materials.items.get(id).get())));
        }
        @Override protected void tickDeath() {
            ++deathTime;
            if (level().isClientSide() && deathTime >= 180 && deathTime <= 200 && SurfaceOres.ENTITY_PARTICLES.get())
                burst(ParticleTypes.EXPLOSION_EMITTER);
            if (level() instanceof ServerLevel world) {
                if (deathTime > 150 && deathTime <= 200 && deathTime % 5 == 0) {
                    for (int left = 500; left > 0;) {
                        int value = ExperienceOrb.getExperienceValue(left);
                        left -= value;
                        world.addFreshEntity(new ExperienceOrb(world, getX(), getY(), getZ(), value));
                        if (deathTime == 160 || deathTime == 180) {
                            scatter("cchunk");
                            scatter("cingot");
                            scatter("corflesh");
                        }
                    }
                }
                if (deathTime == 1) world.globalLevelEvent(1028, blockPosition(), 0);
                if (Sacthoth.dialogs.get() && (deathTime == 20 || deathTime == 80 || deathTime == 140)) {
                    var text = Component.literal("Oblivionaire: ").append(Component.translatable("message.asorah.death." + (1 + (deathTime - 20) / 60)));
                    for (var player : world.players()) player.sendSystemMessage(text);
                }
            }
            move(MoverType.SELF, new Vec3(0, .1F, 0));
            setYRot(getYRot() + 20);
            yBodyRot = getYRot();
            if (deathTime >= 200 && !level().isClientSide() && !isRemoved()) {
                level().addFreshEntity(new ItemEntity(level(), getX(), getY(), getZ(), new ItemStack(Materials.items.get("eoa").get())));
                remove(RemovalReason.KILLED);
            }
        }
    }
}
