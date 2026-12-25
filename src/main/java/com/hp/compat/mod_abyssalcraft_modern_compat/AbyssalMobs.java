package com.hp.compat.mod_abyssalcraft_modern_compat;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.world.Difficulty;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageType;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ambient.Bat;
import net.minecraft.world.entity.animal.Animal;
import net.minecraft.world.entity.monster.zombie.Zombie;
import net.minecraft.world.entity.npc.villager.Villager;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.SpawnEggItem;
import net.minecraft.world.level.levelgen.Heightmap;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.common.ModConfigSpec;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.BuildCreativeModeTabContentsEvent;
import net.neoforged.neoforge.event.entity.EntityAttributeCreationEvent;
import net.neoforged.neoforge.event.entity.RegisterSpawnPlacementsEvent;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

final class AbyssalMobs {
    private static final DeferredRegister<EntityType<?>> TYPES = DeferredRegister.create(Registries.ENTITY_TYPE, Catalog.NS);
    private static final DeferredRegister<SoundEvent> SOUNDS = DeferredRegister.create(Registries.SOUND_EVENT, Catalog.NS);
    private static final DeferredRegister<Item> EGGS = DeferredRegister.create(Registries.ITEM, Catalog.NS);
    // 记录刷怪蛋双层染色表，供客户端动态资源包生成 26.1.2 灰度蒙版贴图与着色。
    static final Map<String, int[]> EGG_COLORS = new LinkedHashMap<>();

    private static ResourceKey<EntityType<?>> entityKey(String id) {
        return ResourceKey.create(Registries.ENTITY_TYPE, Identifier.fromNamespaceAndPath(Catalog.NS, id));
    }

    private static void egg(String id, DeferredHolder<EntityType<?>, ? extends EntityType<?>> type, int bg, int fg) {
        String name = id + "_spawn_egg";
        EGG_COLORS.put(name, new int[]{bg, fg});
        EGGS.register(name, () -> new SpawnEggItem(Materials.itemProps(name).spawnEgg(type.get())));
    }

