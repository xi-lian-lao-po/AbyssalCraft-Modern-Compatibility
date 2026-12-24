package com.hp.compat.mod_abyssalcraft_modern_compat;

import java.time.LocalDate;
import java.util.EnumSet;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.*;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.*;
import net.minecraft.world.*;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.*;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.ai.attributes.*;
import net.minecraft.world.entity.ai.goal.*;
import net.minecraft.world.entity.ai.goal.target.*;
import net.minecraft.world.entity.ai.navigation.GroundPathNavigation;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.*;
import net.minecraft.world.item.trading.*;
import net.minecraft.world.level.*;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraftforge.registries.ForgeRegistries;

final class Remnant extends Monster implements Merchant {
    private static final EntityDataAccessor<Integer> JOB = SynchedEntityData.defineId(Remnant.class, EntityDataSerializers.INT);
    private MerchantOffers offers;
    private Player customer;
    private int anger, money, reset;
    private boolean initialized;
    private Class<? extends LivingEntity> enemy;
    private Goal pursue;

    Remnant(EntityType<? extends Remnant> type, Level level) {
        super(type, level);
        if (getNavigation() instanceof GroundPathNavigation walker) walker.setCanOpenDoors(true);
    }

    static AttributeSupplier.Builder attributes() {
        return createMonsterAttributes().add(Attributes.FOLLOW_RANGE, 64).add(Attributes.KNOCKBACK_RESISTANCE, 0.2)
                .add(Attributes.MAX_HEALTH, 100).add(Attributes.ATTACK_DAMAGE, 10);
    }

    @Override protected void defineSynchedData() {
        super.defineSynchedData();
        entityData.define(JOB, 0);
    }
    int profession() { return entityData.get(JOB); }
    void profession(int value) { entityData.set(JOB, value >= 0 && value < RemnantData.NAMES.size() ? value : 0); }

    @Override public SpawnGroupData finalizeSpawn(ServerLevelAccessor world, DifficultyInstance difficulty, MobSpawnType type,
            SpawnGroupData group, CompoundTag tag) {
        if (initialized) return group;
        var result = super.finalizeSpawn(world, difficulty, type, group, tag);
        initialized = true;
        if (AbyssalMobs.hardcore.get()) {
            getAttribute(Attributes.MAX_HEALTH).setBaseValue(200);
            getAttribute(Attributes.ATTACK_DAMAGE).setBaseValue(20);
            setHealth(getMaxHealth());
        }
        profession(world.getRandom().nextInt(7));
        LocalDate date = LocalDate.now();
        if (getItemBySlot(EquipmentSlot.HEAD).isEmpty() && date.getMonthValue() == 10 && date.getDayOfMonth() == 31
                && random.nextFloat() < 0.25F) {
            setItemSlot(EquipmentSlot.HEAD, new ItemStack(random.nextFloat() < 0.1F ? Blocks.JACK_O_LANTERN : Blocks.CARVED_PUMPKIN));
            setDropChance(EquipmentSlot.HEAD, 0);
        }
        return result;
    }

    @Override protected void registerGoals() {
        goalSelector.addGoal(0, new FloatGoal(this));
        goalSelector.addGoal(3, new MeleeAttackGoal(this, 0.35, false));
        goalSelector.addGoal(4, new OpenDoorGoal(this, true));
        goalSelector.addGoal(5, new MoveTowardsRestrictionGoal(this, 0.35));
        goalSelector.addGoal(6, new RandomStrollGoal(this, 0.35));
        goalSelector.addGoal(7, new RandomLookAroundGoal(this));
        goalSelector.addGoal(7, new LookAtPlayerGoal(this, Player.class, 8));
        goalSelector.addGoal(7, new LookAtPlayerGoal(this, Remnant.class, 8));
        goalSelector.addGoal(7, new LookAtPlayerGoal(this, GatekeeperMinion.class, 8));
        goalSelector.addGoal(8, new Worship());
        targetSelector.addGoal(1, new HurtByTargetGoal(this));
    }

