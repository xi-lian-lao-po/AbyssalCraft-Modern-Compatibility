package com.hp.compat.mod_abyssalcraft_modern_compat;

import java.util.*;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.*;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.TagKey;
import net.minecraft.world.damagesource.*;
import net.minecraft.world.effect.*;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.*;
import net.minecraft.world.item.alchemy.*;
import net.minecraft.world.level.biome.Biome;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.common.*;
import net.neoforged.neoforge.event.brewing.RegisterBrewingRecipesEvent;
import net.neoforged.neoforge.event.entity.living.*;
import net.neoforged.neoforge.event.entity.player.*;
import net.neoforged.neoforge.event.level.BlockEvent;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

final class Afflictions extends MobEffect {
    private static final DeferredRegister<MobEffect> EFFECTS = DeferredRegister.create(Registries.MOB_EFFECT, Catalog.NS);
    private static final DeferredRegister<Potion> POTIONS = DeferredRegister.create(Registries.POTION, Catalog.NS);
    private static final ResourceKey<Biome> PURGED = ResourceKey.create(Registries.BIOME, id("purged"));
    static final ResourceKey<DamageType> DREAD_DAMAGE = damage("dread"), ACID = damage("shoggoth_acid");
    static final ResourceKey<DamageType> CORAL_DAMAGE = damage("coralium"), ANTI_DAMAGE = damage("antimatter");
    static final ResourceKey<DamageType> SHADOW = damage("shadow");
    // 26.1.2 移除了 EffectCure，改用线程标记配合 MobEffectEvent.Remove 阻止牛奶清除珊瑚/恐惧瘟疫。
    private static final ThreadLocal<Boolean> CURING = new ThreadLocal<>();
    static final DeferredHolder<MobEffect, Afflictions> CORAL = EFFECTS.register("cplague", () -> new Afflictions(CORAL_DAMAGE, 0x00FFFF));
    static final DeferredHolder<MobEffect, Afflictions> DREAD = EFFECTS.register("dplague", () -> new Afflictions(DREAD_DAMAGE, 0xAD1313));
    static final DeferredHolder<MobEffect, Afflictions> ANTI = EFFECTS.register("antimatter", () -> new Afflictions(ANTI_DAMAGE, 0xFFFFFF));
    private static final Set<UUID> CORAL_PLAYERS = Set.of(UUID.fromString("a5d8abca-0979-4bb0-825a-f1ccda0b350b"),
            UUID.fromString("08f3211c-d425-47fd-afd8-f0e7f94152c4"));
    private static final Map<String, ModConfigSpec.ConfigValue<List<? extends String>>> LISTS = new HashMap<>();
    private static final Map<String, TagKey<EntityType<?>>> TYPES = new HashMap<>();
    private static final Set<Identifier> EXCLUDED = Set.of(id("dreadlands"), id("omothol"), id("dark_realm"));
    private final ResourceKey<DamageType> damage;

    private static Identifier id(String path) { return Identifier.fromNamespaceAndPath(Catalog.NS, path); }
    private static ResourceKey<DamageType> damage(String name) { return ResourceKey.create(Registries.DAMAGE_TYPE, id(name)); }

    private Afflictions(ResourceKey<DamageType> damage, int color) {
        super(MobEffectCategory.HARMFUL, color);
        this.damage = damage;
    }

    static void configure(ModConfigSpec.Builder config) {
        for (String name : List.of("dread_carriers", "dread_immunity", "coralium_carriers", "coralium_immunity",
                "antimatter_immunity", "omothol_entities", "demon_animals", "anti_entities", "shadow_entities")) {
            TYPES.put(name, TagKey.create(Registries.ENTITY_TYPE, id(name)));
            LISTS.put(name, config.defineListAllowEmpty(name, List.<String>of(),
                    value -> value instanceof String str && Identifier.tryParse(str) != null));
        }
    }