    static final DeferredHolder<EntityType<?>, EntityType<AbyssalZombie>> ZOMBIE = TYPES.register("abyssalzombie", () ->
            EntityType.Builder.of(AbyssalZombie::new, MobCategory.MONSTER).sized(0.6F, 1.8F)
                    .clientTrackingRange(5).updateInterval(3).build(entityKey("abyssalzombie")));
    static final DeferredHolder<EntityType<?>, EntityType<GatekeeperMinion>> MINION = TYPES.register("jzaharminion", () ->
            EntityType.Builder.of(GatekeeperMinion::new, MobCategory.MONSTER).sized(0.8F, 2.7F)
                    .clientTrackingRange(5).updateInterval(3).build(entityKey("jzaharminion")));
    static final DeferredHolder<EntityType<?>, EntityType<CoralSquid>> SQUID = TYPES.register("coraliumsquid", () ->
            EntityType.Builder.of(CoralSquid::new, MobCategory.WATER_CREATURE).sized(0.8F, 0.8F)
                    .clientTrackingRange(4).updateInterval(3).build(entityKey("coraliumsquid")));
    static final DeferredHolder<EntityType<?>, EntityType<GatekeeperForce.Hole>> BLACK_HOLE = TYPES.register("blackhole", () ->
            EntityType.Builder.<GatekeeperForce.Hole>of(GatekeeperForce.Hole::new, MobCategory.MISC).sized(2F, 2F)
                    .clientTrackingRange(4).updateInterval(10).build(entityKey("blackhole")));
    static final DeferredHolder<EntityType<?>, EntityType<GatekeeperForce.Implosion>> IMPLOSION = TYPES.register("implosion", () ->
            EntityType.Builder.<GatekeeperForce.Implosion>of(GatekeeperForce.Implosion::new, MobCategory.MISC).sized(2F, 2F)
                    .clientTrackingRange(4).updateInterval(10).build(entityKey("implosion")));
    static final DeferredHolder<EntityType<?>, EntityType<GatekeeperForce.Essence>> ESSENCE = TYPES.register("gatekeeperessence", () ->
            EntityType.Builder.<GatekeeperForce.Essence>of(GatekeeperForce.Essence::new, MobCategory.MISC).sized(0.25F, 0.25F)
                    .clientTrackingRange(4).updateInterval(10).build(entityKey("gatekeeperessence")));
    static final DeferredHolder<EntityType<?>, EntityType<SpiritItem>> SPIRIT = TYPES.register("spirititem", () ->
            EntityType.Builder.<SpiritItem>of(SpiritItem::new, MobCategory.MISC).sized(0.1F, 0.1F)
                    .clientTrackingRange(4).updateInterval(10).build(entityKey("spirititem")));
    static final DeferredHolder<EntityType<?>, EntityType<CoralSquid.Ink>> INK = TYPES.register("inkprojectile", () ->
            EntityType.Builder.<CoralSquid.Ink>of(CoralSquid.Ink::new, MobCategory.MISC).sized(0.25F, 0.25F)
                    .clientTrackingRange(4).updateInterval(10).build(entityKey("inkprojectile")));
    static final DeferredHolder<EntityType<?>, EntityType<DreadedCharge>> CHARGE = TYPES.register("dreadedcharge", () ->
            EntityType.Builder.<DreadedCharge>of(DreadedCharge::new, MobCategory.MISC).sized(1, 1)
                    .clientTrackingRange(4).updateInterval(10).build(entityKey("dreadedcharge")));
    static final DeferredHolder<EntityType<?>, EntityType<DarkOffspring>> OFFSPRING = TYPES.register("shuboffspring", () ->
            EntityType.Builder.<DarkOffspring>of(DarkOffspring::new, MobCategory.MONSTER).sized(1F, 2.9F)
                    .clientTrackingRange(5).updateInterval(3).build(entityKey("shuboffspring")));
    static final DeferredHolder<EntityType<?>, EntityType<Shoggoth>> SHOGGOTH = TYPES.register("lessershoggoth", () ->
            EntityType.Builder.<Shoggoth>of(Shoggoth::new, MobCategory.MONSTER).sized(1.8F, 2.6F)
                    .clientTrackingRange(5).updateInterval(3).build(entityKey("lessershoggoth")));
    static final DeferredHolder<EntityType<?>, EntityType<AbyssDragon.Spectral>> SPECTRAL = TYPES.register("dragonminion", () ->
            EntityType.Builder.<AbyssDragon.Spectral>of(AbyssDragon.Spectral::new, MobCategory.MONSTER).fireImmune().sized(8F, 3F)
                    .clientTrackingRange(5).updateInterval(3).build(entityKey("dragonminion")));
    static final DeferredHolder<EntityType<?>, EntityType<AbyssDragon.Asorah>> ASORAH = TYPES.register("dragonboss", () ->
            EntityType.Builder.<AbyssDragon.Asorah>of(AbyssDragon.Asorah::new, MobCategory.MONSTER).fireImmune().sized(24F, 12F)
                    .clientTrackingRange(5).updateInterval(3).build(entityKey("dragonboss")));
    static final DeferredHolder<EntityType<?>, EntityType<Jzahar>> JZAHAR = TYPES.register("jzahar", () ->
            EntityType.Builder.<Jzahar>of(Jzahar::new, MobCategory.MONSTER).fireImmune().sized(1.5F, 5.7F)
                    .clientTrackingRange(5).updateInterval(3).build(entityKey("jzahar")));
    static final DeferredHolder<EntityType<?>, EntityType<Antimatter.Flying>> ANTI_BAT = TYPES.register("antibat", () ->
            EntityType.Builder.<Antimatter.Flying>of(Antimatter.Flying::new, MobCategory.AMBIENT).sized(.5F, .9F)
                    .clientTrackingRange(5).updateInterval(3).build(entityKey("antibat")));
    static final DeferredHolder<EntityType<?>, EntityType<Antimatter.Hen>> ANTI_CHICKEN = TYPES.register("antichicken", () ->
            EntityType.Builder.<Antimatter.Hen>of(Antimatter.Hen::new, MobCategory.CREATURE).sized(.3F, .7F)
                    .clientTrackingRange(5).updateInterval(3).build(entityKey("antichicken")));
    static final DeferredHolder<EntityType<?>, EntityType<Antimatter.Bovine>> ANTI_COW = TYPES.register("anticow", () ->
            EntityType.Builder.<Antimatter.Bovine>of(Antimatter.Bovine::new, MobCategory.CREATURE).sized(.9F, 1.3F)
                    .clientTrackingRange(5).updateInterval(3).build(entityKey("anticow")));
    static final DeferredHolder<EntityType<?>, EntityType<Antimatter.Swine>> ANTI_PIG = TYPES.register("antipig", () ->
            EntityType.Builder.<Antimatter.Swine>of(Antimatter.Swine::new, MobCategory.CREATURE).sized(.9F, .9F)
                    .clientTrackingRange(5).updateInterval(3).build(entityKey("antipig")));
    static final DeferredHolder<EntityType<?>, EntityType<AntiFighter.Mirror>> ANTI_PLAYER = TYPES.register("antiplayer", () ->
            EntityType.Builder.<AntiFighter.Mirror>of(AntiFighter.Mirror::new, MobCategory.MONSTER).sized(.6F, 1.8F)
                    .clientTrackingRange(5).updateInterval(3).build(entityKey("antiplayer")));
    static final DeferredHolder<EntityType<?>, EntityType<AntiFighter.Archer>> ANTI_SKELETON = TYPES.register("antiskeleton", () ->
            EntityType.Builder.<AntiFighter.Archer>of(AntiFighter.Archer::new, MobCategory.MONSTER).sized(.6F, 1.8F)
                    .ridingOffset(-.35F).clientTrackingRange(5).updateInterval(3).build(entityKey("antiskeleton")));
    static final DeferredHolder<EntityType<?>, EntityType<AntiSpider>> ANTI_SPIDER = TYPES.register("antispider", () ->
            EntityType.Builder.<AntiSpider>of(AntiSpider::new, MobCategory.MONSTER).sized(1.4F, .9F)
                    .clientTrackingRange(5).updateInterval(3).build(entityKey("antispider")));
    static final DeferredHolder<EntityType<?>, EntityType<AntiCreeper>> ANTI_CREEPER = TYPES.register("anticreeper", () ->
            EntityType.Builder.<AntiCreeper>of(AntiCreeper::new, MobCategory.MONSTER).sized(.6F, 1.8F)
                    .clientTrackingRange(5).updateInterval(3).build(entityKey("anticreeper")));
    static final DeferredHolder<EntityType<?>, EntityType<AntiUndead.Husk>> ANTI_ZOMBIE = TYPES.register("antizombie", () ->
            EntityType.Builder.<AntiUndead.Husk>of(AntiUndead.Husk::new, MobCategory.MONSTER).sized(.6F, 1.8F)
                    .clientTrackingRange(5).updateInterval(3).build(entityKey("antizombie")));
    static final DeferredHolder<EntityType<?>, EntityType<AntiUndead.Abyssal>> ANTI_ABYSSALZOMBIE = TYPES.register("antiabyssalzombie", () ->
            EntityType.Builder.<AntiUndead.Abyssal>of(AntiUndead.Abyssal::new, MobCategory.MONSTER).sized(.6F, 1.8F)
                    .clientTrackingRange(5).updateInterval(3).build(entityKey("antiabyssalzombie")));
    static final DeferredHolder<EntityType<?>, EntityType<AntiUndead.Ghoul>> ANTI_GHOUL = TYPES.register("antighoul", () ->
            EntityType.Builder.<AntiUndead.Ghoul>of(AntiUndead.Ghoul::new, MobCategory.MONSTER).sized(1F, 3F)
                    .clientTrackingRange(5).updateInterval(3).build(entityKey("antighoul")));
    static final DeferredHolder<EntityType<?>, EntityType<AcidSpit>> ACID = TYPES.register("acidprojectile", () ->
            EntityType.Builder.<AcidSpit>of(AcidSpit::new, MobCategory.MISC).sized(.25F, .25F)
                    .clientTrackingRange(4).updateInterval(10).build(entityKey("acidprojectile")));
    static final DeferredHolder<EntityType<?>, EntityType<DreadSlug>> SLUG = TYPES.register("dreadslug", () ->
            EntityType.Builder.<DreadSlug>of(DreadSlug::new, MobCategory.MISC).sized(.25F, .25F)
                    .clientTrackingRange(4).updateInterval(10).build(entityKey("dreadslug")));
    static final DeferredHolder<EntityType<?>, EntityType<DreadSpawn>> DREAD_SPAWN = TYPES.register("dreadspawn", () ->
            EntityType.Builder.of(DreadSpawn::new, MobCategory.MONSTER).sized(0.6F, 0.6F).fireImmune()
                    .clientTrackingRange(5).updateInterval(3).build(entityKey("dreadspawn")));
    static final DeferredHolder<EntityType<?>, EntityType<DreadSpawn>> GREATER = TYPES.register("greaterdreadspawn", () ->
            EntityType.Builder.of(DreadSpawn::new, MobCategory.MONSTER).sized(1.2F, 1.2F).fireImmune()
                    .clientTrackingRange(5).updateInterval(3).build(entityKey("greaterdreadspawn")));
    static final DeferredHolder<EntityType<?>, EntityType<DreadSpawn>> BEAST = TYPES.register("lesserdreadbeast", () ->
            EntityType.Builder.of(DreadSpawn::new, MobCategory.MONSTER).sized(1.8F, 1.8F).fireImmune()
                    .clientTrackingRange(5).updateInterval(3).build(entityKey("lesserdreadbeast")));
    static final DeferredHolder<EntityType<?>, EntityType<DreadServant.Fist>> FIST = TYPES.register("chagarothfist", () ->
            EntityType.Builder.of(DreadServant.Fist::new, MobCategory.MONSTER).sized(.6F, 1.8F).fireImmune()
                    .clientTrackingRange(5).updateInterval(3).build(entityKey("chagarothfist")));
    static final DeferredHolder<EntityType<?>, EntityType<DreadServant.Spawn>> SPAWN = TYPES.register("chagarothspawn", () ->
            EntityType.Builder.of(DreadServant.Spawn::new, MobCategory.MONSTER).sized(.6F, .6F).fireImmune()
                    .clientTrackingRange(5).updateInterval(3).build(entityKey("chagarothspawn")));
    static final DeferredHolder<EntityType<?>, EntityType<Dreadguard>> GUARD = TYPES.register("dreadguard", () ->
            EntityType.Builder.of(Dreadguard::new, MobCategory.MONSTER).sized(1, 3).fireImmune()
                    .clientTrackingRange(5).updateInterval(3).build(entityKey("dreadguard")));
    static final DeferredHolder<EntityType<?>, EntityType<Chagaroth>> CHAGAROTH = TYPES.register("chagaroth", () ->
            EntityType.Builder.of(Chagaroth::new, MobCategory.MONSTER).sized(2.25F, 4.5F).fireImmune()
                    .clientTrackingRange(5).updateInterval(3).build(entityKey("chagaroth")));
    static final DeferredHolder<EntityType<?>, EntityType<Sacthoth>> SACTHOTH = TYPES.register("shadowboss", () ->
            EntityType.Builder.of(Sacthoth::new, MobCategory.MONSTER).sized(1.2F, 3.8F).fireImmune()
                    .clientTrackingRange(5).updateInterval(3).build(entityKey("shadowboss")));
    static final DeferredHolder<EntityType<?>, EntityType<SkeletonGoliath>> GOLIATH = TYPES.register("gskeleton", () ->
            EntityType.Builder.of(SkeletonGoliath::new, MobCategory.MONSTER).sized(1, 4.5F)
                    .clientTrackingRange(5).updateInterval(3).build(entityKey("gskeleton")));
    static final DeferredHolder<EntityType<?>, EntityType<DepthsGhoul>> DEPTHS = TYPES.register("depthsghoul", () ->
            EntityType.Builder.of(DepthsGhoul::new, MobCategory.MONSTER).sized(1, 3)
                    .clientTrackingRange(5).updateInterval(3).build(entityKey("depthsghoul")));
    static final DeferredHolder<SoundEvent, SoundEvent> PETE = sound("ghoul.pete.idle"), WILSON = sound("ghoul.wilson.idle"),
            ORANGE = sound("ghoul.orange.idle");
    static final DeferredHolder<EntityType<?>, EntityType<OmotholGhoul>> GHOUL = TYPES.register("omotholghoul", () ->
            EntityType.Builder.of(OmotholGhoul::new, MobCategory.MONSTER).sized(1.3F, 3.7F).fireImmune()
                    .clientTrackingRange(5).updateInterval(3).build(entityKey("omotholghoul")));
    static final DeferredHolder<SoundEvent, SoundEvent> GHOUL_IDLE = sound("ghoul.normal.idle"),
            GHOUL_HIT = sound("ghoul.hit"), GHOUL_DEATH = sound("ghoul.death");
    static final DeferredHolder<EntityType<?>, EntityType<Remnant>> REMNANT = TYPES.register("remnant", () ->
            EntityType.Builder.of(Remnant::new, MobCategory.MONSTER).sized(0.6F, 1.95F)
                    .clientTrackingRange(5).updateInterval(3).build(entityKey("remnant")));
    static final java.util.List<DeferredHolder<SoundEvent, SoundEvent>> RITUAL_CHANTS = java.util.List.of(
            sound("chant.cthulhu"),
            sound("chant.yog_sothoth_1"),
            sound("chant.yog_sothoth_2"),
            sound("chant.hastur_1"),
            sound("chant.hastur_2"),
            sound("chant.sleeping"),
            sound("chant.cthugha"));
    static final DeferredHolder<SoundEvent, SoundEvent> SCREAM = sound("remnant.scream"), YES = sound("remnant.yes"),
            NO = sound("remnant.no"), CHANT = sound("remnant.priest.chant"), SHADOW_DEATH = sound("shadow.death");
    static final DeferredHolder<EntityType<?>, EntityType<Golem.Abyssal>> ABY_GOLEM = TYPES.register("abygolem", () ->
            EntityType.Builder.of(Golem.Abyssal::new, MobCategory.CREATURE).sized(.6F, 1.8F)
                    .clientTrackingRange(5).updateInterval(3).build(entityKey("abygolem")));
    static final DeferredHolder<EntityType<?>, EntityType<Golem.Dreaded>> DREAD_GOLEM = TYPES.register("dreadgolem", () ->
            EntityType.Builder.of(Golem.Dreaded::new, MobCategory.MONSTER).sized(.6F, 1.8F).fireImmune()
                    .clientTrackingRange(5).updateInterval(3).build(entityKey("dreadgolem")));
    static final DeferredHolder<EntityType<?>, EntityType<Golem.Dreadling>> DREADLING = TYPES.register("dreadling", () ->
            EntityType.Builder.of(Golem.Dreadling::new, MobCategory.MONSTER).sized(.8F, 1.5F).fireImmune()
                    .clientTrackingRange(5).updateInterval(3).build(entityKey("dreadling")));
    static final DeferredHolder<SoundEvent, SoundEvent> GOLEM_IDLE = sound("golem.idle"), GOLEM_HIT = sound("golem.hit"),
            GOLEM_DEATH = sound("golem.death");
    static final DeferredHolder<SoundEvent, SoundEvent> SPAWN_IDLE = sound("dreadspawn.idle"), SPAWN_HIT = sound("dreadspawn.hit"),
            SPAWN_DEATH = sound("dreadspawn.death");
    static final DeferredHolder<SoundEvent, SoundEvent> GUARD_IDLE = sound("dreadguard.idle"), GUARD_HIT = sound("dreadguard.hit"),
            GUARD_DEATH = sound("dreadguard.death"), GUARD_SPEW = sound("dreadguard.barf");
    static final DeferredHolder<SoundEvent, SoundEvent> BOSS_DEATH = sound("sacthoth.death");
    static final DeferredHolder<SoundEvent, SoundEvent> SHADOW_HIT = sound("shadow.hit");
    static final java.util.Map<String, DeferredHolder<EntityType<?>, EntityType<WarpedAnimal>>> ANIMALS = new java.util.LinkedHashMap<>();
    static final java.util.Map<ShadowMob.Form, DeferredHolder<EntityType<?>, EntityType<ShadowMob>>> SHADOWS =
            new java.util.EnumMap<>(ShadowMob.Form.class);
    static final DeferredHolder<SoundEvent, SoundEvent> IDLE = sound("abyssalzombie.idle");
    static final DeferredHolder<SoundEvent, SoundEvent> HIT = sound("abyssalzombie.hit");
    static final DeferredHolder<SoundEvent, SoundEvent> DEATH = sound("abyssalzombie.death");
    static final ResourceKey<DamageType> PIERCING = ResourceKey.create(Registries.DAMAGE_TYPE,
            Identifier.fromNamespaceAndPath(Catalog.NS, "hardcore_hit"));
    static ModConfigSpec.IntValue offspringWeight;
    static ModConfigSpec.BooleanValue antiLoot;
    static final DeferredHolder<SoundEvent, SoundEvent> JZ_CHARGE = sound("jzahar.charge");
    static final DeferredHolder<SoundEvent, SoundEvent> JZ_BLAST = sound("jzahar.blast");
    static final DeferredHolder<SoundEvent, SoundEvent> JZ_SHOUT = sound("jzahar.shout");
    static final DeferredHolder<SoundEvent, SoundEvent> JZ_EARTHQUAKE = sound("jzahar.earthquake");
    static final DeferredHolder<SoundEvent, SoundEvent> JZ_IMPLOSION = sound("jzahar.implosion");
    static final DeferredHolder<SoundEvent, SoundEvent> JZ_BLACK_HOLE = sound("jzahar.black_hole");
    static final DeferredHolder<SoundEvent, SoundEvent> SHOG_IDLE = sound("shoggoth.idle");
    static final DeferredHolder<SoundEvent, SoundEvent> SHOG_HIT = sound("shoggoth.hit");
    static final DeferredHolder<SoundEvent, SoundEvent> SHOG_DEATH = sound("shoggoth.death");
    static final DeferredHolder<SoundEvent, SoundEvent> SHOG_STEP = sound("shoggoth.step");
    static final DeferredHolder<SoundEvent, SoundEvent> SHOG_SHOOT = sound("shoggoth.shoot");
    static final DeferredHolder<SoundEvent, SoundEvent> SHOG_CONSUME = sound("shoggoth.consume");
    static final DeferredHolder<SoundEvent, SoundEvent> SHOG_BIRTH = sound("shoggoth.birth");
    static final DeferredHolder<SoundEvent, SoundEvent> ANTI_HIT = sound("antiplayer.hurt");
    static ModConfigSpec.BooleanValue hardcore, infect, dictionary, ghoulDictionary;
    static ModConfigSpec.DoubleValue amplifier;
    static ModConfigSpec.ConfigValue<List<? extends String>> blacklist;

