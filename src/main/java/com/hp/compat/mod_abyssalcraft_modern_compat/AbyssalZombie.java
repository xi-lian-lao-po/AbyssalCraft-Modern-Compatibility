package com.hp.compat.mod_abyssalcraft_modern_compat;

import java.time.LocalDate;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.*;
import net.minecraft.sounds.*;
import net.minecraft.world.*;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.ai.attributes.*;
import net.minecraft.world.entity.ai.goal.*;
import net.minecraft.world.entity.ai.goal.target.*;
import net.minecraft.world.entity.monster.*;
import net.minecraft.world.entity.npc.Villager;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.*;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraft.world.level.*;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;

final class AbyssalZombie extends Monster {
    private static final EntityDataAccessor<Boolean> CHILD = SynchedEntityData.defineId(AbyssalZombie.class, EntityDataSerializers.BOOLEAN);
    private static final AttributeModifier SPEED = new AttributeModifier(UUID.fromString("b9766b59-9566-4402-bc1f-2ee2a276d836"),
            "Baby speed boost", 0.5, AttributeModifier.Operation.MULTIPLY_BASE);
    private static final AttributeModifier HOLIDAY = new AttributeModifier(UUID.fromString("648d7064-6a60-4f59-8abe-c2c23a6dd7a9"),
            "Halloween attack boost", 3.0, AttributeModifier.Operation.ADDITION);
    private record Group(boolean baby) implements SpawnGroupData {}
    private boolean initialized;

    AbyssalZombie(EntityType<? extends AbyssalZombie> type, Level level) { super(type, level); }

    static AttributeSupplier.Builder attributes() {
        return createMonsterAttributes().add(Attributes.FOLLOW_RANGE, 42).add(Attributes.MOVEMENT_SPEED, 0.23)
                .add(Attributes.MAX_HEALTH, 25).add(Attributes.ATTACK_DAMAGE, 6);
    }

    @Override protected void registerGoals() {
        goalSelector.addGoal(0, new FloatGoal(this));
        goalSelector.addGoal(2, new MeleeAttackGoal(this, 1, true));
        goalSelector.addGoal(4, new FleeSunGoal(this, 1));
        goalSelector.addGoal(5, new MoveTowardsRestrictionGoal(this, 1));
        goalSelector.addGoal(6, new RandomStrollGoal(this, 1));
        goalSelector.addGoal(8, new RandomLookAroundGoal(this));
        goalSelector.addGoal(8, new LookAtPlayerGoal(this, Player.class, 8));
        goalSelector.addGoal(8, new LookAtPlayerGoal(this, AbyssalZombie.class, 8));
        goalSelector.addGoal(8, new LookAtPlayerGoal(this, Zombie.class, 8));
        goalSelector.addGoal(8, new LookAtPlayerGoal(this, Skeleton.class, 8));
        targetSelector.addGoal(1, new HurtByTargetGoal(this));
        targetSelector.addGoal(2, new NearestAttackableTargetGoal<>(this, Zombie.class, true));
        targetSelector.addGoal(3, new NearestAttackableTargetGoal<>(this, Player.class, true));
        targetSelector.addGoal(3, new NearestAttackableTargetGoal<>(this, Villager.class, true));
    }

    @Override protected void defineSynchedData() {
        super.defineSynchedData();
        entityData.define(CHILD, false);
    }

    @Override public void onSyncedDataUpdated(EntityDataAccessor<?> key) {
        super.onSyncedDataUpdated(key);
        if (key.equals(CHILD)) refreshDimensions();
    }

    @Override public boolean isBaby() { return entityData.get(CHILD); }
    @Override public void setBaby(boolean baby) {
        entityData.set(CHILD, baby);
        if (!level().isClientSide) {
            var speed = getAttribute(Attributes.MOVEMENT_SPEED);
            speed.removeModifier(SPEED);
            if (baby) speed.addTransientModifier(SPEED);
        }
    }

    @Override public boolean canBreatheUnderwater() { return true; }
    @Override public MobType getMobType() { return MobType.UNDEAD; }
    @Override public int getArmorValue() { return Math.min(20, super.getArmorValue() + 2); }
    @Override public boolean wantsToPickUp(ItemStack stack) {
        return super.wantsToPickUp(stack) && !AbyssalMobs.blacklist.get().contains(BuiltInRegistries.ITEM.getKey(stack.getItem()).toString());
    }