    static void register(IEventBus bus) {
        EFFECTS.register(bus);
        POTIONS.register(bus);
        var c = potion("cplague", "cplague", CORAL, 3600, 0);
        var cl = potion("cplague_long", "cplague", CORAL, 9600, 0);
        var d = potion("dplague", "dplague", DREAD, 3600, 0);
        var dl = potion("dplague_long", "dplague", DREAD, 9600, 0);
        var ds = potion("dplague_strong", "dplague", DREAD, 432, 1);
        potion("antimatter", "antimatter", ANTI, 3600, 0);
        potion("antimatter_long", "antimatter", ANTI, 9600, 0);
        NeoForge.EVENT_BUS.addListener((RegisterBrewingRecipesEvent event) -> {
            var builder = event.getBuilder();
            builder.addMix(Potions.AWKWARD, Materials.items.get("corflesh").get(), c);
            builder.addMix(Potions.AWKWARD, Materials.items.get("corbone").get(), c);
            builder.addMix(c, Items.REDSTONE, cl);
            builder.addMix(Potions.AWKWARD, Materials.items.get("dreadfragment").get(), d);
            builder.addMix(d, Items.REDSTONE, dl);
            builder.addMix(d, Items.GLOWSTONE_DUST, ds);
        });
        registerPurgeRules(NeoForge.EVENT_BUS);
        NeoForge.EVENT_BUS.addListener(Afflictions::onRemove);
        NeoForge.EVENT_BUS.addListener(Afflictions::onAttack);
        NeoForge.EVENT_BUS.addListener(Afflictions::onHurt);
        NeoForge.EVENT_BUS.addListener(Afflictions::onDeath);
    }

    // 仅供解药等受控途径清除对应瘟疫效果。
    static void cure(LivingEntity entity, boolean dread) {
        CURING.set(true);
        try {
            entity.removeEffect(dread ? DREAD : CORAL);
        } finally {
            CURING.remove();
        }
    }

    private static void onRemove(MobEffectEvent.Remove event) {
        var effect = event.getEffect();
        if (!effect.is(CORAL.getKey()) && !effect.is(DREAD.getKey())) return;
        if (Boolean.TRUE.equals(CURING.get())) return;
        // 阻止牛奶等调用 removeAllEffects 清除珊瑚/恐惧瘟疫，保留头盔等直接 removeEffect 的免疫移除。
        boolean fromClearAll = StackWalker.getInstance().walk(frames -> frames.anyMatch(
                frame -> frame.getClassName().equals("net.minecraft.world.entity.LivingEntity")
                        && frame.getMethodName().equals("removeAllEffects")));
        if (fromClearAll) event.setCanceled(true);
    }

    private static DeferredHolder<Potion, Potion> potion(String path, String key, Holder<MobEffect> effect, int duration, int level) {
        return POTIONS.register(path, () -> new Potion(key, new MobEffectInstance(effect, duration, level)));
    }

    static boolean coralPlayer(Player player) { return CORAL_PLAYERS.contains(player.getUUID()); }

