package com.hp.compat.mod_abyssalcraft_modern_compat;

import java.time.LocalDate;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.Identifier;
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
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.neoforged.neoforge.common.ModConfigSpec;

final class GatekeeperMinion extends Monster {
    private static final AttributeModifier HOLIDAY = new AttributeModifier(Identifier.fromNamespaceAndPath(Catalog.NS, "halloween_attack_boost"),
            5, AttributeModifier.Operation.ADD_VALUE);
    private static ModConfigSpec.DoubleValue health, damage;
    private boolean initialized;

    GatekeeperMinion(EntityType<? extends GatekeeperMinion> type, Level world) { super(type, world); }

    static void configure(ModConfigSpec.Builder config) {
        config.push("gatekeeperMinion");
        health = config.defineInRange("health", 250.0, 1.0, 512.0);
        damage = config.defineInRange("attackDamage", 18.0, 0.0, 1024.0);
        config.pop();
    }
    static AttributeSupplier.Builder attributes() {
        return createMonsterAttributes().add(Attributes.FOLLOW_RANGE, 64).add(Attributes.KNOCKBACK_RESISTANCE, 0.2)
                .add(Attributes.MAX_HEALTH, 250).add(Attributes.ATTACK_DAMAGE, 18);
    }
    @Override protected void registerGoals() {
        goalSelector.addGoal(0, new FloatGoal(this));
        goalSelector.addGoal(2, new MeleeAttackGoal(this, 0.35, false));
        goalSelector.addGoal(3, new MoveTowardsRestrictionGoal(this, 0.35));
        goalSelector.addGoal(4, new RandomStrollGoal(this, 0.35));
        goalSelector.addGoal(7, new RandomLookAroundGoal(this));
        goalSelector.addGoal(7, new LookAtPlayerGoal(this, Player.class, 8));
        goalSelector.addGoal(7, new LookAtPlayerGoal(this, GatekeeperMinion.class, 8));
        goalSelector.addGoal(7, new LookAtPlayerGoal(this, Remnant.class, 8));
        targetSelector.addGoal(1, new HurtByTargetGoal(this));
        targetSelector.addGoal(2, new NearestAttackableTargetGoal<>(this, Player.class, true));
    }

    @Override public SpawnGroupData finalizeSpawn(ServerLevelAccessor world, DifficultyInstance difficulty, EntitySpawnReason type,
            SpawnGroupData group) {
        if (initialized) return group;
        var result = super.finalizeSpawn(world, difficulty, type, group);
        initialized = true;
        double factor = AbyssalMobs.hardcore.get() ? 2 : 1;
        getAttribute(Attributes.MAX_HEALTH).setBaseValue(health.get()*factor);
        var attack = getAttribute(Attributes.ATTACK_DAMAGE);
        attack.setBaseValue(damage.get()*factor);
        setHealth(getMaxHealth());
        LocalDate date = LocalDate.now();
        if (date.getMonthValue() == 10 && date.getDayOfMonth() == 31) {
            if (getItemBySlot(EquipmentSlot.HEAD).isEmpty() && random.nextFloat() < 0.25F) {
                setItemSlot(EquipmentSlot.HEAD, new ItemStack(random.nextFloat() < 0.1F ? Blocks.JACK_O_LANTERN : Blocks.CARVED_PUMPKIN));
                setDropChance(EquipmentSlot.HEAD, 0);
            }
            if (!attack.hasModifier(HOLIDAY.id())) attack.addPermanentModifier(HOLIDAY);
        }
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

    @Override public boolean doHurtTarget(ServerLevel level, Entity target) {
        swing(InteractionHand.MAIN_HAND);
        swing(InteractionHand.OFF_HAND);
        boolean attacked = super.doHurtTarget(level, target);
        AbyssalMobs.pierce(this, target, (float)getAttributeValue(Attributes.ATTACK_DAMAGE) / 12F);
        return attacked;
    }

    @Override public boolean hurtServer(ServerLevel level, DamageSource source, float amount) {
        if (random.nextInt(10) == 0) {
            if (source.getEntity() instanceof LivingEntity attacker) {
                for (var ally : level.getEntitiesOfClass(Remnant.class, getBoundingBox().inflate(16)))
                    ally.angerAt(attacker);
            }
            playSound(AbyssalMobs.SCREAM.get(), 3, 1);
        }
        return super.hurtServer(level, source, amount);
    }

    @Override public boolean removeWhenFarAway(double distance) { return false; }
    @Override public boolean canBeAffected(MobEffectInstance effect) {
        return effect.getEffect() != MobEffects.POISON && super.canBeAffected(effect);
    }
    @Override protected SoundEvent getDeathSound() { return AbyssalMobs.SHADOW_DEATH.get(); }
    @Override protected void playStepSound(BlockPos pos, BlockState state) { playSound(SoundEvents.SPIDER_STEP, 0.15F, 1); }
    @Override protected EntityDimensions getDefaultDimensions(Pose pose) {
        EntityDimensions size = super.getDefaultDimensions(pose);
        return size.withEyeHeight(size.height() * 0.925F);
    }
}
