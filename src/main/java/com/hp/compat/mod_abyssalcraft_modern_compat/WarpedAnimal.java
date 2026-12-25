package com.hp.compat.mod_abyssalcraft_modern_compat;

import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.*;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.*;
import net.minecraft.tags.*;
import net.minecraft.util.Mth;
import net.minecraft.world.*;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.ai.attributes.*;
import net.minecraft.world.entity.ai.goal.*;
import net.minecraft.world.entity.ai.goal.target.*;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.*;
import net.minecraft.world.level.*;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.common.IShearable;
import net.neoforged.neoforge.common.ModConfigSpec;
import net.neoforged.neoforge.common.Tags;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;

class WarpedAnimal extends Monster {
    enum Species {
        PIG(EntityType.PIG, Items.PORKCHOP, 15, SoundEvents.PIG_AMBIENT, SoundEvents.PIG_STEP, SoundEvents.PIG_DEATH),
        COW(EntityType.COW, Items.LEATHER, 15, SoundEvents.COW_AMBIENT, SoundEvents.COW_STEP, SoundEvents.COW_DEATH),
        CHICKEN(EntityType.CHICKEN, Items.FEATHER, 10, SoundEvents.CHICKEN_AMBIENT, SoundEvents.CHICKEN_STEP, SoundEvents.CHICKEN_DEATH),
        SHEEP(EntityType.SHEEP, Items.WHITE_WOOL, 12, SoundEvents.SHEEP_AMBIENT, SoundEvents.SHEEP_STEP, SoundEvents.SHEEP_DEATH);
        final EntityType<?> disguise;
        final Item drop;
        final int health;
        final SoundEvent idle, step, death;
        Species(EntityType<?> disguise, Item drop, int health, SoundEvent idle, SoundEvent step, SoundEvent death) {
            this.disguise = disguise;
            this.drop = drop;
            this.health = health;
            this.idle = idle;
            this.step = step;
            this.death = death;
        }
        String id(boolean demon) { return (demon ? "demon" : "evil") + name().toLowerCase(Locale.ROOT); }
        AttributeSupplier.Builder attributes() {
            return createMonsterAttributes().add(Attributes.MAX_HEALTH, health).add(Attributes.ATTACK_DAMAGE, 2);
        }
    }
    private static ModConfigSpec.BooleanValue ignition, mimic, onDeath, newMoon;
    static ModConfigSpec.IntValue evilWeight, demonWeight;
    private static ModConfigSpec.ConfigValue<List<? extends String>> transformations;
    private static final EntityDataAccessor<String> VICTIM = SynchedEntityData.defineId(WarpedAnimal.class, EntityDataSerializers.STRING);
    private static final EntityDataAccessor<String> NAME = SynchedEntityData.defineId(WarpedAnimal.class, EntityDataSerializers.STRING);
    final Species species;
    final boolean demon;
    private boolean initialized, burning;
    private EatBlockGoal eat;
    int grazing;
    float flap, lastFlap, spread, lastSpread;
    private float speed = 1;

    static void configure(ModConfigSpec.Builder config) {
        config.push("demonAnimals");
        ignition = config.define("demonAnimalFire", false);
        mimic = config.define("mimicFire", true);
        onDeath = config.define("demonAnimalsSpawnOnDeath", true);
        newMoon = config.define("evilAnimalNewMoonSpawning", true);
        evilWeight = config.defineInRange("evilAnimalSpawnWeight", 15, 0, 100);
        demonWeight = config.defineInRange("demonAnimalSpawnWeight", 15, 0, 100);
        transformations = config.defineListAllowEmpty("transformations", List.<String>of(),
                value -> value instanceof String s && (s.isEmpty() || Form.parse(s) != null));
        config.pop();
    }

    private record Form(ResourceLocation id, Species species, float chance) {
        static Form parse(String text) {
            String[] fields = text.split(";");
            if (fields.length < 2 || fields.length > 3) return null;
            ResourceLocation id = ResourceLocation.tryParse(fields[0]);
            try {
                int index = Integer.parseInt(fields[1]);
                float chance = fields.length == 3 ? Float.parseFloat(fields[2]) : 1;
                if (id == null || index < 0 || index > 3 || !(chance >= 0 && chance <= 1)) return null;
                return new Form(id, Species.values()[index], chance);
            } catch (NumberFormatException ex) { return null; }
        }
    }