    static boolean listed(LivingEntity e, String name) {
        if (name.equals("shadow_entities") && e instanceof Shoggoth mob && mob.variant() == 4) return true;
        if (CompatMessages.listed(name, e.getType()) || e.getType().builtInRegistryHolder().is(TYPES.get(name))) return true;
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

    private Holder<MobEffect> holder() {
        return this == CORAL.get() ? CORAL : this == DREAD.get() ? DREAD : ANTI;
    }

    @Override public boolean shouldApplyEffectTickThisTick(int duration, int amplifier) { return true; }

    @Override public boolean applyEffectTick(ServerLevel serverLevel, LivingEntity entity, int amplifier) {
        boolean dread = this == DREAD.get();
        if (this != ANTI.get() && entity.tickCount % (dread ? 100 : 200) == 0
                && entity.getRandom().nextFloat() > (dread ? 0.3F : 0.7F) && !purged(entity)) spread(entity, dread);
        if (dread && entity.tickCount % 100 == 0 && !SurfaceOres.DISABLE_DREAD_SPREAD.get()
                && (amplifier > 0 || AbyssalMobs.hardcore.get()))
            RitualTerrain.plague(serverLevel, entity.blockPosition());
        if (this != ANTI.get() && entity.tickCount % 200 == 0 && entity instanceof Player p)
            Knowledge.unlock(p, "misc", dread ? "dread_plague" : "coralium_plague");
        if (immune(entity) || protectedByArmor(entity)) return true;
        // 原作先取余再位移，高等级瘟疫会产生连续的伤害窗口。
        if (this == ANTI.get() || ((entity.tickCount % (dread ? 25 : 40)) >> amplifier) == 0) {
            var type = serverLevel.registryAccess().lookupOrThrow(Registries.DAMAGE_TYPE).getOrThrow(damage);
            boolean alive = entity.isAlive();
            if (entity.hurtServer(serverLevel, new DamageSource(type), this == ANTI.get() ? 5 : dread ? 1 : 2)
                    && this == ANTI.get() && alive && entity.isDeadOrDying()) Antimatter.convert(entity);
        }
        if (dread && entity instanceof Player p) p.causeFoodExhaustion(0.025F * (amplifier + 2));
        return true;
    }

    private static void registerPurgeRules(IEventBus bus) {
        bus.addListener((BabyEntitySpawnEvent event) -> {
            if (purged(event.getParentA())) event.setCanceled(true);
        });
        bus.addListener((AnimalTameEvent event) -> {
            if (event.getTamer() != null && purged(event.getTamer())) event.setCanceled(true);
        });
        bus.addListener((BonemealEvent event) -> {
            var level = event.getLevel();
            if (!level.getBiome(event.getPos()).is(PURGED)) return;
            if (!level.isClientSide() && event.getState().getBlock() instanceof net.minecraft.world.level.block.BonemealableBlock
                    && event.getStack().isStackable()) event.getStack().shrink(1);
            event.setCanceled(true);
        });
        bus.addListener((BlockEvent.BlockToolModificationEvent event) -> {
            if (event.getItemAbility() != ItemAbilities.HOE_TILL) return;
            var context = event.getContext();
            var level = context.getLevel();
            if (level.getBiome(event.getPos()).is(PURGED)) {
                if (!level.isClientSide() && !event.isSimulated() && event.getPlayer() != null)
                    event.getHeldItemStack().hurtAndBreak(1, event.getPlayer(), context.getHand().asEquipmentSlot());
                event.setCanceled(true);
            } else if (event.getState().is(Vegetation.block("dreadgrass")) || event.getState().is(Vegetation.block("dreadlandsdirt"))) {
                event.setFinalState(net.minecraft.world.level.block.Blocks.FARMLAND.defaultBlockState());
            }
        });
        bus.addListener((CanPlayerSleepEvent event) -> {
            if (event.getLevel().getBiome(event.getPos()).is(PURGED))
                event.setProblem(Player.BedSleepingProblem.OTHER_PROBLEM);
        });
        bus.addListener((PlayerSetSpawnEvent event) -> {
            var server = event.getEntity().level().getServer();
            if (server == null || event.getNewSpawn() == null) return;
            var level = server.getLevel(event.getSpawnLevel());
            if (level != null && level.getBiome(event.getNewSpawn()).is(PURGED)) event.setCanceled(true);
        });
    }

    private static boolean purged(LivingEntity entity) {
        return entity.level().getBiome(entity.blockPosition()).is(PURGED);
    }

    private void spread(LivingEntity from, boolean dread) {
        var self = holder();
        var source = from.getEffect(self);
        if (source == null) return;
        var box = from.getBoundingBox().inflate(dread ? 3 : 2);
        for (LivingEntity other : from.level().getEntitiesOfClass(LivingEntity.class, box)) {
            if (from == other || !other.getRandom().nextBoolean()) continue;
            var active = other.getEffect(self);
            int level = dread ? (active != null && (active.getAmplifier() > 0 || from.getRandom().nextInt(10) == 0) ? 1 : 0)
                    : source.getAmplifier();
            other.addEffect(new MobEffectInstance(self, Math.max(600, source.getDuration()), level));
        }
    }

    private static void onAttack(LivingIncomingDamageEvent event) {
        LivingEntity target = event.getEntity();
        if (target.level().isClientSide()) return;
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
            case "fission_burn", "fatal_rads" -> ModList.get().isLoaded("nuclearcraft");
            case "nuclearBlast", "digamma", "radiation" -> ModList.get().isLoaded("hbm");
            default -> false;
        };
    }

