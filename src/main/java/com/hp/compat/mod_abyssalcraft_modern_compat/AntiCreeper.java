package com.hp.compat.mod_abyssalcraft_modern_compat;

import java.util.EnumSet;
import net.minecraft.network.syncher.*;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.*;
import net.minecraft.util.Mth;
import net.minecraft.world.*;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.ai.goal.*;
import net.minecraft.world.entity.ai.goal.target.*;
import net.minecraft.world.entity.animal.feline.Ocelot;
import net.minecraft.world.entity.monster.Creeper;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.*;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;

final class AntiCreeper extends AntiBeast {
    private static final EntityDataAccessor<Boolean> SWELL = SynchedEntityData.defineId(AntiCreeper.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Boolean> CHARGED = SynchedEntityData.defineId(AntiCreeper.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Boolean> LIT = SynchedEntityData.defineId(AntiCreeper.class, EntityDataSerializers.BOOLEAN);
    private static final Item[] DISCS = {Items.MUSIC_DISC_13, Items.MUSIC_DISC_CAT, Items.MUSIC_DISC_BLOCKS, Items.MUSIC_DISC_CHIRP,
            Items.MUSIC_DISC_FAR, Items.MUSIC_DISC_MALL, Items.MUSIC_DISC_MELLOHI, Items.MUSIC_DISC_STAL, Items.MUSIC_DISC_STRAD,
            Items.MUSIC_DISC_WARD, Items.MUSIC_DISC_11, Items.MUSIC_DISC_WAIT};
    private int previous, ticks, fuse = 30, radius = 10;
    AntiCreeper(EntityType<? extends AntiCreeper> type, Level world) { super(type, world); }
    @Override protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(SWELL, false);
        builder.define(CHARGED, false);
        builder.define(LIT, false);
    }
    @Override protected void registerGoals() {
        goalSelector.addGoal(1, new FloatGoal(this));
        goalSelector.addGoal(2, new Goal() {
            private LivingEntity focus;
            { setFlags(EnumSet.of(Flag.MOVE)); }
            @Override public boolean canUse() {
                var target = getTarget();
                return !(target instanceof Creeper) && (entityData.get(SWELL) || target != null && distanceToSqr(target) < 9);
            }
            @Override public void start() { getNavigation().stop(); focus = getTarget(); }
            @Override public void stop() { focus = null; entityData.set(SWELL, false); }
            @Override public boolean requiresUpdateEveryTick() { return true; }
            @Override public void tick() {
                entityData.set(SWELL, focus != null && distanceToSqr(focus) <= 49 && getSensing().hasLineOfSight(focus));
            }
        });
        goalSelector.addGoal(3, new AvoidEntityGoal<>(this, Ocelot.class, 6, 1, 1.2));
        goalSelector.addGoal(4, new MeleeAttackGoal(this, 1, false));
        goalSelector.addGoal(5, new RandomStrollGoal(this, .8));
        goalSelector.addGoal(6, new LookAtPlayerGoal(this, Player.class, 8));
        goalSelector.addGoal(6, new RandomLookAroundGoal(this));
        targetSelector.addGoal(1, new NearestAttackableTargetGoal<>(this, Creeper.class, true));
        targetSelector.addGoal(2, new NearestAttackableTargetGoal<>(this, Player.class, true));
        targetSelector.addGoal(3, new HurtByTargetGoal(this));
    }
    @Override public boolean doHurtTarget(ServerLevel level, Entity target) { return true; }
    @Override protected void doPush(Entity other) {
        if (!Antimatter.collide(this, other, Creeper.class)) super.doPush(other);
    }
    @Override public void thunderHit(ServerLevel world, LightningBolt bolt) {
        super.thunderHit(world, bolt);
        entityData.set(CHARGED, true);
    }
    @Override public int getMaxFallDistance() { return getTarget() == null ? 3 : 3 + (int)(getHealth() - 1); }
    @Override public boolean causeFallDamage(double distance, float factor, DamageSource source) {
        boolean hurt = super.causeFallDamage(distance, factor, source);
        ticks = Math.min((int)(ticks + distance * 1.5F), Math.max(0, fuse - 5));
        return hurt;
    }
    @Override protected InteractionResult mobInteract(Player player, InteractionHand hand) {
        var stack = player.getItemInHand(hand);
        if (!stack.is(Items.FLINT_AND_STEEL)) return super.mobInteract(player, hand);
        level().playSound(player, getX(), getY(), getZ(), SoundEvents.FLINTANDSTEEL_USE, getSoundSource(), 1, .8F + random.nextFloat() * .4F);
        if (!level().isClientSide()) {
            entityData.set(LIT, true);
            stack.hurtAndBreak(1, player, hand.asEquipmentSlot());
        }
        return InteractionResult.SUCCESS;
    }
    @Override public void tick() {
        if (isAlive()) {
            previous = ticks;
            boolean growing = entityData.get(LIT) || entityData.get(SWELL);
            if (growing && ticks == 0) playSound(SoundEvents.CREEPER_PRIMED, 1, .5F);
            ticks = Mth.clamp(ticks + (growing ? 1 : -1), 0, fuse);
            if (ticks >= fuse && !level().isClientSide()) {
                level().explode(this, getX(), getY(), getZ(), radius * (entityData.get(CHARGED) ? 2F : 1F), Level.ExplosionInteraction.MOB);
                discard();
                return;
            }
        }
        super.tick();
    }
    float flash(float partial) { return Mth.lerp(partial, (float)previous, (float)ticks) / Math.max(1, fuse - 2); }
    @Override protected void dropCustomDeathLoot(ServerLevel level, DamageSource source, boolean player) {
        super.dropCustomDeathLoot(level, source, player);
        if (source.getEntity() instanceof AntiFighter.Archer) spawnAtLocation(level, DISCS[random.nextInt(DISCS.length)]);
    }
    @Override protected SoundEvent getHurtSound(DamageSource source) { return SoundEvents.CREEPER_HURT; }
    @Override protected SoundEvent getDeathSound() { return SoundEvents.CREEPER_DEATH; }
    @Override protected void addAdditionalSaveData(ValueOutput output) {
        super.addAdditionalSaveData(output);
        output.putBoolean("powered", entityData.get(CHARGED));
        output.putBoolean("ignited", entityData.get(LIT));
        output.putShort("Fuse", (short)fuse);
        output.putByte("ExplosionRadius", (byte)radius);
    }
    @Override protected void readAdditionalSaveData(ValueInput input) {
        super.readAdditionalSaveData(input);
        entityData.set(CHARGED, input.getBooleanOr("powered", false));
        entityData.set(LIT, input.getBooleanOr("ignited", false));
        fuse = Math.max(1, input.getShortOr("Fuse", (short)fuse));
        radius = Math.max(0, input.getByteOr("ExplosionRadius", (byte)radius));
    }
}
