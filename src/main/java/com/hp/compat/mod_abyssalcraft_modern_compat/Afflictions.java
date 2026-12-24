package com.hp.compat.mod_abyssalcraft_modern_compat;

import java.util.*;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.*;
import net.minecraft.tags.TagKey;
import net.minecraft.world.damagesource.*;
import net.minecraft.world.effect.*;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.*;
import net.minecraft.world.item.alchemy.*;
import net.minecraft.world.level.biome.Biome;
import net.minecraftforge.common.*;
import net.minecraftforge.common.brewing.*;
import net.minecraftforge.event.entity.living.*;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.fml.event.lifecycle.FMLCommonSetupEvent;
import net.minecraftforge.registries.*;

final class Afflictions extends MobEffect {
    private static final DeferredRegister<MobEffect> EFFECTS = DeferredRegister.create(ForgeRegistries.MOB_EFFECTS, Catalog.NS);
    private static final DeferredRegister<Potion> POTIONS = DeferredRegister.create(ForgeRegistries.POTIONS, Catalog.NS);
    private static final ResourceKey<Biome> PURGED = ResourceKey.create(Registries.BIOME, id("purged"));
    static final ResourceKey<DamageType> DREAD_DAMAGE = damage("dread"), ACID = damage("shoggoth_acid");
    static final ResourceKey<DamageType> CORAL_DAMAGE = damage("coralium"), ANTI_DAMAGE = damage("antimatter");
    static final RegistryObject<Afflictions> CORAL = EFFECTS.register("cplague", () -> new Afflictions(CORAL_DAMAGE, 0x00FFFF));
    static final RegistryObject<Afflictions> DREAD = EFFECTS.register("dplague", () -> new Afflictions(DREAD_DAMAGE, 0xAD1313));
    static final RegistryObject<Afflictions> ANTI = EFFECTS.register("antimatter", () -> new Afflictions(ANTI_DAMAGE, 0xFFFFFF));
    private static final Set<UUID> CORAL_PLAYERS = Set.of(UUID.fromString("a5d8abca-0979-4bb0-825a-f1ccda0b350b"),
            UUID.fromString("08f3211c-d425-47fd-afd8-f0e7f94152c4"));
    private static final Map<String, ForgeConfigSpec.ConfigValue<List<? extends String>>> LISTS = new HashMap<>();
    private static final Map<String, TagKey<EntityType<?>>> TYPES = new HashMap<>();
    private final ResourceKey<DamageType> damage;

    private static ResourceLocation id(String path) { return ResourceLocation.fromNamespaceAndPath(Catalog.NS, path); }
    private static ResourceKey<DamageType> damage(String name) { return ResourceKey.create(Registries.DAMAGE_TYPE, id(name)); }

    private Afflictions(ResourceKey<DamageType> damage, int color) {
        super(MobEffectCategory.HARMFUL, color);
        this.damage = damage;
    }

    static void configure(ForgeConfigSpec.Builder config) {
        for (String name : List.of("dread_carriers", "dread_immunity", "coralium_carriers", "coralium_immunity",
                "antimatter_immunity", "omothol_entities", "demon_animals", "anti_entities", "shadow_entities")) {
            TYPES.put(name, TagKey.create(Registries.ENTITY_TYPE, id(name)));
            LISTS.put(name, config.defineListAllowEmpty(name, List.<String>of(),
                    value -> value instanceof String str && ResourceLocation.tryParse(str) != null));
        }
    }

    static void register(IEventBus bus) {
        EFFECTS.register(bus);
        POTIONS.register(bus);
        var c = potion("cplague", "Cplague", CORAL, 3600, 0);
        var cl = potion("cplague_long", "Cplague", CORAL, 9600, 0);
        var d = potion("dplague", "Dplague", DREAD, 3600, 0);
        var dl = potion("dplague_long", "Dplague", DREAD, 9600, 0);
        var ds = potion("dplague_strong", "Dplague", DREAD, 432, 1);
        potion("antimatter", "Antimatter", ANTI, 3600, 0);
        potion("antimatter_long", "Antimatter", ANTI, 9600, 0);
        bus.addListener((FMLCommonSetupEvent event) -> event.enqueueWork(() -> {
            mix(Potions.AWKWARD, Materials.items.get("corflesh").get(), c.get());
            mix(Potions.AWKWARD, Materials.items.get("corbone").get(), c.get());
            mix(c.get(), Items.REDSTONE, cl.get());
            mix(Potions.AWKWARD, Materials.items.get("dreadfragment").get(), d.get());
            mix(d.get(), Items.REDSTONE, dl.get());
            mix(d.get(), Items.GLOWSTONE_DUST, ds.get());
        }));
        registerPurgeRules(MinecraftForge.EVENT_BUS);
        MinecraftForge.EVENT_BUS.addListener(Afflictions::onAttack);
        MinecraftForge.EVENT_BUS.addListener(Afflictions::onHurt);
        MinecraftForge.EVENT_BUS.addListener(Afflictions::onDeath);
    }