    private final class Worship extends Goal {
        private BlockPos statue;
        private int ticks;
        Worship() { setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK)); }
        @Override public boolean canUse() {
            if (random.nextFloat() >= 0.01F || customer != null) return false;
            var at = blockPosition();
            var probe = new BlockPos.MutableBlockPos();
            for (int x = -8; x <= 8; x++) for (int y = -8; y <= 8; y++) for (int z = -8; z <= 8; z++) {
                probe.set(at.getX()+x, at.getY()+y, at.getZ()+z);
                if (level().hasChunkAt(probe) && level().getBlockState(probe).getBlock() instanceof DecorativeStatue) {
                    statue = probe.immutable();
                    return true;
                }
            }
            return false;
        }
        @Override public void start() {
            // 原版在挑选停留时间前先抽取闲置朝向，随后又把视线转向雕像。
            random.nextDouble();
            ticks = 20 + random.nextInt(20);
            getNavigation().moveTo(statue.getX() + (random.nextBoolean() ? 1 : -1), getY(),
                    statue.getZ() + (random.nextBoolean() ? 1 : -1), 0.5);
            playSound(AbyssalMobs.CHANT.get(), 1, 1 + (random.nextFloat()-random.nextFloat())*0.2F);
        }
        @Override public boolean canContinueToUse() { return ticks >= 0 && customer == null; }
        @Override public boolean requiresUpdateEveryTick() { return true; }
        @Override public void tick() {
            ticks--;
            getLookControl().setLookAt(statue.getX(), statue.getY(), statue.getZ(), getHeadRotSpeed(), getMaxHeadXRot());
        }
    }

    void angerAt(LivingEntity attacker) {
        anger = 600;
        if (customer != null) customer.closeContainer();
        if (enemy != attacker.getClass()) {
            if (pursue != null) targetSelector.removeGoal(pursue);
            enemy = attacker.getClass();
            pursue = new NearestAttackableTargetGoal<>(this, enemy, true);
            targetSelector.addGoal(2, pursue);
        }
        if (getTarget() != attacker) setTarget(attacker);
    }

    private void alert(LivingEntity attacker) {
        angerAt(attacker);
        for (var ally : level().getEntitiesOfClass(Remnant.class, getBoundingBox().inflate(16))) {
            if (ally != this) ally.angerAt(attacker);
        }
        playSound(AbyssalMobs.SCREAM.get(), 3, 1);
    }

    @Override public boolean hurt(DamageSource source, float amount) {
        if (!isClientSide() && source.getEntity() instanceof LivingEntity attacker && attacker != this) {
            if (getTarget() != attacker) alert(attacker);
            if (anger <= 0 || random.nextInt(10) == 0) alert(attacker);
            else angerAt(attacker);
        }
        return super.hurt(source, amount);
    }

    @Override public boolean doHurtTarget(Entity target) {
        swing(InteractionHand.MAIN_HAND);
        swing(InteractionHand.OFF_HAND);
        boolean result = super.doHurtTarget(target);
        AbyssalMobs.pierce(this, target, (float)getAttributeValue(Attributes.ATTACK_DAMAGE) * 0.15F);
        return result;
    }

    @Override public void aiStep() {
        super.aiStep();
        if (isClientSide()) return;
        if (anger > 0 && --anger == 0) {
            setTarget(null);
            if (pursue != null) targetSelector.removeGoal(pursue);
            pursue = null;
            enemy = null;
        }
        if (customer != null && (!customer.isAlive() || customer.level() != level() || distanceToSqr(customer) > 64))
            customer = null;
        if (customer == null && reset > 0 && --reset == 0) {
            if (offers != null) RemnantTrades.restock(offers, profession(), random);
            addEffect(new MobEffectInstance(MobEffects.REGENERATION, 200, 0));
        }
    }

    private static boolean hasBook(Player player) {
        var inventory = player.getInventory();
        for (int slot = 0; slot < inventory.getContainerSize(); slot++)
            if (inventory.getItem(slot).getItem() instanceof Tome) return true;
        return false;
    }

    @Override protected InteractionResult mobInteract(Player player, InteractionHand hand) {
        if (!isAlive() || player.isShiftKeyDown() || anger > 0) return super.mobInteract(player, hand);
        if (isClientSide()) return InteractionResult.SUCCESS;
        if (!hasBook(player)) {
            int line = random.nextInt(3);
            for (var viewer : level().getEntitiesOfClass(Player.class, player.getBoundingBox().inflate(16))) {
                var text = hasBook(viewer) ? Component.translatable("message.remnant.insult." + line, player.getName())
                        : Component.literal(RemnantData.phrases.get(line).replace("%s", player.getName().getString()));
                viewer.sendSystemMessage(getName().copy().append(": ").append(text));
            }
        } else if (customer == null) {
            getNavigation().stop();
            setTradingPlayer(player);
            openTradingScreen(player, getDisplayName(), 1);
        } else if (customer != player) {
            player.sendSystemMessage(getName().copy().append(": ").append(Component.translatable("message.remnant.busy")));
        }
        return InteractionResult.CONSUME;
    }

    @Override public Player getTradingPlayer() { return customer; }
    @Override public void setTradingPlayer(Player player) { customer = player; }
    @Override public MerchantOffers getOffers() {
        if (offers == null) {
            offers = new MerchantOffers();
            if (!isClientSide()) RemnantTrades.unlock(offers, profession(), random);
        }
        return offers;
    }
    @Override public void overrideOffers(MerchantOffers replacement) { offers = replacement; }
    @Override public boolean isClientSide() { return level().isClientSide; }
    @Override public int getVillagerXp() { return 0; }
    @Override public void overrideXp(int value) {}
    @Override public boolean showProgressBar() { return false; }
    @Override public SoundEvent getNotifyTradeSound() { return AbyssalMobs.YES.get(); }

    @Override public void notifyTrade(MerchantOffer offer) {
        var result = offer.getResult();
        var first = offer.getBaseCostA();
        var key = ForgeRegistries.ITEMS.getKey(first.getItem());
        int cost = result.getItem() instanceof DiggerItem || result.getItem() instanceof ArmorItem ? 4 : 1;
        if (RemnantTrades.shard(result)) cost++;
        if (first.getItem() instanceof Tome || key != null && key.getNamespace().equals(Catalog.NS)
                && key.getPath().startsWith("drainstaff")) cost--;
        for (int i = 0; i < cost; i++) offer.increaseUses();
        if (key != null && key.getNamespace().equals(Catalog.NS) && key.getPath().endsWith("coin")) money += first.getCount();
        if (offers != null && !offers.isEmpty() && RemnantTrades.same(offer, offers.get(offers.size()-1))) reset = 40;
        ambientSoundTime = -getAmbientSoundInterval();
        playSound(getNotifyTradeSound(), getSoundVolume(), getVoicePitch());
    }
    @Override public void notifyTradeUpdated(ItemStack result) {
        if (!isClientSide() && ambientSoundTime > -getAmbientSoundInterval() + 20) {
            ambientSoundTime = -getAmbientSoundInterval();
            playSound(result.isEmpty() ? AbyssalMobs.NO.get() : AbyssalMobs.YES.get(), getSoundVolume(), getVoicePitch());
        }
    }

    @Override public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        tag.putInt("Profession", profession());
        tag.putInt("Money", money);
        tag.putInt("AngerTimer", anger);
        tag.putInt("TradeReset", reset);
        tag.putBoolean("AbyssalSpawnApplied", initialized);
        if (offers != null) tag.put("Offers", offers.createTag());
    }

    @Override public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        profession(tag.getInt("Profession"));
        money = tag.getInt("Money");
        anger = tag.getInt("AngerTimer");
        reset = tag.getInt("TradeReset");
        initialized = tag.getBoolean("AbyssalSpawnApplied");
        if (tag.contains("Offers", 10)) {
            offers = new MerchantOffers(tag.getCompound("Offers"));
            offers.removeIf(offer -> offer.getResult().isEmpty() || offer.getBaseCostA().isEmpty());
        }
    }

    @Override protected ResourceLocation getDefaultLootTable() {
        return ResourceLocation.fromNamespaceAndPath(Catalog.NS, "entities/" + RemnantData.NAMES.get(profession()));
    }
    @Override public boolean canBreatheUnderwater() { return true; }
    @Override public boolean removeWhenFarAway(double distance) { return false; }
    @Override public boolean canBeAffected(MobEffectInstance effect) {
        return effect.getEffect() != MobEffects.POISON && super.canBeAffected(effect);
    }
    @Override protected SoundEvent getAmbientSound() {
        return profession() == 2 && random.nextBoolean() ? AbyssalMobs.CHANT.get() : null;
    }
    @Override protected SoundEvent getDeathSound() { return AbyssalMobs.SHADOW_DEATH.get(); }
    @Override protected void playStepSound(BlockPos pos, BlockState state) { playSound(SoundEvents.SPIDER_STEP, 0.15F, 1); }
    @Override protected float getStandingEyeHeight(Pose pose, EntityDimensions size) { return size.height * 0.9F; }
}