    private static DeferredHolder<SoundEvent, SoundEvent> sound(String key) {
        return SOUNDS.register(key, () -> SoundEvent.createVariableRangeEvent(Identifier.fromNamespaceAndPath(Catalog.NS, key)));
    }

    static void configure(ModConfigSpec.Builder cfg) {
        hardcore = cfg.define("hardcoreMode", false);
        AbyssDragon.configure(cfg);
        Jzahar.configure(cfg);
        Shoggoth.configure(cfg);
        offspringWeight = cfg.defineInRange("darkOffspringSpawnWeight", 5, 0, 50);
        antiLoot = cfg.define("antiPlayersPickupLoot", true);
        GatekeeperMinion.configure(cfg);
        ShadowMob.configure(cfg);
        OmotholGhoul.configure(cfg);
        SkeletonGoliath.configure(cfg);
        Sacthoth.configure(cfg);
        Chagaroth.configure(cfg);
        Dreadguard.configure(cfg);
        DreadServant.configure(cfg);
        DreadSpawn.configure(cfg);
        WarpedAnimal.configure(cfg);
        infect = cfg.define("shouldInfect", false);
        ghoulDictionary = cfg.define("depthsGhoulBiomeDictSpawn", true);
        dictionary = cfg.define("abyssalZombieBiomeDictSpawn", true);
        amplifier = cfg.defineInRange("damageAmpl", 1.0, 1.0, 10.0);
        SpiritRoute.blacklist = cfg.defineListAllowEmpty("itemTransportBlacklist", List.<String>of(),
                v -> v instanceof String s && Identifier.tryParse(s) != null);
        DimensionalCage.blacklist = cfg.defineListAllowEmpty("interdimensionalCageBlacklist", List.<String>of(),
                v -> v instanceof String s && Identifier.tryParse(s) != null);
        blacklist = cfg.defineListAllowEmpty("mobItemPickupBlacklist", List.of("minecraft:rotten_flesh", "minecraft:bone",
                "abyssalcraft:antiflesh", "abyssalcraft:corflesh", "abyssalcraft:anticorflesh"),
                v -> v instanceof String s && Identifier.tryParse(s) != null);
    }