    static void death(LivingDeathEvent event) {
        var victim = event.getEntity();
        if (!(victim.level() instanceof ServerLevel world)) return;
        if (victim instanceof Player player) {
            if (event.getSource().getEntity() instanceof Evil killer && killer.species == Species.SHEEP) {
                killer.getEntityData().set(VICTIM, player.getStringUUID());
                killer.getEntityData().set(NAME, player.getName().getString());
            } else if (event.getSource().getEntity() instanceof AntiFighter.Mirror mirror && player.getRandom().nextBoolean()) {
                Antimatter.convert(player);
                world.levelEvent(1016, mirror.blockPosition(), 0);
                return;
            }
        } else if (victim instanceof Mob mob && mob.hasCustomName() && !mob.getType().is(Tags.EntityTypes.BOSSES)) {
            Reanimation.get(world).record(mob);
        } else if (!(victim instanceof WarpedAnimal)) {
            var list = transformations.get();
            for (int i = list.size() - 1; i >= 0; i--) {
                var form = Form.parse(list.get(i));
                if (form == null || !form.id.equals(EntityType.getKey(victim.getType()))) continue;
                if (world.random.nextFloat() < form.chance && transform(world, victim, form.species)) return;
                break;
            }
        }
        RealmEvents.shadowDeath(world, event);
    }
    private static boolean transform(ServerLevel world, LivingEntity from, Species species) {
        var type = AbyssalMobs.ANIMALS.get(species.id(true)).get();
        var demon = type.create(world, null, from.blockPosition(), MobSpawnType.CONVERSION, false, false);
        if (demon == null) return false;
        demon.copyPosition(from);
        return world.addFreshEntity(demon);
    }