    private static RegistryObject<Potion> potion(String path, String key, RegistryObject<Afflictions> effect, int duration, int level) {
        return POTIONS.register(path, () -> new Potion(key, new MobEffectInstance(effect.get(), duration, level)));
    }
    private static void mix(Potion from, Item reagent, Potion to) {
        BrewingRecipeRegistry.addRecipe(new IBrewingRecipe() {
            @Override public boolean isInput(ItemStack input) {
                return input.getItem() instanceof PotionItem && PotionUtils.getPotion(input) == from;
            }
            @Override public boolean isIngredient(ItemStack stack) { return stack.is(reagent); }
            @Override public ItemStack getOutput(ItemStack input, ItemStack ingredient) {
                if (!isInput(input) || !isIngredient(ingredient)) return ItemStack.EMPTY;
                return PotionUtils.setPotion(new ItemStack(input.getItem()), to);
            }
        });
    }
    static boolean coralPlayer(Player player) { return CORAL_PLAYERS.contains(player.getUUID()); }

    static boolean listed(LivingEntity e, String name) {
        if (name.equals("shadow_entities") && e instanceof Shoggoth mob && mob.variant() == 4) return true;
        if (CompatMessages.listed(name,e.getType()) || e.getType().is(TYPES.get(name))) return true;
        var names = LISTS.get(name).get();
        return !names.isEmpty() && names.contains(EntityType.getKey(e.getType()).toString());
    }

    boolean immune(LivingEntity entity) {
        if (listed(entity, "omothol_entities")) return true;
        if (this == ANTI.get()) return listed(entity, "antimatter_immunity") || listed(entity, "anti_entities");
        if (this == CORAL.get()) return entity instanceof Player p && coralPlayer(p)
                || listed(entity, "coralium_immunity") || listed(entity, "coralium_carriers");
        return listed(entity, "dread_immunity") || listed(entity, "dread_carriers");
    }

    private boolean protectedByArmor(LivingEntity entity) {
        if (this == ANTI.get()) return Outfit.wearing(entity, EquipmentSlot.CHEST) == Outfit.ETHAXIUM;
        Outfit head = Outfit.wearing(entity, EquipmentSlot.HEAD);
        if (head == Outfit.ETHAXIUM) return true;
        return this == CORAL.get() ? head == Outfit.CORALIUMP || head == Outfit.DEPTHS :
                head == Outfit.DREAD || head == Outfit.DREADIUMS;
    }

    @Override public List<ItemStack> getCurativeItems() {
        if (this == ANTI.get()) return super.getCurativeItems();
        var remedy = Materials.items.get(this == CORAL.get() ? "coralium_antidote" : "dread_antidote");
        return new ArrayList<>(List.of(new ItemStack(remedy.get())));
    }
    @Override public boolean isDurationEffectTick(int duration, int amplifier) { return true; }

    @Override public void applyEffectTick(LivingEntity entity, int amplifier) {
        if (entity.level().isClientSide) return;
        boolean dread = this == DREAD.get();
        if (this != ANTI.get() && entity.tickCount % (dread ? 100 : 200) == 0
                && entity.getRandom().nextFloat() > (dread ? 0.3F : 0.7F) && !purged(entity)) spread(entity, dread);
        if (dread && entity.tickCount % 100 == 0 && !SurfaceOres.DISABLE_DREAD_SPREAD.get()
                && (amplifier > 0 || AbyssalMobs.hardcore.get()) && entity.level() instanceof net.minecraft.server.level.ServerLevel world)
            RitualTerrain.plague(world, entity.blockPosition());
        if (this != ANTI.get() && entity.tickCount % 200 == 0 && entity instanceof Player p)
            Knowledge.unlock(p, "misc", dread ? "dread_plague" : "coralium_plague");
        if (immune(entity) || protectedByArmor(entity)) return;
        // 原作先取余再位移，高等级瘟疫会产生连续的伤害窗口。
        if (this == ANTI.get() || ((entity.tickCount % (dread ? 25 : 40)) >> amplifier) == 0) {
            var type = entity.level().registryAccess().registryOrThrow(Registries.DAMAGE_TYPE).getHolderOrThrow(damage);
            boolean alive = entity.isAlive();
            if (entity.hurt(new DamageSource(type), this == ANTI.get() ? 5 : dread ? 1 : 2)
                    && this == ANTI.get() && alive && entity.isDeadOrDying()) Antimatter.convert(entity);
        }
        if (dread && entity instanceof Player p) p.causeFoodExhaustion(0.025F * (amplifier + 2));
    }