    private static void onHurt(LivingDamageEvent.Pre event) {
        var target = event.getEntity();
        if (target.level().isClientSide() || !(event.getSource().getEntity() instanceof LivingEntity attacker)) return;
        // 数据驱动 light_pierce 已对 #abyssalcraft:shadow_entities 生效，这里仅补足动态暗影变体（如暗影修格斯与 IMC 注册体）。
        if (event.getSource().getDirectEntity() == attacker && !target.getType().builtInRegistryHolder().is(TYPES.get("shadow_entities"))
                && listed(target, "shadow_entities")) {
            int pierce = EnchantmentsAC.level(attacker.getMainHandItem(), EnchantmentsAC.LIGHT);
            if (pierce > 0) event.setNewDamage(event.getNewDamage() + 2.5F * pierce
                    * (attacker instanceof Player player ? player.getAttackStrengthScale(0.5F) : 1));
        }
        if (!attacker.hasEffect(CORAL) && !attacker.hasEffect(DREAD) || purged(target)) return;
        CORAL.get().infect(attacker, target);
        DREAD.get().infect(attacker, target);
    }

    private void infect(LivingEntity source, LivingEntity target) {
        var self = holder();
        var effect = source.getEffect(self);
        if (effect == null || immune(target) || target.getRandom().nextFloat() <= 0.5F) return;
        var active = target.getEffect(self);
        if (this == DREAD.get() && active != null && active.getAmplifier() > 0) effect = active;
        target.addEffect(new MobEffectInstance(self, Math.max(600, effect.getDuration()), effect.getAmplifier()));
    }

    private static void onDeath(LivingDeathEvent event) {
        LivingEntity entity = event.getEntity();
        if (entity.level().isClientSide() || purged(entity)) return;
        if (entity.hasEffect(CORAL)) CORAL.get().release(entity);
        if (entity.hasEffect(DREAD)) DREAD.get().release(entity);
        else if (listed(entity, "dread_carriers") && !listed(entity, "demon_animals")
                && !EXCLUDED.contains(entity.level().dimension().identifier())) DREAD.get().cloud(entity);
    }

    private void release(LivingEntity entity) {
        if (entity.getRandom().nextFloat() > 0.1F && !ModuleOption.enabled("noPotionClouds")) {
            cloud(entity);
            return;
        }
        var self = holder();
        var source = entity.getEffect(self);
        if (source == null) return;
        var box = entity.getBoundingBox().inflate(6, 2, 6);
        for (var target : entity.level().getEntitiesOfClass(LivingEntity.class, box)) {
            double distance = entity.distanceToSqr(target);
            if (entity == target || distance >= 32 || !target.isAffectedByPotions() || immune(target)) continue;
            int duration = (int) ((1 - Math.sqrt(distance) / 8) * source.getDuration() + 0.5);
            if (duration > 20) target.addEffect(new MobEffectInstance(self, duration, source.getAmplifier(),
                    source.isAmbient(), source.isVisible()));
        }
        entity.level().levelEvent(2002, entity.blockPosition(), getColor());
    }

    private void cloud(LivingEntity entity) {
        if (ModuleOption.enabled("noPotionClouds") || !entity.level().getEntitiesOfClass(AreaEffectCloud.class,
                entity.getBoundingBox().inflate(3)).isEmpty()) return;
        var cloud = new AreaEffectCloud(entity.level(), entity.getX(), entity.getY(), entity.getZ());
        cloud.addEffect(new MobEffectInstance(holder(), 600));
        cloud.setRadius(entity.getBbWidth());
        cloud.setDuration(100 + entity.getRandom().nextInt(100));
        cloud.setRadiusPerTick((3 - cloud.getRadius()) / cloud.getDuration());
        entity.level().addFreshEntity(cloud);
    }
}
