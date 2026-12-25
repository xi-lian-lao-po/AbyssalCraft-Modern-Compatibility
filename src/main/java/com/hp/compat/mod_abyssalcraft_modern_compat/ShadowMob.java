package com.hp.compat.mod_abyssalcraft_modern_compat;

import java.time.LocalDate;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.*;
import net.minecraft.world.*;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.*;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.ai.attributes.*;
import net.minecraft.world.entity.ai.goal.*;
import net.minecraft.world.entity.ai.goal.target.*;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.*;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.*;
import net.neoforged.neoforge.common.ModConfigSpec;

final class ShadowMob extends Monster {
    enum Form {
        CREATURE("Creature", 0.5F, 1, 20, 6),
        MONSTER("Monster", 0.6F, 1.8F, 50, 8),
        BEAST("Beast", 1, 2.8F, 100, 10);

        final String id, model, texture;
        final float width, height;
        final double health, attack;
        Form(String type, float width, float height, double health, double attack) {
            id = "shadow" + type.toLowerCase(java.util.Locale.ROOT);
            model = "ModelShadow" + type;
            texture = "textures/model/" + (type.equals("Beast") ? "elite/" : "") + id + ".png";
            this.width = width;
            this.height = height;
            this.health = health;
            this.attack = attack;
        }

        AttributeSupplier.Builder attributes() {
            return createMonsterAttributes().add(Attributes.KNOCKBACK_RESISTANCE, this == BEAST ? 0.3 : 0.2)
                    .add(Attributes.MAX_HEALTH, health).add(Attributes.ATTACK_DAMAGE, attack);
        }
    }

    private static ModConfigSpec.DoubleValue beastHealth, beastAttack;
    private final Form form;
    private boolean initialized;
    private int breath;

    ShadowMob(EntityType<? extends ShadowMob> type, Level world, Form form) {
        super(type, world);
        this.form = form;
    }
    static void configure(ModConfigSpec.Builder cfg) {
        cfg.push("shadowBeast");
        beastHealth = cfg.defineInRange("health", 100.0, 1.0, 512.0);
        beastAttack = cfg.defineInRange("attackDamage", 10.0, 0.0, 1024.0);
        cfg.pop();
    }

    @Override protected void registerGoals() {
        goalSelector.addGoal(0, new FloatGoal(this));
        goalSelector.addGoal(2, new MeleeAttackGoal(this, 0.35, true));
        goalSelector.addGoal(3, new MoveTowardsRestrictionGoal(this, 0.35));
        goalSelector.addGoal(4, new RandomStrollGoal(this, 0.35));
        goalSelector.addGoal(5, new FleeSunGoal(this, 0.35));
        goalSelector.addGoal(6, new RandomLookAroundGoal(this));
        goalSelector.addGoal(6, new LookAtPlayerGoal(this, Player.class, 8));
        targetSelector.addGoal(1, new HurtByTargetGoal(this));
        targetSelector.addGoal(2, new NearestAttackableTargetGoal<>(this, Player.class, true));
    }

    @Override public boolean canBeAffected(MobEffectInstance effect) {
        return effect.getEffect() != MobEffects.POISON && super.canBeAffected(effect);
    }
    @Override public float getVoicePitch() {
        if (form == Form.MONSTER) return super.getVoicePitch();
        return random.nextFloat() - random.nextFloat()*0.2F + (form == Form.BEAST ? 0.6F : 1.3F);
    }
    @Override protected SoundEvent getDeathSound() { return AbyssalMobs.SHADOW_DEATH.get(); }
    @Override protected SoundEvent getHurtSound(DamageSource source) { return AbyssalMobs.SHADOW_HIT.get(); }

    @Override public boolean doHurtTarget(ServerLevel level, Entity target) {
        float attack = (float)getAttributeValue(Attributes.ATTACK_DAMAGE);
        if (form != Form.BEAST) {
            AbyssalMobs.pierce(this, target, attack * (form == Form.CREATURE ? 0.125F : 0.09375F));
            return super.doHurtTarget(level, target);
        }
        swing(InteractionHand.MAIN_HAND);
        swing(InteractionHand.OFF_HAND);
        boolean hit = super.doHurtTarget(level, target);
        AbyssalMobs.pierce(this, target, attack*0.15F);
        return hit;
    }

    @Override public SpawnGroupData finalizeSpawn(ServerLevelAccessor world, DifficultyInstance difficulty, EntitySpawnReason reason,
            SpawnGroupData group) {
        if (initialized) return group;
        var data = super.finalizeSpawn(world, difficulty, reason, group);
        initialized = true;
        double multiplier = AbyssalMobs.hardcore.get() ? 2 : 1;
        if (form == Form.BEAST || multiplier > 1) {
            getAttribute(Attributes.MAX_HEALTH).setBaseValue((form == Form.BEAST ? beastHealth.get() : form.health)*multiplier);
            getAttribute(Attributes.ATTACK_DAMAGE).setBaseValue((form == Form.BEAST ? beastAttack.get() : form.attack)*multiplier);
            setHealth(getMaxHealth());
        }
        var date = LocalDate.now();
        if (getItemBySlot(EquipmentSlot.HEAD).isEmpty() && date.getMonthValue() == 10 && date.getDayOfMonth() == 31
                && random.nextFloat() < 0.25F) {
            setItemSlot(EquipmentSlot.HEAD, new ItemStack(random.nextFloat() < 0.1F ? Blocks.JACK_O_LANTERN : Blocks.CARVED_PUMPKIN));
            setDropChance(EquipmentSlot.HEAD, 0);
        }
        return data;
    }