    private static void registerPurgeRules(IEventBus bus) {
        bus.addListener((net.minecraftforge.event.entity.living.BabyEntitySpawnEvent event) -> {
            if (purged(event.getParentA())) event.setCanceled(true);
        });
        bus.addListener((net.minecraftforge.event.entity.living.AnimalTameEvent event) -> {
            if (event.getTamer() != null && purged(event.getTamer())) event.setCanceled(true);
        });
        bus.addListener((net.minecraftforge.event.entity.player.BonemealEvent event) -> {
            var level = event.getLevel();
            if (!level.getBiome(event.getPos()).is(PURGED)) return;
            if (!level.isClientSide && event.getBlock().getBlock() instanceof net.minecraft.world.level.block.BonemealableBlock
                    && event.getStack().isStackable()) event.getStack().shrink(1);
            event.setCanceled(true);
        });
        bus.addListener((net.minecraftforge.event.level.BlockEvent.BlockToolModificationEvent event) -> {
            if (event.getToolAction() != net.minecraftforge.common.ToolActions.HOE_TILL) return;
            var context = event.getContext();
            var level = context.getLevel();
            if (level.getBiome(event.getPos()).is(PURGED)) {
                if (!level.isClientSide && !event.isSimulated() && event.getPlayer() != null)
                    event.getHeldItemStack().hurtAndBreak(1, event.getPlayer(), p -> p.broadcastBreakEvent(context.getHand()));
                event.setCanceled(true);
            } else if (event.getState().is(Vegetation.block("dreadgrass")) || event.getState().is(Vegetation.block("dreadlandsdirt"))) {
                event.setFinalState(net.minecraft.world.level.block.Blocks.FARMLAND.defaultBlockState());
            }
        });
        bus.addListener((net.minecraftforge.event.entity.player.PlayerSleepInBedEvent event) -> {
            if (event.getOptionalPos().filter(p -> event.getEntity().level().getBiome(p).is(PURGED)).isPresent())
                event.setResult(Player.BedSleepingProblem.NOT_POSSIBLE_HERE);
        });
        bus.addListener((net.minecraftforge.event.entity.player.PlayerSetSpawnEvent event) -> {
            var server = event.getEntity().getServer();
            if (server == null || event.getNewSpawn() == null) return;
            var level = server.getLevel(event.getSpawnLevel());
            if (level != null && level.getBiome(event.getNewSpawn()).is(PURGED)) event.setCanceled(true);
        });
    }

    private static boolean purged(LivingEntity entity) {
        return entity.level().getBiome(entity.blockPosition()).is(PURGED);
    }
    private void spread(LivingEntity from, boolean dread) {
        var source = from.getEffect(this);
        if (source == null) return;
        var box = from.getBoundingBox().inflate(dread ? 3 : 2);
        for (LivingEntity other : from.level().getEntitiesOfClass(LivingEntity.class, box)) {
            if (from == other || !other.getRandom().nextBoolean()) continue;
            var active = other.getEffect(this);
            int level = dread ? (active != null && (active.getAmplifier() > 0 || from.getRandom().nextInt(10) == 0) ? 1 : 0)
                    : source.getAmplifier();
            other.addEffect(new MobEffectInstance(this, Math.max(600, source.getDuration()), level));
        }
    }