    static void register(IEventBus bus) {
        egg("abyssalzombie", ZOMBIE, 0x36A880, 0x052824);
        egg("remnant", REMNANT, 0x133133, 0x342122);
        egg("jzaharminion", MINION, 0x133133, 0x342122);
        RealmEvents.register(NeoForge.EVENT_BUS);
        NeoForge.EVENT_BUS.addListener(EventPriority.LOWEST, WarpedAnimal::death);
        for (var species : WarpedAnimal.Species.values()) for (boolean demon : new boolean[]{false, true}) {
            String animal = species.id(demon);
            float width = species == WarpedAnimal.Species.CHICKEN ? .3F : .9F;
            float height = switch (species) { case PIG -> .9F; case CHICKEN -> .7F; default -> 1.3F; };
            var type = TYPES.register(animal, () -> EntityType.Builder.<WarpedAnimal>of(
                    (entity, level) -> demon ? new WarpedAnimal(entity, level, species, true)
                            : new WarpedAnimal.Evil(entity, level, species), MobCategory.MONSTER)
                    .sized(width, height).fireImmune().clientTrackingRange(5).updateInterval(3).build(entityKey(animal)));
            ANIMALS.put(animal, type);
            int[] colors = switch (species) {
                case PIG -> new int[]{15771042, 14377823};
                case COW -> new int[]{4470310, 10592673};
                case CHICKEN -> new int[]{10592673, 16711680};
                case SHEEP -> new int[]{15198183, 16758197};
            };
            egg(animal, type, colors[0], colors[1]);
            bus.addListener((EntityAttributeCreationEvent e) -> e.put(type.get(), species.attributes().build()));
            bus.addListener((RegisterSpawnPlacementsEvent e) -> e.register(type.get(), SpawnPlacementTypes.ON_GROUND,
                    Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, Monster::checkMonsterSpawnRules, RegisterSpawnPlacementsEvent.Operation.REPLACE));
        }
        for (var form : ShadowMob.Form.values()) {
            var type = TYPES.register(form.id, () -> EntityType.Builder.<ShadowMob>of(
                    (entity, world) -> new ShadowMob(entity, world, form), MobCategory.MONSTER)
                    .sized(form.width, form.height).fireImmune().clientTrackingRange(5).updateInterval(3)
                    .build(entityKey(form.id)));
            SHADOWS.put(form, type);
            egg(form.id, type, 0, 0xffffff);
        }
        bus.addListener((EntityAttributeCreationEvent event) ->
                SHADOWS.forEach((form, type) -> event.put(type.get(), form.attributes().build())));
        bus.addListener((RegisterSpawnPlacementsEvent event) -> SHADOWS.values().forEach(type ->
                event.register(type.get(), SpawnPlacementTypes.ON_GROUND, Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,
                        Monster::checkMonsterSpawnRules, RegisterSpawnPlacementsEvent.Operation.REPLACE)));
        egg("omotholghoul", GHOUL, 0x133133, 0x342122);
        bus.addListener((EntityAttributeCreationEvent e) -> e.put(GHOUL.get(), OmotholGhoul.attributes().build()));
        bus.addListener((RegisterSpawnPlacementsEvent e) -> e.register(GHOUL.get(), SpawnPlacementTypes.ON_GROUND,
                Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, Monster::checkMonsterSpawnRules,
                RegisterSpawnPlacementsEvent.Operation.REPLACE));
        egg("depthsghoul", DEPTHS, 0x36A880, 0x012626);
        bus.addListener((EntityAttributeCreationEvent e) -> e.put(DEPTHS.get(), DepthsGhoul.attributes().build()));
        bus.addListener((RegisterSpawnPlacementsEvent e) -> e.register(DEPTHS.get(), SpawnPlacementTypes.ON_GROUND,
                Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, Monster::checkMonsterSpawnRules,
                RegisterSpawnPlacementsEvent.Operation.REPLACE));
        egg("abygolem", ABY_GOLEM, 0x8A00E6, 0x6100A1);
        bus.addListener((EntityAttributeCreationEvent e) -> e.put(ABY_GOLEM.get(), Golem.attributes(false).build()));
        bus.addListener((RegisterSpawnPlacementsEvent e) -> e.register(ABY_GOLEM.get(), SpawnPlacementTypes.ON_GROUND,
                Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, Monster::checkMonsterSpawnRules, RegisterSpawnPlacementsEvent.Operation.REPLACE));
        egg("dreadgolem", DREAD_GOLEM, 0xE60000, 0xCC0000);
        bus.addListener((EntityAttributeCreationEvent e) -> e.put(DREAD_GOLEM.get(), Golem.attributes(false).build()));
        bus.addListener((RegisterSpawnPlacementsEvent e) -> e.register(DREAD_GOLEM.get(), SpawnPlacementTypes.ON_GROUND,
                Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, Monster::checkMonsterSpawnRules, RegisterSpawnPlacementsEvent.Operation.REPLACE));
        egg("dreadling", DREADLING, 0xE60000, 0xCC0000);
        bus.addListener((EntityAttributeCreationEvent e) -> e.put(DREADLING.get(), Golem.attributes(true).build()));
        bus.addListener((RegisterSpawnPlacementsEvent e) -> e.register(DREADLING.get(), SpawnPlacementTypes.ON_GROUND,
                Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, Monster::checkMonsterSpawnRules, RegisterSpawnPlacementsEvent.Operation.REPLACE));
        egg("shuboffspring", OFFSPRING, 0x2B2929, 0x211F1D);
        bus.addListener((EntityAttributeCreationEvent e) -> e.put(OFFSPRING.get(), Monster.createMonsterAttributes().add(Attributes.MAX_HEALTH, 40).add(Attributes.ATTACK_DAMAGE, 4).build()));
        bus.addListener((RegisterSpawnPlacementsEvent e) -> e.register(OFFSPRING.get(), SpawnPlacementTypes.ON_GROUND,
                Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, Monster::checkMonsterSpawnRules, RegisterSpawnPlacementsEvent.Operation.REPLACE));
        egg("lessershoggoth", SHOGGOTH, 0x133133, 0x342122);
        bus.addListener((EntityAttributeCreationEvent e) -> e.put(SHOGGOTH.get(), Shoggoth.attributes().build()));
        bus.addListener((RegisterSpawnPlacementsEvent e) -> e.register(SHOGGOTH.get(), SpawnPlacementTypes.ON_GROUND,
                Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, Monster::checkMonsterSpawnRules, RegisterSpawnPlacementsEvent.Operation.REPLACE));
        egg("dragonminion", SPECTRAL, 0x433434, 0x344344);
        bus.addListener((EntityAttributeCreationEvent e) -> e.put(SPECTRAL.get(), AbyssDragon.attributes(false).build()));
        bus.addListener((RegisterSpawnPlacementsEvent e) -> e.register(SPECTRAL.get(), SpawnPlacementTypes.ON_GROUND,
                Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, Monster::checkMonsterSpawnRules, RegisterSpawnPlacementsEvent.Operation.REPLACE));
        egg("dragonboss", ASORAH, 0x476767, 0x768833);
        bus.addListener((EntityAttributeCreationEvent e) -> e.put(ASORAH.get(), AbyssDragon.attributes(true).build()));
        bus.addListener((RegisterSpawnPlacementsEvent e) -> e.register(ASORAH.get(), SpawnPlacementTypes.ON_GROUND,
                Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, Monster::checkMonsterSpawnRules, RegisterSpawnPlacementsEvent.Operation.REPLACE));
        egg("jzahar", JZAHAR, 0x133133, 0x342122);
        bus.addListener((EntityAttributeCreationEvent e) -> e.put(JZAHAR.get(), Jzahar.attributes().build()));
        bus.addListener((RegisterSpawnPlacementsEvent e) -> e.register(JZAHAR.get(), SpawnPlacementTypes.ON_GROUND,
                Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, Monster::checkMonsterSpawnRules, RegisterSpawnPlacementsEvent.Operation.REPLACE));
        egg("antibat", ANTI_BAT, 0xFFFFFF, 0xFFFFFF);
        bus.addListener((EntityAttributeCreationEvent e) -> e.put(ANTI_BAT.get(), Bat.createAttributes().add(Attributes.MAX_HEALTH, 12).build()));
        bus.addListener((RegisterSpawnPlacementsEvent e) -> e.register(ANTI_BAT.get(), SpawnPlacementTypes.ON_GROUND,
                Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, (t,w,r,p,s) -> Bat.checkBatSpawnRules(EntityType.BAT,w,r,p,s), RegisterSpawnPlacementsEvent.Operation.REPLACE));
        egg("antichicken", ANTI_CHICKEN, 0xFFFFFF, 0xFFFFFF);
        bus.addListener((EntityAttributeCreationEvent e) -> e.put(ANTI_CHICKEN.get(), Mob.createMobAttributes().add(Attributes.MAX_HEALTH, 8).add(Attributes.MOVEMENT_SPEED, .25).build()));
        bus.addListener((RegisterSpawnPlacementsEvent e) -> e.register(ANTI_CHICKEN.get(), SpawnPlacementTypes.ON_GROUND,
                Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, Animal::checkAnimalSpawnRules, RegisterSpawnPlacementsEvent.Operation.REPLACE));
        egg("anticow", ANTI_COW, 0xFFFFFF, 0xFFFFFF);
        bus.addListener((EntityAttributeCreationEvent e) -> e.put(ANTI_COW.get(), Mob.createMobAttributes().add(Attributes.MAX_HEALTH, 20).add(Attributes.MOVEMENT_SPEED, .2F).build()));
        bus.addListener((RegisterSpawnPlacementsEvent e) -> e.register(ANTI_COW.get(), SpawnPlacementTypes.ON_GROUND,
                Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, Animal::checkAnimalSpawnRules, RegisterSpawnPlacementsEvent.Operation.REPLACE));
        egg("antipig", ANTI_PIG, 0xFFFFFF, 0xFFFFFF);
        bus.addListener((EntityAttributeCreationEvent e) -> e.put(ANTI_PIG.get(), Mob.createMobAttributes().add(Attributes.MAX_HEALTH, 20).add(Attributes.MOVEMENT_SPEED, .25).build()));
        bus.addListener((RegisterSpawnPlacementsEvent e) -> e.register(ANTI_PIG.get(), SpawnPlacementTypes.ON_GROUND,
                Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, Animal::checkAnimalSpawnRules, RegisterSpawnPlacementsEvent.Operation.REPLACE));
        egg("antiplayer", ANTI_PLAYER, 0xFFFFFF, 0xFFFFFF);
        bus.addListener((EntityAttributeCreationEvent e) -> e.put(ANTI_PLAYER.get(), Monster.createMonsterAttributes().add(Attributes.MAX_HEALTH, 40).build()));
        bus.addListener((RegisterSpawnPlacementsEvent e) -> e.register(ANTI_PLAYER.get(), SpawnPlacementTypes.ON_GROUND,
                Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, Monster::checkMonsterSpawnRules, RegisterSpawnPlacementsEvent.Operation.REPLACE));
        egg("antiskeleton", ANTI_SKELETON, 0xFFFFFF, 0xFFFFFF);
        bus.addListener((EntityAttributeCreationEvent e) -> e.put(ANTI_SKELETON.get(), Monster.createMonsterAttributes().add(Attributes.MAX_HEALTH, 40).add(Attributes.MOVEMENT_SPEED, .25).build()));
        bus.addListener((RegisterSpawnPlacementsEvent e) -> e.register(ANTI_SKELETON.get(), SpawnPlacementTypes.ON_GROUND,
                Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, Monster::checkMonsterSpawnRules, RegisterSpawnPlacementsEvent.Operation.REPLACE));
        egg("antispider", ANTI_SPIDER, 0xFFFFFF, 0xFFFFFF);
        bus.addListener((EntityAttributeCreationEvent e) -> e.put(ANTI_SPIDER.get(), Monster.createMonsterAttributes().add(Attributes.MAX_HEALTH, 32).add(Attributes.MOVEMENT_SPEED, .3F).build()));
        bus.addListener((RegisterSpawnPlacementsEvent e) -> e.register(ANTI_SPIDER.get(), SpawnPlacementTypes.ON_GROUND,
                Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, Monster::checkMonsterSpawnRules, RegisterSpawnPlacementsEvent.Operation.REPLACE));
        egg("anticreeper", ANTI_CREEPER, 0xFFFFFF, 0xFFFFFF);
        bus.addListener((EntityAttributeCreationEvent e) -> e.put(ANTI_CREEPER.get(), Monster.createMonsterAttributes().add(Attributes.MAX_HEALTH, 40).add(Attributes.MOVEMENT_SPEED, .25).build()));
        bus.addListener((RegisterSpawnPlacementsEvent e) -> e.register(ANTI_CREEPER.get(), SpawnPlacementTypes.ON_GROUND,
                Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, Monster::checkMonsterSpawnRules, RegisterSpawnPlacementsEvent.Operation.REPLACE));
        egg("antizombie", ANTI_ZOMBIE, 0xFFFFFF, 0xFFFFFF);
        bus.addListener((EntityAttributeCreationEvent e) -> e.put(ANTI_ZOMBIE.get(), AntiUndead.Husk.attributes().build()));
        bus.addListener((RegisterSpawnPlacementsEvent e) -> e.register(ANTI_ZOMBIE.get(), SpawnPlacementTypes.ON_GROUND,
                Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, Monster::checkMonsterSpawnRules, RegisterSpawnPlacementsEvent.Operation.REPLACE));
        egg("antiabyssalzombie", ANTI_ABYSSALZOMBIE, 0xFFFFFF, 0xFFFFFF);
        bus.addListener((EntityAttributeCreationEvent e) -> e.put(ANTI_ABYSSALZOMBIE.get(), AbyssalZombie.attributes().add(Attributes.MAX_HEALTH, 50).build()));
        bus.addListener((RegisterSpawnPlacementsEvent e) -> e.register(ANTI_ABYSSALZOMBIE.get(), SpawnPlacementTypes.ON_GROUND,
                Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, Monster::checkMonsterSpawnRules, RegisterSpawnPlacementsEvent.Operation.REPLACE));
        egg("antighoul", ANTI_GHOUL, 0xFFFFFF, 0xFFFFFF);
        bus.addListener((EntityAttributeCreationEvent e) -> e.put(ANTI_GHOUL.get(), AntiUndead.Ghoul.attributes().build()));
        bus.addListener((RegisterSpawnPlacementsEvent e) -> e.register(ANTI_GHOUL.get(), SpawnPlacementTypes.ON_GROUND,
                Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, Monster::checkMonsterSpawnRules, RegisterSpawnPlacementsEvent.Operation.REPLACE));
        egg("dreadspawn", DREAD_SPAWN, 0xE60000, 0xCC0000);
        bus.addListener((EntityAttributeCreationEvent e) -> e.put(DREAD_SPAWN.get(), DreadSpawn.Rank.SMALL.attributes().build()));
        egg("greaterdreadspawn", GREATER, 0xE60000, 0xCC0000);
        bus.addListener((EntityAttributeCreationEvent e) -> e.put(GREATER.get(), DreadSpawn.Rank.GREATER.attributes().build()));
        egg("lesserdreadbeast", BEAST, 0xE60000, 0xCC0000);
        bus.addListener((EntityAttributeCreationEvent e) -> e.put(BEAST.get(), DreadSpawn.Rank.BEAST.attributes().build()));
        bus.addListener((RegisterSpawnPlacementsEvent e) -> {
            for (var type : java.util.List.of(DREAD_SPAWN, GREATER, BEAST))
                e.register(type.get(), SpawnPlacementTypes.ON_GROUND, Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,
                        Monster::checkMonsterSpawnRules, RegisterSpawnPlacementsEvent.Operation.REPLACE);
            e.register(SPAWN.get(), SpawnPlacementTypes.ON_GROUND, Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,
                    Monster::checkMonsterSpawnRules, RegisterSpawnPlacementsEvent.Operation.REPLACE);
            e.register(FIST.get(), SpawnPlacementTypes.ON_GROUND, Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,
                    Monster::checkMonsterSpawnRules, RegisterSpawnPlacementsEvent.Operation.REPLACE);
            e.register(GUARD.get(), SpawnPlacementTypes.ON_GROUND, Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,
                    Monster::checkMonsterSpawnRules, RegisterSpawnPlacementsEvent.Operation.REPLACE);
        });
        egg("chagarothfist", FIST, 0xE60000, 0xCC0000);
        egg("chagarothspawn", SPAWN, 0xE60000, 0xCC0000);
        bus.addListener((EntityAttributeCreationEvent e) -> {
            e.put(FIST.get(), DreadServant.attributes(false).build());
            e.put(SPAWN.get(), DreadServant.attributes(true).build());
        });
        egg("dreadguard", GUARD, 0xE60000, 0xCC0000);
        bus.addListener((EntityAttributeCreationEvent e) -> e.put(GUARD.get(), Dreadguard.attributes().build()));
        egg("chagaroth", CHAGAROTH, 0xE60000, 0xCC0000);
        bus.addListener((EntityAttributeCreationEvent e) -> e.put(CHAGAROTH.get(), Chagaroth.attributes().build()));
        egg("shadowboss", SACTHOTH, 0, 0xffffff);
        bus.addListener((EntityAttributeCreationEvent e) -> e.put(SACTHOTH.get(), Sacthoth.attributes().build()));
        egg("gskeleton", GOLIATH, 0xD6D6C9, 0xC6C7AD);
        bus.addListener((EntityAttributeCreationEvent e) -> e.put(GOLIATH.get(), SkeletonGoliath.attributes().build()));
        bus.addListener((RegisterSpawnPlacementsEvent e) -> e.register(GOLIATH.get(), SpawnPlacementTypes.ON_GROUND,
                Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, Monster::checkMonsterSpawnRules,
                RegisterSpawnPlacementsEvent.Operation.REPLACE));
        egg("coraliumsquid", SQUID, 0x014e43, 0x148f7e);
        bus.addListener((EntityAttributeCreationEvent e) -> e.put(SQUID.get(), CoralSquid.attributes().build()));
        bus.addListener((RegisterSpawnPlacementsEvent e) -> e.register(SQUID.get(), SpawnPlacementTypes.NO_RESTRICTIONS,
                Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, CoralSquid::spawn,
                RegisterSpawnPlacementsEvent.Operation.REPLACE));
        CoastalSpawns.register(bus);
        TYPES.register(bus);
        SOUNDS.register(bus);
        EGGS.register(bus);
        bus.addListener((BuildCreativeModeTabContentsEvent e) -> {
            if (e.getTabKey() == CreativeModeTabs.SPAWN_EGGS) EGGS.getEntries().forEach(item -> e.accept(item.get()));
        });
        bus.addListener((EntityAttributeCreationEvent e) -> e.put(ZOMBIE.get(), AbyssalZombie.attributes().build()));
        bus.addListener((EntityAttributeCreationEvent e) -> e.put(REMNANT.get(), Remnant.attributes().build()));
        bus.addListener((EntityAttributeCreationEvent e) -> e.put(MINION.get(), GatekeeperMinion.attributes().build()));
        bus.addListener((RegisterSpawnPlacementsEvent e) -> e.register(MINION.get(), SpawnPlacementTypes.ON_GROUND,
                Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, Monster::checkMonsterSpawnRules,
                RegisterSpawnPlacementsEvent.Operation.REPLACE));
        bus.addListener((RegisterSpawnPlacementsEvent e) -> e.register(REMNANT.get(), SpawnPlacementTypes.ON_GROUND,
                Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, Monster::checkMonsterSpawnRules,
                RegisterSpawnPlacementsEvent.Operation.REPLACE));
        bus.addListener((RegisterSpawnPlacementsEvent e) -> e.register(ZOMBIE.get(), SpawnPlacementTypes.ON_GROUND,
                Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, Monster::checkMonsterSpawnRules,
                RegisterSpawnPlacementsEvent.Operation.REPLACE));
        NeoForge.EVENT_BUS.addListener(EventPriority.LOWEST, AbyssalMobs::conversion);
    }