    @Override public void aiStep() {
        if (level().isClientSide() && SurfaceOres.ENTITY_PARTICLES.get()) {
            float light = getLightLevelDependentMagicValue();
            if (light > 0.1F) for (int i = 0; i < 2*light; i++) {
                level().addParticle(ParticleTypes.LARGE_SMOKE, getX() + (random.nextDouble()-0.5)*getBbWidth(),
                        getY() + random.nextDouble()*getBbHeight(), getZ() + (random.nextDouble()-0.5)*getBbWidth(), 0, 0, 0);
            }
        }
        if (form == Form.BEAST && level() instanceof ServerLevel server) breathe(server);
        super.aiStep();
    }

    private void breathe(ServerLevel server) {
        if (getTarget() != null && distanceToSqr(getTarget()) <= 64 && breath <= -300) breath = 100;
        if (breath > 0) {
            setDeltaMovement(getDeltaMovement().multiply(0.05, 1, 0.05));
            server.broadcastEntityEvent(this, (byte)23);
            if (tickCount % 5 == 0)
                server.playSound(null, BlockPos.containing(getX()+0.5, getEyeY(), getZ()+0.5), SoundEvents.GHAST_SHOOT,
                        getSoundSource(), 0.5F+random.nextFloat(), random.nextFloat()*0.7F+0.3F);
            LivingEntity target = lookTarget();
            if (target != null) {
                var type = server.registryAccess().lookupOrThrow(Registries.DAMAGE_TYPE).getOrThrow(Afflictions.SHADOW);
                var source = new DamageSource(type);
                for (var nearby : server.getEntitiesOfClass(LivingEntity.class, target.getBoundingBox().inflate(2), LivingEntity::isAlive)) {
                    if (random.nextInt(3) == 0) scorch(server, nearby, source, 100);
                }
                scorch(server, target, source, 200);
            }
        }
        if (breath > Integer.MIN_VALUE) breath--;
    }

    private LivingEntity lookTarget() {
        double length = 4 + random.nextDouble()*8;
        var from = getEyePosition();
        var look = getLookAngle();
        var to = from.add(look.scale(length));
        var hit = level().clip(new ClipContext(from, to, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, this));
        var block = hit.getBlockPos();
        boolean miss = hit.getType() == HitResult.Type.MISS;
        var bounds = getBoundingBox().move(look.x * (miss ? length : Math.min(length, Math.abs(getX()-block.getX()))),
                look.y * (miss ? length : Math.min(length, Math.abs(getY()-block.getY()))),
                look.z * (miss ? length : Math.min(length, Math.abs(getZ()-block.getZ())))).inflate(4);
        LivingEntity selected = null;
        double nearest = 0;
        for (var candidate : level().getEntities(this, bounds)) {
            if (!(candidate instanceof LivingEntity living)) continue;
            var box = candidate.getBoundingBox().inflate(candidate.getPickRadius());
            var intersection = box.clip(from, to);
            if (box.contains(from)) {
                selected = living;
                nearest = 0;
            } else if (intersection.isPresent()) {
                double distance = from.distanceTo(intersection.get());
                if (nearest == 0 || distance < nearest) {
                    nearest = distance;
                    selected = living;
                }
            }
        }
        return selected;
    }

    private void scorch(ServerLevel server, LivingEntity target, DamageSource source, int duration) {
        // 距离衰减超过有效范围后不传入负伤害。基础攻击力为十时近身上限为四点五。
        float scale = AbyssalMobs.hardcore.get() ? 0.05F : 0.1F;
        float damage = (float)getAttributeValue(Attributes.ATTACK_DAMAGE) * scale * (4.5F - distanceTo(target));
        if (damage <= 0 || !target.hurtServer(server, source, damage)) return;
        target.addEffect(new MobEffectInstance(MobEffects.BLINDNESS, duration));
        target.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, duration, 1));
    }

    @Override public void handleEntityEvent(byte event) {
        if (event != 23 || form != Form.BEAST) { super.handleEntityEvent(event); return; }
        var look = getLookAngle();
        for (int i = 0; i < 15; i++) {
            double spread = (5 + random.nextDouble()*2.5)*0.007499999832361937;
            double velocity = 0.5 + random.nextDouble()*0.5;
            var delta = look.add(random.nextGaussian()*spread, random.nextGaussian()*spread, random.nextGaussian()*spread)
                    .scale(velocity);
            level().addParticle(ParticleTypes.LARGE_SMOKE, getX()+random.nextDouble()-0.5, getEyeY()+random.nextDouble()-0.5,
                    getZ()+random.nextDouble()-0.5, delta.x, delta.y, delta.z);
        }
    }

    @Override protected void addAdditionalSaveData(ValueOutput output) {
        super.addAdditionalSaveData(output);
        output.putBoolean("AbyssalSpawnApplied", initialized);
        if (form == Form.BEAST) output.putInt("BreathTimer", breath);
    }
    @Override protected void readAdditionalSaveData(ValueInput input) {
        super.readAdditionalSaveData(input);
        initialized = input.getBooleanOr("AbyssalSpawnApplied", false);
        if (form == Form.BEAST) breath = input.getIntOr("BreathTimer", 0);
    }
}