    WarpedAnimal(EntityType<? extends WarpedAnimal> type, Level world, Species species, boolean demon) {
        super(type, world);
        this.species = species;
        this.demon = demon;
        int priority = 3;
        if (species == Species.SHEEP && !demon) {
            eat = new EatBlockGoal(this);
            goalSelector.addGoal(priority++, eat);
        }
        goalSelector.addGoal(priority, new RandomStrollGoal(this, .35));
        goalSelector.addGoal(priority + 1, new LookAtPlayerGoal(this, Player.class, 8));
        goalSelector.addGoal(priority + (demon ? 1 : 2), new RandomLookAroundGoal(this));
    }
    @Override protected void registerGoals() {
        goalSelector.addGoal(0, new FloatGoal(this));
        goalSelector.addGoal(2, new MeleeAttackGoal(this, .35, true));
        targetSelector.addGoal(1, new HurtByTargetGoal(this));
        targetSelector.addGoal(2, new NearestAttackableTargetGoal<>(this, Player.class, true));
    }
    @Override protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(VICTIM, "");
        builder.define(NAME, "");
    }
    String victimName() { return entityData.get(NAME); }
    String victimId() { return entityData.get(VICTIM); }
    @Override public Component getName() {
        return demon || species == null || hasCustomName() ? super.getName() : species.disguise.getDescription();
    }
    @Override public boolean checkSpawnRules(LevelAccessor world, MobSpawnType reason) {
        return (demon || !newMoon.get() || !level().isDay() && world.getMoonBrightness() == 0)
                && super.checkSpawnRules(world, reason);
    }
    @Override public SpawnGroupData finalizeSpawn(ServerLevelAccessor world, DifficultyInstance difficulty, MobSpawnType reason,
            SpawnGroupData group) {
        if (initialized) return group;
        var result = super.finalizeSpawn(world, difficulty, reason, group);
        initialized = true;
        if (AbyssalMobs.hardcore.get()) {
            getAttribute(Attributes.MAX_HEALTH).setBaseValue(species.health * 2);
            getAttribute(Attributes.ATTACK_DAMAGE).setBaseValue(4);
            setHealth(getMaxHealth());
        }
        if (demon && (level().dimension() == Level.OVERWORLD && ignition.get() && random.nextInt(3) == 0
                || level().dimension() == Level.NETHER && random.nextBoolean())) burning = true;
        return result;
    }
    @Override public boolean doHurtTarget(Entity target) {
        AbyssalMobs.pierce(this, target, (float)getAttribute(Attributes.ATTACK_DAMAGE).getBaseValue() * .375F);
        return super.doHurtTarget(target);
    }
    @Override public float getVoicePitch() { return demon ? .2F : super.getVoicePitch(); }
    @Override protected float getSoundVolume() { return species == Species.COW ? .4F : super.getSoundVolume(); }
    @Override protected SoundEvent getAmbientSound() { return species.idle; }
    @Override protected SoundEvent getHurtSound(DamageSource source) { return SoundEvents.GHAST_HURT; }
    @Override protected SoundEvent getDeathSound() { return species.death; }
    @Override protected void playStepSound(BlockPos pos, BlockState state) { playSound(species.step, .15F, 1); }
    @Override public boolean causeFallDamage(float distance, float multiplier, DamageSource source) {
        return species != Species.CHICKEN && super.causeFallDamage(distance, multiplier, source);
    }

    @Override protected void customServerAiStep() {
        if (eat != null) grazing = eat.getEatAnimationTick();
        super.customServerAiStep();
    }
    @Override public void handleEntityEvent(byte id) {
        if (id == 10 && eat != null) grazing = 40;
        else super.handleEntityEvent(id);
    }
    @Override public void aiStep() {
        if (level().isClientSide && grazing > 0) grazing--;
        super.aiStep();
        if (species == Species.CHICKEN) {
            lastFlap = flap;
            lastSpread = spread;
            spread = Mth.clamp(spread + (onGround() ? -.3F : 1.2F), 0, 1);
            if (!onGround() && speed < 1) speed = 1;
            speed *= .9F;
            if (!onGround() && getDeltaMovement().y < 0) setDeltaMovement(getDeltaMovement().multiply(1, .6, 1));
            flap += speed * 2;
        }
        if (demon && level() instanceof ServerLevel world && isAlive()) spreadFire(world);
    }
    private boolean canIgnite() { return demon && (ignition.get() || AbyssalMobs.hardcore.get()); }
    @Override public void igniteForTicks(int ticks) {
        if (canIgnite()) burning = true;
        super.igniteForTicks(ticks);
    }
    @Override protected InteractionResult mobInteract(Player player, InteractionHand hand) {
        var stack = player.getItemInHand(hand);
        if (!canIgnite() || burning || !stack.is(Items.FLINT_AND_STEEL)) return super.mobInteract(player, hand);
        level().playSound(player, getX(), getY(), getZ(), SoundEvents.FLINTANDSTEEL_USE, getSoundSource(), 1, random.nextFloat() * .4F + .8F);
        player.swing(hand);
        if (!level().isClientSide) {
            burning = true;
            stack.hurtAndBreak(1, player, LivingEntity.getSlotForHand(hand));
        }
        return InteractionResult.sidedSuccess(level().isClientSide);
    }
    private void spreadFire(ServerLevel world) {
        if (!burning && canIgnite()) burning = world.getBlockStatesIfLoaded(getBoundingBox().deflate(1E-6))
                .anyMatch(s -> s.is(BlockTags.FIRE) || s.is(Blocks.LAVA));
        if (burning && isInWaterRainOrBubble()) burning = false;
        if (!burning) return;
        var fire = mimic.get() ? Vegetation.block("fire") : Blocks.FIRE;
        for (int i = 0; i < 4; i++) {
            var at = BlockPos.containing(getX() + ((i & 1) == 0 ? -.25 : .25), getY(), getZ() + (i < 2 ? -.25 : .25));
            if (world.isEmptyBlock(at) && fire.defaultBlockState().canSurvive(world, at))
                world.setBlockAndUpdate(at, fire.defaultBlockState());
        }
    }

    @Override public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        tag.putBoolean("AbyssalSpawnApplied", initialized);
        if (demon) tag.putBoolean("CanBurn", burning);
        if (!victimId().isEmpty()) {
            tag.putString("PlayerUUID", victimId());
            tag.putString("PlayerName", victimName());
        }
    }
    @Override public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        initialized = tag.getBoolean("AbyssalSpawnApplied");
        burning = tag.getBoolean("CanBurn");
        String uuid = tag.getString("PlayerUUID"), name = tag.getString("PlayerName");
        if (uuid.matches("[0-9a-fA-F]{8}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{12}") && !name.isBlank()) {
            entityData.set(VICTIM, uuid);
            entityData.set(NAME, name);
        }
    }

    static final class Evil extends WarpedAnimal implements IShearable {
        Evil(EntityType<? extends WarpedAnimal> type, Level world, Species species) { super(type, world, species, false); }
        @Override public boolean isShearable(Player player, ItemStack item, Level world, BlockPos pos) { return isAlive(); }
        @Override public List<ItemStack> onSheared(Player player, ItemStack tool, Level level, BlockPos pos) {
            if (!(level instanceof ServerLevel world) || !isAlive()) return List.of();
            int count = 1 + random.nextInt(3);
            var material = species == Species.SHEEP && !victimId().isEmpty() ? Items.ROTTEN_FLESH : species.drop;
            if (!transform(world, this, species)) return List.of();
            var result = new ArrayList<ItemStack>(count);
            for (int i = 0; i < count; i++) result.add(new ItemStack(material));
            playSound(SoundEvents.SHEEP_SHEAR, 1, 1);
            playSound(SoundEvents.GHAST_HURT, 1, .2F);
            discard();
            return result;
        }
        @Override public void die(DamageSource source) {
            boolean first = !dead;
            super.die(source);
            if (!first || !dead || !onDeath.get() || !(level() instanceof ServerLevel world)) return;
            if (source.getEntity() != null && EntityType.getKey(source.getEntity().getType()).toString().equals(Catalog.PREFIX + "lessershoggoth")) return;
            if (transform(world, this, species)) discard();
        }
    }
}