    private static void onAttack(LivingAttackEvent event) {
        LivingEntity target = event.getEntity();
        if (target.level().isClientSide) return;
        var damage = event.getSource();
        var attacker = damage.getEntity() instanceof LivingEntity source ? source : null;
        if (radiation(damage) && DREAD.get().immune(target)) {
            event.setCanceled(true);
            if (AbyssalMobs.hardcore.get() && listed(target, "dread_carriers")) target.heal(event.getAmount());
            return;
        }
        if (listed(target, "omothol_entities") && (attacker != null && listed(attacker, "omothol_entities")
                || damage.is(ANTI_DAMAGE) || damage.is(ACID) || damage.is(DamageTypes.MAGIC))
                || target instanceof Player player && damage.is(CORAL_DAMAGE) && coralPlayer(player)
                || (damage.is(DREAD_DAMAGE) || attacker != null && listed(attacker, "dread_carriers")) && DREAD.get().immune(target)
                || !(target instanceof Player) && (damage.is(CORAL_DAMAGE) || attacker != null && listed(attacker, "coralium_carriers")) && CORAL.get().immune(target)
                || (damage.is(ANTI_DAMAGE) || attacker != null && listed(attacker, "anti_entities")) && listed(target, "anti_entities")
                || (damage.is(SHADOW) || attacker != null && listed(attacker, "shadow_entities")) && listed(target, "shadow_entities"))
            event.setCanceled(true);
    }
    static boolean radiation(DamageSource source) {
        return switch (source.getMsgId()) {
            case "fission_burn", "fatal_rads" -> net.minecraftforge.fml.ModList.get().isLoaded("nuclearcraft");
            case "nuclearBlast", "digamma", "radiation" -> net.minecraftforge.fml.ModList.get().isLoaded("hbm");
            default -> false;
        };
    }
    static final ResourceKey<DamageType> SHADOW = damage("shadow");

    private static void onHurt(LivingHurtEvent event) {
        var target = event.getEntity();
        if (target.level().isClientSide || !(event.getSource().getEntity() instanceof LivingEntity attacker)) return;
        if (event.getSource().getDirectEntity() == attacker && target.getMobType() != EnchantmentsAC.SHADOW
                && listed(target, "shadow_entities")) {
            int pierce = attacker.getMainHandItem().getEnchantmentLevel(EnchantmentsAC.LIGHT.get());
            if (pierce > 0) event.setAmount(event.getAmount() + 2.5F * pierce
                    * (attacker instanceof Player player ? player.getAttackStrengthScale(0.5F) : 1));
        }
        if (!attacker.hasEffect(CORAL.get()) && !attacker.hasEffect(DREAD.get()) || purged(target)) return;
        CORAL.get().infect(attacker, target);
        DREAD.get().infect(attacker, target);
    }
    private void infect(LivingEntity source, LivingEntity target) {
        var effect = source.getEffect(this);
        if (effect == null || immune(target) || target.getRandom().nextFloat() <= 0.5F) return;
        var active = target.getEffect(this);
        if (this == DREAD.get() && active != null && active.getAmplifier() > 0) effect = active;
        target.addEffect(new MobEffectInstance(this, Math.max(600, effect.getDuration()), effect.getAmplifier()));
    }
    private static void onDeath(LivingDeathEvent event) {
        LivingEntity entity = event.getEntity();
        if (entity.level().isClientSide || purged(entity)) return;
        if (entity.hasEffect(CORAL.get())) CORAL.get().release(entity);
        if (entity.hasEffect(DREAD.get())) DREAD.get().release(entity);
        else if (listed(entity, "dread_carriers") && !listed(entity, "demon_animals")
                && !EXCLUDED.contains(entity.level().dimension().location())) DREAD.get().cloud(entity);
    }
    private static final Set<ResourceLocation> EXCLUDED = Set.of(id("dreadlands"), id("omothol"), id("dark_realm"));
    private void release(LivingEntity entity) {
        if (entity.getRandom().nextFloat() > 0.1F && !ModuleOption.enabled("noPotionClouds")) {
            cloud(entity);
            return;
        }
        var source = entity.getEffect(this);
        if (source == null) return;
        var box = entity.getBoundingBox().inflate(6, 2, 6);
        for (var target : entity.level().getEntitiesOfClass(LivingEntity.class, box)) {
            double distance = entity.distanceToSqr(target);
            if (entity == target || distance >= 32 || !target.isAffectedByPotions() || immune(target)) continue;
            int duration = (int)((1 - Math.sqrt(distance) / 8) * source.getDuration() + 0.5);
            if (duration > 20) target.addEffect(new MobEffectInstance(this, duration, source.getAmplifier(),
                    source.isAmbient(), source.isVisible()));
        }
        entity.level().levelEvent(2002, entity.blockPosition(), getColor());
    }
    private void cloud(LivingEntity entity) {
        if (ModuleOption.enabled("noPotionClouds") || !entity.level().getEntitiesOfClass(AreaEffectCloud.class,
                entity.getBoundingBox().inflate(3)).isEmpty()) return;
        var cloud = new AreaEffectCloud(entity.level(), entity.getX(), entity.getY(), entity.getZ());
        cloud.addEffect(new MobEffectInstance(this, 600));
        cloud.setRadius(entity.getBbWidth());
        cloud.setDuration(100 + entity.getRandom().nextInt(100));
        cloud.setRadiusPerTick((3 - cloud.getRadius()) / cloud.getDuration());
        entity.level().addFreshEntity(cloud);
    }
}