    private static void conversion(LivingDeathEvent event) {
        var victim = event.getEntity();
        if (!(victim.level() instanceof ServerLevel world)) return;
        if (victim instanceof AntiUndead.Ghoul && (event.getSource().is(Afflictions.CORAL_DAMAGE) || event.getSource().is(Afflictions.DREAD_DAMAGE))) {
            var ghoul = GHOUL.get().create(world, null, victim.blockPosition(), EntitySpawnReason.CONVERSION, false, false);
            if (ghoul != null) {
                ghoul.copyPosition(victim);
                world.addFreshEntity(ghoul);
            }
            return;
        }
        if (victim instanceof AntiUndead.Husk && event.getSource().getEntity() instanceof AntiUndead.Abyssal anti) {
            if (world.getDifficulty() != Difficulty.HARD && (world.getDifficulty() != Difficulty.NORMAL || anti.getRandom().nextBoolean())) return;
            var undead = ANTI_ABYSSALZOMBIE.get().create(world, null, victim.blockPosition(), EntitySpawnReason.CONVERSION, false, false);
            if (undead != null) {
                undead.copyPosition(victim);
                if (victim.isBaby()) undead.setBaby(true);
                if (world.addFreshEntity(undead)) world.levelEvent(1026, anti.blockPosition(), 0);
            }
            return;
        }
        if (!(event.getSource().getEntity() instanceof AbyssalZombie killer)
                || !(victim instanceof Player || victim instanceof Zombie || victim instanceof Villager)) return;
        if (world.getDifficulty() != Difficulty.HARD && (world.getDifficulty() != Difficulty.NORMAL || killer.getRandom().nextBoolean())) return;
        // 原实体的清理、掉落和玩家重生统一交由死亡流程处理。
        var converted = ZOMBIE.get().create(world, null, victim.blockPosition(), EntitySpawnReason.CONVERSION, false, false);
        if (converted == null) return;
        converted.snapTo(victim.getX(), victim.getY(), victim.getZ(), victim.getYRot(), victim.getXRot());
        if (victim.isBaby()) converted.setBaby(true);
        if (world.addFreshEntity(converted)) world.levelEvent(1026, killer.blockPosition(), 0);
    }

    static void pierce(Mob attacker, Entity target, float amount) {
        if (target instanceof Player && attacker.level() instanceof ServerLevel server && hardcore.get()) {
            var holder = server.registryAccess().lookupOrThrow(Registries.DAMAGE_TYPE).getOrThrow(PIERCING);
            target.hurtServer(server, new DamageSource(holder, attacker), amount * amplifier.get().floatValue());
        }
    }
}