    @Override public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        tag.putBoolean("IsBaby", isBaby());
        tag.putBoolean("AbyssalSpawnApplied", initialized);
    }

    @Override public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        setBaby(tag.getBoolean("IsBaby"));
        initialized = tag.getBoolean("AbyssalSpawnApplied");
    }

    private boolean wasteland() { return level().dimension().location().toString().equals(GatewayRoute.WORLDS.get(1)); }

    @Override public void aiStep() {
        if (!level().isClientSide && !isBaby() && !wasteland() && isSunBurnTick()) {
            ItemStack head = getItemBySlot(EquipmentSlot.HEAD);
            if (head.isEmpty()) setSecondsOnFire(16);
            else if (head.isDamageableItem() && random.nextBoolean()) {
                head.setDamageValue(head.getDamageValue() + 1);
                if (head.getDamageValue() >= head.getMaxDamage()) {
                    broadcastBreakEvent(EquipmentSlot.HEAD);
                    setItemSlot(EquipmentSlot.HEAD, ItemStack.EMPTY);
                }
            }
        }
        super.aiStep();
    }

    @Override public boolean doHurtTarget(Entity target) {
        boolean hit = super.doHurtTarget(target);
        if (hit) {
            if (target instanceof LivingEntity living && (wasteland() || AbyssalMobs.infect.get())
                    && !Afflictions.CORAL.get().immune(living))
                living.addEffect(new MobEffectInstance(Afflictions.CORAL.get(), 100), this);
            int difficulty = level().getDifficulty().getId();
            if (getMainHandItem().isEmpty() && isOnFire() && random.nextFloat() < difficulty * 0.3F)
                target.setSecondsOnFire(2 * difficulty);
        }
        AbyssalMobs.pierce(this, target, 1.5F);
        return hit;
    }

    private void equip(EquipmentSlot slot, Item item) {
        if (item != null && getItemBySlot(slot).isEmpty())
            setItemSlot(slot, EnchantmentHelper.enchantItem(random, new ItemStack(item), 5 + random.nextInt(18) / 10, false));
    }

    @Override public SpawnGroupData finalizeSpawn(ServerLevelAccessor world, DifficultyInstance difficulty, MobSpawnType type,
            SpawnGroupData group, CompoundTag tag) {
        if (initialized) return group;
        initialized = true;
        var data = super.finalizeSpawn(world, difficulty, type, group, tag);
        if (data == null) data = new Group(Zombie.getSpawnAsBabyOdds(random));
        if (data instanceof Group g) setBaby(g.baby());
        boolean hardcore = AbyssalMobs.hardcore.get();
        setCanPickUpLoot(hardcore || random.nextFloat() < 0.55F * difficulty.getSpecialMultiplier());
        if (hardcore) {
            getAttribute(Attributes.MAX_HEALTH).setBaseValue(50);
            getAttribute(Attributes.ATTACK_DAMAGE).setBaseValue(12);
            setHealth(getMaxHealth());
            int tier = random.nextInt(4);
            for (int i = 0; i < 3; i++) if (random.nextFloat() < 0.095F) tier++;
            tier = Math.max(2, Math.min(4, tier));
            for (var slot : EquipmentSlot.values()) if (slot.getType() == EquipmentSlot.Type.ARMOR)
                equip(slot, Mob.getEquipmentForSlot(slot, tier));
            equip(EquipmentSlot.MAINHAND, tier == 2 ? Items.STONE_SWORD : tier == 3 ? Items.IRON_SWORD : Items.DIAMOND_SWORD);
        } else {
            populateDefaultEquipmentSlots(random, difficulty);
            populateDefaultEquipmentEnchantments(random, difficulty);
        }
        var today = LocalDate.now();
        if (today.getMonthValue() == 10 && today.getDayOfMonth() == 31) {
            if (getItemBySlot(EquipmentSlot.HEAD).isEmpty() && random.nextFloat() < 0.25F) {
                setItemSlot(EquipmentSlot.HEAD, new ItemStack(random.nextFloat() < 0.1F ? Blocks.JACK_O_LANTERN : Blocks.PUMPKIN));
                setDropChance(EquipmentSlot.HEAD, 0);
            }
            var attack = getAttribute(Attributes.ATTACK_DAMAGE);
            if (!attack.hasModifier(HOLIDAY)) attack.addPermanentModifier(HOLIDAY);
        }
        return data;
    }

    @Override protected SoundEvent getAmbientSound() { return AbyssalMobs.IDLE.get(); }
    @Override protected SoundEvent getHurtSound(DamageSource damage) { return AbyssalMobs.HIT.get(); }
    @Override protected SoundEvent getDeathSound() { return AbyssalMobs.DEATH.get(); }
    @Override protected void playStepSound(BlockPos pos, BlockState state) { playSound(SoundEvents.ZOMBIE_STEP, 0.15F, 1); }
}
