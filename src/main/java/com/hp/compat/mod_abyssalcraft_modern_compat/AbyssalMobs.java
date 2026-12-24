package com.hp.compat.mod_abyssalcraft_modern_compat;

import java.util.List;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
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
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.entity.npc.Villager;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraftforge.common.ForgeConfigSpec;
import net.minecraftforge.common.ForgeSpawnEggItem;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.BuildCreativeModeTabContentsEvent;
import net.minecraftforge.event.entity.EntityAttributeCreationEvent;
import net.minecraftforge.event.entity.SpawnPlacementRegisterEvent;
import net.minecraftforge.event.entity.living.LivingDeathEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.registries.*;

final class AbyssalMobs {
    private static final DeferredRegister<EntityType<?>> TYPES = DeferredRegister.create(ForgeRegistries.ENTITY_TYPES, Catalog.NS);
    private static final DeferredRegister<SoundEvent> SOUNDS = DeferredRegister.create(ForgeRegistries.SOUND_EVENTS, Catalog.NS);
    private static final DeferredRegister<Item> EGGS = DeferredRegister.create(ForgeRegistries.ITEMS, Catalog.NS);
    static final RegistryObject<EntityType<AbyssalZombie>> ZOMBIE = TYPES.register("abyssalzombie", () ->
            EntityType.Builder.of(AbyssalZombie::new, MobCategory.MONSTER).sized(0.6F, 1.8F)
                    .clientTrackingRange(5).updateInterval(3).build(Catalog.PREFIX + "abyssalzombie"));
    static final RegistryObject<EntityType<GatekeeperMinion>> MINION = TYPES.register("jzaharminion", () ->
            EntityType.Builder.of(GatekeeperMinion::new, MobCategory.MONSTER).sized(0.8F, 2.7F)
                    .clientTrackingRange(5).updateInterval(3).build(Catalog.PREFIX + "jzaharminion"));
    static final RegistryObject<EntityType<CoralSquid>> SQUID = TYPES.register("coraliumsquid", () ->
            EntityType.Builder.of(CoralSquid::new, MobCategory.WATER_CREATURE).sized(0.8F, 0.8F)
                    .clientTrackingRange(4).updateInterval(3).build(Catalog.PREFIX + "coraliumsquid"));
    static final RegistryObject<EntityType<GatekeeperForce.Hole>> BLACK_HOLE = TYPES.register("blackhole", () ->
            EntityType.Builder.<GatekeeperForce.Hole>of(GatekeeperForce.Hole::new, MobCategory.MISC).sized(2F, 2F)
                    .clientTrackingRange(4).updateInterval(10).build(Catalog.PREFIX + "blackhole"));
    static final RegistryObject<EntityType<GatekeeperForce.Implosion>> IMPLOSION = TYPES.register("implosion", () ->
            EntityType.Builder.<GatekeeperForce.Implosion>of(GatekeeperForce.Implosion::new, MobCategory.MISC).sized(2F, 2F)
                    .clientTrackingRange(4).updateInterval(10).build(Catalog.PREFIX + "implosion"));
    static final RegistryObject<EntityType<GatekeeperForce.Essence>> ESSENCE = TYPES.register("gatekeeperessence", () ->
            EntityType.Builder.<GatekeeperForce.Essence>of(GatekeeperForce.Essence::new, MobCategory.MISC).sized(0.25F, 0.25F)
                    .clientTrackingRange(4).updateInterval(10).build(Catalog.PREFIX + "gatekeeperessence"));
    static final RegistryObject<EntityType<SpiritItem>> SPIRIT = TYPES.register("spirititem", () ->
            EntityType.Builder.<SpiritItem>of(SpiritItem::new, MobCategory.MISC).sized(0.1F, 0.1F)
                    .clientTrackingRange(4).updateInterval(10).build(Catalog.PREFIX + "spirititem"));
    static final RegistryObject<EntityType<CoralSquid.Ink>> INK = TYPES.register("inkprojectile", () ->
            EntityType.Builder.<CoralSquid.Ink>of(CoralSquid.Ink::new, MobCategory.MISC).sized(0.25F, 0.25F)
                    .clientTrackingRange(4).updateInterval(10).build(Catalog.PREFIX + "inkprojectile"));
    static final RegistryObject<EntityType<DreadedCharge>> CHARGE = TYPES.register("dreadedcharge", () ->
            EntityType.Builder.<DreadedCharge>of(DreadedCharge::new, MobCategory.MISC).sized(1, 1)
                    .clientTrackingRange(4).updateInterval(10).build(Catalog.PREFIX + "dreadedcharge"));
    static final RegistryObject<EntityType<DarkOffspring>> OFFSPRING = TYPES.register("shuboffspring", () ->
            EntityType.Builder.<DarkOffspring>of(DarkOffspring::new, MobCategory.MONSTER).sized(1F, 2.9F)
                    .clientTrackingRange(5).updateInterval(3).build(Catalog.PREFIX + "shuboffspring"));
    static final RegistryObject<EntityType<Shoggoth>> SHOGGOTH = TYPES.register("lessershoggoth", () ->
            EntityType.Builder.<Shoggoth>of(Shoggoth::new, MobCategory.MONSTER).sized(1.8F, 2.6F)
                    .clientTrackingRange(5).updateInterval(3).build(Catalog.PREFIX + "lessershoggoth"));
    static final RegistryObject<EntityType<AbyssDragon.Spectral>> SPECTRAL = TYPES.register("dragonminion", () ->
            EntityType.Builder.<AbyssDragon.Spectral>of(AbyssDragon.Spectral::new, MobCategory.MONSTER).fireImmune().sized(8F, 3F)
                    .clientTrackingRange(5).updateInterval(3).build(Catalog.PREFIX + "dragonminion"));
    static final RegistryObject<EntityType<AbyssDragon.Asorah>> ASORAH = TYPES.register("dragonboss", () ->
            EntityType.Builder.<AbyssDragon.Asorah>of(AbyssDragon.Asorah::new, MobCategory.MONSTER).fireImmune().sized(24F, 12F)
                    .clientTrackingRange(5).updateInterval(3).build(Catalog.PREFIX + "dragonboss"));
    static final RegistryObject<EntityType<Jzahar>> JZAHAR = TYPES.register("jzahar", () ->
            EntityType.Builder.<Jzahar>of(Jzahar::new, MobCategory.MONSTER).fireImmune().sized(1.5F, 5.7F)
                    .clientTrackingRange(5).updateInterval(3).build(Catalog.PREFIX + "jzahar"));
    static final RegistryObject<EntityType<Antimatter.Flying>> ANTI_BAT = TYPES.register("antibat", () ->
            EntityType.Builder.<Antimatter.Flying>of(Antimatter.Flying::new, MobCategory.AMBIENT).sized(.5F, .9F)
                    .clientTrackingRange(5).updateInterval(3).build(Catalog.PREFIX + "antibat"));
    static final RegistryObject<EntityType<Antimatter.Hen>> ANTI_CHICKEN = TYPES.register("antichicken", () ->
            EntityType.Builder.<Antimatter.Hen>of(Antimatter.Hen::new, MobCategory.CREATURE).sized(.3F, .7F)
                    .clientTrackingRange(5).updateInterval(3).build(Catalog.PREFIX + "antichicken"));
    static final RegistryObject<EntityType<Antimatter.Bovine>> ANTI_COW = TYPES.register("anticow", () ->
            EntityType.Builder.<Antimatter.Bovine>of(Antimatter.Bovine::new, MobCategory.CREATURE).sized(.9F, 1.3F)
                    .clientTrackingRange(5).updateInterval(3).build(Catalog.PREFIX + "anticow"));
    static final RegistryObject<EntityType<Antimatter.Swine>> ANTI_PIG = TYPES.register("antipig", () ->
            EntityType.Builder.<Antimatter.Swine>of(Antimatter.Swine::new, MobCategory.CREATURE).sized(.9F, .9F)
                    .clientTrackingRange(5).updateInterval(3).build(Catalog.PREFIX + "antipig"));
    static final RegistryObject<EntityType<AntiFighter.Mirror>> ANTI_PLAYER = TYPES.register("antiplayer", () ->
            EntityType.Builder.<AntiFighter.Mirror>of(AntiFighter.Mirror::new, MobCategory.MONSTER).sized(.6F, 1.8F)
                    .clientTrackingRange(5).updateInterval(3).build(Catalog.PREFIX + "antiplayer"));
    static final RegistryObject<EntityType<AntiFighter.Archer>> ANTI_SKELETON = TYPES.register("antiskeleton", () ->
            EntityType.Builder.<AntiFighter.Archer>of(AntiFighter.Archer::new, MobCategory.MONSTER).sized(.6F, 1.8F)
                    .clientTrackingRange(5).updateInterval(3).build(Catalog.PREFIX + "antiskeleton"));
    static final RegistryObject<EntityType<AntiSpider>> ANTI_SPIDER = TYPES.register("antispider", () ->
            EntityType.Builder.<AntiSpider>of(AntiSpider::new, MobCategory.MONSTER).sized(1.4F, .9F)
                    .clientTrackingRange(5).updateInterval(3).build(Catalog.PREFIX + "antispider"));
    static final RegistryObject<EntityType<AntiCreeper>> ANTI_CREEPER = TYPES.register("anticreeper", () ->
            EntityType.Builder.<AntiCreeper>of(AntiCreeper::new, MobCategory.MONSTER).sized(.6F, 1.8F)
                    .clientTrackingRange(5).updateInterval(3).build(Catalog.PREFIX + "anticreeper"));
    static final RegistryObject<EntityType<AntiUndead.Husk>> ANTI_ZOMBIE = TYPES.register("antizombie", () ->
            EntityType.Builder.<AntiUndead.Husk>of(AntiUndead.Husk::new, MobCategory.MONSTER).sized(.6F, 1.8F)
                    .clientTrackingRange(5).updateInterval(3).build(Catalog.PREFIX + "antizombie"));
    static final RegistryObject<EntityType<AntiUndead.Abyssal>> ANTI_ABYSSALZOMBIE = TYPES.register("antiabyssalzombie", () ->
            EntityType.Builder.<AntiUndead.Abyssal>of(AntiUndead.Abyssal::new, MobCategory.MONSTER).sized(.6F, 1.8F)
                    .clientTrackingRange(5).updateInterval(3).build(Catalog.PREFIX + "antiabyssalzombie"));
    static final RegistryObject<EntityType<AntiUndead.Ghoul>> ANTI_GHOUL = TYPES.register("antighoul", () ->
            EntityType.Builder.<AntiUndead.Ghoul>of(AntiUndead.Ghoul::new, MobCategory.MONSTER).sized(1F, 3F)
                    .clientTrackingRange(5).updateInterval(3).build(Catalog.PREFIX + "antighoul"));
    static final RegistryObject<EntityType<AcidSpit>> ACID = TYPES.register("acidprojectile", () ->
            EntityType.Builder.<AcidSpit>of(AcidSpit::new, MobCategory.MISC).sized(.25F, .25F)
                    .clientTrackingRange(4).updateInterval(10).build(Catalog.PREFIX + "acidprojectile"));
    static final RegistryObject<EntityType<DreadSlug>> SLUG = TYPES.register("dreadslug", () ->
            EntityType.Builder.<DreadSlug>of(DreadSlug::new, MobCategory.MISC).sized(.25F, .25F)
                    .clientTrackingRange(4).updateInterval(10).build(Catalog.PREFIX + "dreadslug"));
    static final RegistryObject<EntityType<DreadSpawn>> DREAD_SPAWN = TYPES.register("dreadspawn", () ->
            EntityType.Builder.of(DreadSpawn::new, MobCategory.MONSTER).sized(0.6F, 0.6F).fireImmune()
                    .clientTrackingRange(5).updateInterval(3).build(Catalog.PREFIX + "dreadspawn"));
    static final RegistryObject<EntityType<DreadSpawn>> GREATER = TYPES.register("greaterdreadspawn", () ->
            EntityType.Builder.of(DreadSpawn::new, MobCategory.MONSTER).sized(1.2F, 1.2F).fireImmune()
                    .clientTrackingRange(5).updateInterval(3).build(Catalog.PREFIX + "greaterdreadspawn"));
    static final RegistryObject<EntityType<DreadSpawn>> BEAST = TYPES.register("lesserdreadbeast", () ->
            EntityType.Builder.of(DreadSpawn::new, MobCategory.MONSTER).sized(1.8F, 1.8F).fireImmune()
                    .clientTrackingRange(5).updateInterval(3).build(Catalog.PREFIX + "lesserdreadbeast"));
    static final RegistryObject<EntityType<DreadServant.Fist>> FIST = TYPES.register("chagarothfist", () ->
            EntityType.Builder.of(DreadServant.Fist::new, MobCategory.MONSTER).sized(.6F, 1.8F).fireImmune()
                    .clientTrackingRange(5).updateInterval(3).build(Catalog.PREFIX + "chagarothfist"));
    static final RegistryObject<EntityType<DreadServant.Spawn>> SPAWN = TYPES.register("chagarothspawn", () ->
            EntityType.Builder.of(DreadServant.Spawn::new, MobCategory.MONSTER).sized(.6F, .6F).fireImmune()
                    .clientTrackingRange(5).updateInterval(3).build(Catalog.PREFIX + "chagarothspawn"));
    static final RegistryObject<EntityType<Dreadguard>> GUARD = TYPES.register("dreadguard", () ->
            EntityType.Builder.of(Dreadguard::new, MobCategory.MONSTER).sized(1, 3).fireImmune()
                    .clientTrackingRange(5).updateInterval(3).build(Catalog.PREFIX + "dreadguard"));
    static final RegistryObject<EntityType<Chagaroth>> CHAGAROTH = TYPES.register("chagaroth", () ->
            EntityType.Builder.of(Chagaroth::new, MobCategory.MONSTER).sized(2.25F, 4.5F).fireImmune()
                    .clientTrackingRange(5).updateInterval(3).build(Catalog.PREFIX + "chagaroth"));
    static final RegistryObject<EntityType<Sacthoth>> SACTHOTH = TYPES.register("shadowboss", () ->
            EntityType.Builder.of(Sacthoth::new, MobCategory.MONSTER).sized(1.2F, 3.8F).fireImmune()
                    .clientTrackingRange(5).updateInterval(3).build(Catalog.PREFIX + "shadowboss"));
    static final RegistryObject<EntityType<SkeletonGoliath>> GOLIATH = TYPES.register("gskeleton", () ->
            EntityType.Builder.of(SkeletonGoliath::new, MobCategory.MONSTER).sized(1, 4.5F)
                    .clientTrackingRange(5).updateInterval(3).build(Catalog.PREFIX + "gskeleton"));
    static final RegistryObject<EntityType<DepthsGhoul>> DEPTHS = TYPES.register("depthsghoul", () ->
            EntityType.Builder.of(DepthsGhoul::new, MobCategory.MONSTER).sized(1, 3)
                    .clientTrackingRange(5).updateInterval(3).build(Catalog.PREFIX + "depthsghoul"));
    static final RegistryObject<SoundEvent> PETE = sound("ghoul.pete.idle"), WILSON = sound("ghoul.wilson.idle"),
            ORANGE = sound("ghoul.orange.idle");
    static final RegistryObject<EntityType<OmotholGhoul>> GHOUL = TYPES.register("omotholghoul", () ->
            EntityType.Builder.of(OmotholGhoul::new, MobCategory.MONSTER).sized(1.3F, 3.7F).fireImmune()
                    .clientTrackingRange(5).updateInterval(3).build(Catalog.PREFIX + "omotholghoul"));
    static final RegistryObject<SoundEvent> GHOUL_IDLE = sound("ghoul.normal.idle"),
            GHOUL_HIT = sound("ghoul.hit"), GHOUL_DEATH = sound("ghoul.death");
    static final RegistryObject<EntityType<Remnant>> REMNANT = TYPES.register("remnant", () ->
            EntityType.Builder.of(Remnant::new, MobCategory.MONSTER).sized(0.6F, 1.95F)
                    .clientTrackingRange(5).updateInterval(3).build(Catalog.PREFIX + "remnant"));
    static final java.util.List<RegistryObject<SoundEvent>> RITUAL_CHANTS = java.util.List.of(
            sound("chant.cthulhu"),
            sound("chant.yog_sothoth_1"),
            sound("chant.yog_sothoth_2"),
            sound("chant.hastur_1"),
            sound("chant.hastur_2"),
            sound("chant.sleeping"),
            sound("chant.cthugha"));
    static final RegistryObject<SoundEvent> SCREAM = sound("remnant.scream"), YES = sound("remnant.yes"),
            NO = sound("remnant.no"), CHANT = sound("remnant.priest.chant"), SHADOW_DEATH = sound("shadow.death");
    static final RegistryObject<EntityType<Golem.Abyssal>> ABY_GOLEM = TYPES.register("abygolem", () ->
            EntityType.Builder.of(Golem.Abyssal::new, MobCategory.CREATURE).sized(.6F, 1.8F)
                    .clientTrackingRange(5).updateInterval(3).build(Catalog.PREFIX + "abygolem"));
    static final RegistryObject<EntityType<Golem.Dreaded>> DREAD_GOLEM = TYPES.register("dreadgolem", () ->
            EntityType.Builder.of(Golem.Dreaded::new, MobCategory.MONSTER).sized(.6F, 1.8F).fireImmune()
                    .clientTrackingRange(5).updateInterval(3).build(Catalog.PREFIX + "dreadgolem"));
    static final RegistryObject<EntityType<Golem.Dreadling>> DREADLING = TYPES.register("dreadling", () ->
            EntityType.Builder.of(Golem.Dreadling::new, MobCategory.MONSTER).sized(.8F, 1.5F).fireImmune()
                    .clientTrackingRange(5).updateInterval(3).build(Catalog.PREFIX + "dreadling"));
    static final RegistryObject<SoundEvent> GOLEM_IDLE = sound("golem.idle"), GOLEM_HIT = sound("golem.hit"),
            GOLEM_DEATH = sound("golem.death");
    static final RegistryObject<SoundEvent> SPAWN_IDLE = sound("dreadspawn.idle"), SPAWN_HIT = sound("dreadspawn.hit"),
            SPAWN_DEATH = sound("dreadspawn.death");
    static final RegistryObject<SoundEvent> GUARD_IDLE = sound("dreadguard.idle"), GUARD_HIT = sound("dreadguard.hit"),
            GUARD_DEATH = sound("dreadguard.death"), GUARD_SPEW = sound("dreadguard.barf");
    static final RegistryObject<SoundEvent> BOSS_DEATH = sound("sacthoth.death");
    static final RegistryObject<SoundEvent> SHADOW_HIT = sound("shadow.hit");
    static final java.util.Map<String, RegistryObject<EntityType<WarpedAnimal>>> ANIMALS = new java.util.LinkedHashMap<>();
    static final java.util.Map<ShadowMob.Form, RegistryObject<EntityType<ShadowMob>>> SHADOWS =
            new java.util.EnumMap<>(ShadowMob.Form.class);
    static final RegistryObject<SoundEvent> IDLE = sound("abyssalzombie.idle");
    static final RegistryObject<SoundEvent> HIT = sound("abyssalzombie.hit");
    static final RegistryObject<SoundEvent> DEATH = sound("abyssalzombie.death");
    static final ResourceKey<DamageType> PIERCING = ResourceKey.create(Registries.DAMAGE_TYPE,
            ResourceLocation.fromNamespaceAndPath(Catalog.NS, "hardcore_hit"));
    static ForgeConfigSpec.IntValue offspringWeight;
    static ForgeConfigSpec.BooleanValue antiLoot;
    static final RegistryObject<SoundEvent> JZ_CHARGE = sound("jzahar.charge");
    static final RegistryObject<SoundEvent> JZ_BLAST = sound("jzahar.blast");
    static final RegistryObject<SoundEvent> JZ_SHOUT = sound("jzahar.shout");
    static final RegistryObject<SoundEvent> JZ_EARTHQUAKE = sound("jzahar.earthquake");
    static final RegistryObject<SoundEvent> JZ_IMPLOSION = sound("jzahar.implosion");
    static final RegistryObject<SoundEvent> JZ_BLACK_HOLE = sound("jzahar.black_hole");
    static final RegistryObject<SoundEvent> SHOG_IDLE = sound("shoggoth.idle");
    static final RegistryObject<SoundEvent> SHOG_HIT = sound("shoggoth.hit");
    static final RegistryObject<SoundEvent> SHOG_DEATH = sound("shoggoth.death");
    static final RegistryObject<SoundEvent> SHOG_STEP = sound("shoggoth.step");
    static final RegistryObject<SoundEvent> SHOG_SHOOT = sound("shoggoth.shoot");
    static final RegistryObject<SoundEvent> SHOG_CONSUME = sound("shoggoth.consume");
    static final RegistryObject<SoundEvent> SHOG_BIRTH = sound("shoggoth.birth");
    static final RegistryObject<SoundEvent> ANTI_HIT = sound("antiplayer.hurt");
    static ForgeConfigSpec.BooleanValue hardcore, infect, dictionary, ghoulDictionary;
    static ForgeConfigSpec.DoubleValue amplifier;
    static ForgeConfigSpec.ConfigValue<List<? extends String>> blacklist;

    private static RegistryObject<SoundEvent> sound(String key) {
        return SOUNDS.register(key, () -> SoundEvent.createVariableRangeEvent(ResourceLocation.fromNamespaceAndPath(Catalog.NS, key)));
    }

    static void configure(ForgeConfigSpec.Builder cfg) {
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
                v -> v instanceof String s && ResourceLocation.tryParse(s) != null);
        DimensionalCage.blacklist = cfg.defineListAllowEmpty("interdimensionalCageBlacklist", List.<String>of(),
                v -> v instanceof String s && ResourceLocation.tryParse(s) != null);
        blacklist = cfg.defineListAllowEmpty("mobItemPickupBlacklist", List.of("minecraft:rotten_flesh", "minecraft:bone",
                "abyssalcraft:antiflesh", "abyssalcraft:corflesh", "abyssalcraft:anticorflesh"),
                v -> v instanceof String s && ResourceLocation.tryParse(s) != null);
    }

    static void register(IEventBus bus) {
        EGGS.register("abyssalzombie_spawn_egg", () -> new ForgeSpawnEggItem(ZOMBIE, 0x36A880, 0x052824, new Item.Properties()));
        EGGS.register("remnant_spawn_egg", () -> new ForgeSpawnEggItem(REMNANT, 0x133133, 0x342122, new Item.Properties()));
        EGGS.register("jzaharminion_spawn_egg", () -> new ForgeSpawnEggItem(MINION, 0x133133, 0x342122, new Item.Properties()));
        RealmEvents.register(MinecraftForge.EVENT_BUS);
        MinecraftForge.EVENT_BUS.addListener(EventPriority.LOWEST, WarpedAnimal::death);
        for (var species : WarpedAnimal.Species.values()) for (boolean demon : new boolean[]{false, true}) {
            String animal = species.id(demon);
            float width = species == WarpedAnimal.Species.CHICKEN ? .3F : .9F;
            float height = switch (species) { case PIG -> .9F; case CHICKEN -> .7F; default -> 1.3F; };
            var type = TYPES.register(animal, () -> EntityType.Builder.<WarpedAnimal>of(
                    (entity, level) -> demon ? new WarpedAnimal(entity, level, species, true)
                            : new WarpedAnimal.Evil(entity, level, species), MobCategory.MONSTER)
                    .sized(width, height).fireImmune().clientTrackingRange(5).updateInterval(3).build(Catalog.PREFIX + animal));
            ANIMALS.put(animal, type);
            int[] colors = switch (species) {
                case PIG -> new int[]{15771042, 14377823};
                case COW -> new int[]{4470310, 10592673};
                case CHICKEN -> new int[]{10592673, 16711680};
                case SHEEP -> new int[]{15198183, 16758197};
            };
            EGGS.register(animal + "_spawn_egg", () -> new ForgeSpawnEggItem(type, colors[0], colors[1], new Item.Properties()));
            bus.addListener((EntityAttributeCreationEvent e) -> e.put(type.get(), species.attributes().build()));
            bus.addListener((SpawnPlacementRegisterEvent e) -> e.register(type.get(), SpawnPlacements.Type.ON_GROUND,
                    Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, Monster::checkMonsterSpawnRules, SpawnPlacementRegisterEvent.Operation.REPLACE));
        }
        for (var form : ShadowMob.Form.values()) {
            var type = TYPES.register(form.id, () -> EntityType.Builder.<ShadowMob>of(
                    (entity, world) -> new ShadowMob(entity, world, form), MobCategory.MONSTER)
                    .sized(form.width, form.height).fireImmune().clientTrackingRange(5).updateInterval(3)
                    .build(Catalog.PREFIX + form.id));
            SHADOWS.put(form, type);
            EGGS.register(form.id + "_spawn_egg", () -> new ForgeSpawnEggItem(type, 0, 0xffffff, new Item.Properties()));
        }
        bus.addListener((EntityAttributeCreationEvent event) ->
                SHADOWS.forEach((form, type) -> event.put(type.get(), form.attributes().build())));
        bus.addListener((SpawnPlacementRegisterEvent event) -> SHADOWS.values().forEach(type ->
                event.register(type.get(), SpawnPlacements.Type.ON_GROUND, Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,
                        Monster::checkMonsterSpawnRules, SpawnPlacementRegisterEvent.Operation.REPLACE)));
        EGGS.register("omotholghoul_spawn_egg", () -> new ForgeSpawnEggItem(GHOUL, 0x133133, 0x342122, new Item.Properties()));
        bus.addListener((EntityAttributeCreationEvent e) -> e.put(GHOUL.get(), OmotholGhoul.attributes().build()));
        bus.addListener((SpawnPlacementRegisterEvent e) -> e.register(GHOUL.get(), SpawnPlacements.Type.ON_GROUND,
                Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, Monster::checkMonsterSpawnRules,
                SpawnPlacementRegisterEvent.Operation.REPLACE));
        EGGS.register("depthsghoul_spawn_egg", () -> new ForgeSpawnEggItem(DEPTHS, 0x36A880, 0x012626, new Item.Properties()));
        bus.addListener((EntityAttributeCreationEvent e) -> e.put(DEPTHS.get(), DepthsGhoul.attributes().build()));
        bus.addListener((SpawnPlacementRegisterEvent e) -> e.register(DEPTHS.get(), SpawnPlacements.Type.ON_GROUND,
                Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, Monster::checkMonsterSpawnRules,
                SpawnPlacementRegisterEvent.Operation.REPLACE));
        EGGS.register("abygolem_spawn_egg", () -> new ForgeSpawnEggItem(ABY_GOLEM, 0x8A00E6, 0x6100A1, new Item.Properties()));
        bus.addListener((EntityAttributeCreationEvent e) -> e.put(ABY_GOLEM.get(), Golem.attributes(false).build()));
        bus.addListener((SpawnPlacementRegisterEvent e) -> e.register(ABY_GOLEM.get(), SpawnPlacements.Type.ON_GROUND,
                Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, Monster::checkMonsterSpawnRules, SpawnPlacementRegisterEvent.Operation.REPLACE));
        EGGS.register("dreadgolem_spawn_egg", () -> new ForgeSpawnEggItem(DREAD_GOLEM, 0xE60000, 0xCC0000, new Item.Properties()));
        bus.addListener((EntityAttributeCreationEvent e) -> e.put(DREAD_GOLEM.get(), Golem.attributes(false).build()));
        bus.addListener((SpawnPlacementRegisterEvent e) -> e.register(DREAD_GOLEM.get(), SpawnPlacements.Type.ON_GROUND,
                Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, Monster::checkMonsterSpawnRules, SpawnPlacementRegisterEvent.Operation.REPLACE));
        EGGS.register("dreadling_spawn_egg", () -> new ForgeSpawnEggItem(DREADLING, 0xE60000, 0xCC0000, new Item.Properties()));
        bus.addListener((EntityAttributeCreationEvent e) -> e.put(DREADLING.get(), Golem.attributes(true).build()));
        bus.addListener((SpawnPlacementRegisterEvent e) -> e.register(DREADLING.get(), SpawnPlacements.Type.ON_GROUND,
                Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, Monster::checkMonsterSpawnRules, SpawnPlacementRegisterEvent.Operation.REPLACE));
        EGGS.register("shuboffspring_spawn_egg", () -> new ForgeSpawnEggItem(OFFSPRING, 0x2B2929, 0x211F1D, new Item.Properties()));
        bus.addListener((EntityAttributeCreationEvent e) -> e.put(OFFSPRING.get(), Monster.createMonsterAttributes().add(Attributes.MAX_HEALTH, 40).add(Attributes.ATTACK_DAMAGE, 4).build()));
        bus.addListener((SpawnPlacementRegisterEvent e) -> e.register(OFFSPRING.get(), SpawnPlacements.Type.ON_GROUND,
                Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, Monster::checkMonsterSpawnRules, SpawnPlacementRegisterEvent.Operation.REPLACE));
        EGGS.register("lessershoggoth_spawn_egg", () -> new ForgeSpawnEggItem(SHOGGOTH, 0x133133, 0x342122, new Item.Properties()));
        bus.addListener((EntityAttributeCreationEvent e) -> e.put(SHOGGOTH.get(), Shoggoth.attributes().build()));
        bus.addListener((SpawnPlacementRegisterEvent e) -> e.register(SHOGGOTH.get(), SpawnPlacements.Type.ON_GROUND,
                Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, Monster::checkMonsterSpawnRules, SpawnPlacementRegisterEvent.Operation.REPLACE));
        EGGS.register("dragonminion_spawn_egg", () -> new ForgeSpawnEggItem(SPECTRAL, 0x433434, 0x344344, new Item.Properties()));
        bus.addListener((EntityAttributeCreationEvent e) -> e.put(SPECTRAL.get(), AbyssDragon.attributes(false).build()));
        bus.addListener((SpawnPlacementRegisterEvent e) -> e.register(SPECTRAL.get(), SpawnPlacements.Type.ON_GROUND,
                Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, Monster::checkMonsterSpawnRules, SpawnPlacementRegisterEvent.Operation.REPLACE));
        EGGS.register("dragonboss_spawn_egg", () -> new ForgeSpawnEggItem(ASORAH, 0x476767, 0x768833, new Item.Properties()));
        bus.addListener((EntityAttributeCreationEvent e) -> e.put(ASORAH.get(), AbyssDragon.attributes(true).build()));
        bus.addListener((SpawnPlacementRegisterEvent e) -> e.register(ASORAH.get(), SpawnPlacements.Type.ON_GROUND,
                Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, Monster::checkMonsterSpawnRules, SpawnPlacementRegisterEvent.Operation.REPLACE));
        EGGS.register("jzahar_spawn_egg", () -> new ForgeSpawnEggItem(JZAHAR, 0x133133, 0x342122, new Item.Properties()));
        bus.addListener((EntityAttributeCreationEvent e) -> e.put(JZAHAR.get(), Jzahar.attributes().build()));
        bus.addListener((SpawnPlacementRegisterEvent e) -> e.register(JZAHAR.get(), SpawnPlacements.Type.ON_GROUND,
                Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, Monster::checkMonsterSpawnRules, SpawnPlacementRegisterEvent.Operation.REPLACE));
        EGGS.register("antibat_spawn_egg", () -> new ForgeSpawnEggItem(ANTI_BAT, 0xFFFFFF, 0xFFFFFF, new Item.Properties()));
        bus.addListener((EntityAttributeCreationEvent e) -> e.put(ANTI_BAT.get(), Bat.createAttributes().add(Attributes.MAX_HEALTH, 12).build()));
        bus.addListener((SpawnPlacementRegisterEvent e) -> e.register(ANTI_BAT.get(), SpawnPlacements.Type.ON_GROUND,
                Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, (t,w,r,p,s) -> Bat.checkBatSpawnRules(EntityType.BAT,w,r,p,s), SpawnPlacementRegisterEvent.Operation.REPLACE));
        EGGS.register("antichicken_spawn_egg", () -> new ForgeSpawnEggItem(ANTI_CHICKEN, 0xFFFFFF, 0xFFFFFF, new Item.Properties()));
        bus.addListener((EntityAttributeCreationEvent e) -> e.put(ANTI_CHICKEN.get(), Mob.createMobAttributes().add(Attributes.MAX_HEALTH, 8).add(Attributes.MOVEMENT_SPEED, .25).build()));
        bus.addListener((SpawnPlacementRegisterEvent e) -> e.register(ANTI_CHICKEN.get(), SpawnPlacements.Type.ON_GROUND,
                Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, Animal::checkAnimalSpawnRules, SpawnPlacementRegisterEvent.Operation.REPLACE));
        EGGS.register("anticow_spawn_egg", () -> new ForgeSpawnEggItem(ANTI_COW, 0xFFFFFF, 0xFFFFFF, new Item.Properties()));
        bus.addListener((EntityAttributeCreationEvent e) -> e.put(ANTI_COW.get(), Mob.createMobAttributes().add(Attributes.MAX_HEALTH, 20).add(Attributes.MOVEMENT_SPEED, .2F).build()));
        bus.addListener((SpawnPlacementRegisterEvent e) -> e.register(ANTI_COW.get(), SpawnPlacements.Type.ON_GROUND,
                Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, Animal::checkAnimalSpawnRules, SpawnPlacementRegisterEvent.Operation.REPLACE));
        EGGS.register("antipig_spawn_egg", () -> new ForgeSpawnEggItem(ANTI_PIG, 0xFFFFFF, 0xFFFFFF, new Item.Properties()));
        bus.addListener((EntityAttributeCreationEvent e) -> e.put(ANTI_PIG.get(), Mob.createMobAttributes().add(Attributes.MAX_HEALTH, 20).add(Attributes.MOVEMENT_SPEED, .25).build()));
        bus.addListener((SpawnPlacementRegisterEvent e) -> e.register(ANTI_PIG.get(), SpawnPlacements.Type.ON_GROUND,
                Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, Animal::checkAnimalSpawnRules, SpawnPlacementRegisterEvent.Operation.REPLACE));
        EGGS.register("antiplayer_spawn_egg", () -> new ForgeSpawnEggItem(ANTI_PLAYER, 0xFFFFFF, 0xFFFFFF, new Item.Properties()));
        bus.addListener((EntityAttributeCreationEvent e) -> e.put(ANTI_PLAYER.get(), Monster.createMonsterAttributes().add(Attributes.MAX_HEALTH, 40).build()));
        bus.addListener((SpawnPlacementRegisterEvent e) -> e.register(ANTI_PLAYER.get(), SpawnPlacements.Type.ON_GROUND,
                Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, Monster::checkMonsterSpawnRules, SpawnPlacementRegisterEvent.Operation.REPLACE));
        EGGS.register("antiskeleton_spawn_egg", () -> new ForgeSpawnEggItem(ANTI_SKELETON, 0xFFFFFF, 0xFFFFFF, new Item.Properties()));
        bus.addListener((EntityAttributeCreationEvent e) -> e.put(ANTI_SKELETON.get(), Monster.createMonsterAttributes().add(Attributes.MAX_HEALTH, 40).add(Attributes.MOVEMENT_SPEED, .25).build()));
        bus.addListener((SpawnPlacementRegisterEvent e) -> e.register(ANTI_SKELETON.get(), SpawnPlacements.Type.ON_GROUND,
                Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, Monster::checkMonsterSpawnRules, SpawnPlacementRegisterEvent.Operation.REPLACE));
        EGGS.register("antispider_spawn_egg", () -> new ForgeSpawnEggItem(ANTI_SPIDER, 0xFFFFFF, 0xFFFFFF, new Item.Properties()));
        bus.addListener((EntityAttributeCreationEvent e) -> e.put(ANTI_SPIDER.get(), Monster.createMonsterAttributes().add(Attributes.MAX_HEALTH, 32).add(Attributes.MOVEMENT_SPEED, .3F).build()));
        bus.addListener((SpawnPlacementRegisterEvent e) -> e.register(ANTI_SPIDER.get(), SpawnPlacements.Type.ON_GROUND,
                Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, Monster::checkMonsterSpawnRules, SpawnPlacementRegisterEvent.Operation.REPLACE));
        EGGS.register("anticreeper_spawn_egg", () -> new ForgeSpawnEggItem(ANTI_CREEPER, 0xFFFFFF, 0xFFFFFF, new Item.Properties()));
        bus.addListener((EntityAttributeCreationEvent e) -> e.put(ANTI_CREEPER.get(), Monster.createMonsterAttributes().add(Attributes.MAX_HEALTH, 40).add(Attributes.MOVEMENT_SPEED, .25).build()));
        bus.addListener((SpawnPlacementRegisterEvent e) -> e.register(ANTI_CREEPER.get(), SpawnPlacements.Type.ON_GROUND,
                Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, Monster::checkMonsterSpawnRules, SpawnPlacementRegisterEvent.Operation.REPLACE));
        EGGS.register("antizombie_spawn_egg", () -> new ForgeSpawnEggItem(ANTI_ZOMBIE, 0xFFFFFF, 0xFFFFFF, new Item.Properties()));
        bus.addListener((EntityAttributeCreationEvent e) -> e.put(ANTI_ZOMBIE.get(), AntiUndead.Husk.attributes().build()));
        bus.addListener((SpawnPlacementRegisterEvent e) -> e.register(ANTI_ZOMBIE.get(), SpawnPlacements.Type.ON_GROUND,
                Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, Monster::checkMonsterSpawnRules, SpawnPlacementRegisterEvent.Operation.REPLACE));
        EGGS.register("antiabyssalzombie_spawn_egg", () -> new ForgeSpawnEggItem(ANTI_ABYSSALZOMBIE, 0xFFFFFF, 0xFFFFFF, new Item.Properties()));
        bus.addListener((EntityAttributeCreationEvent e) -> e.put(ANTI_ABYSSALZOMBIE.get(), AbyssalZombie.attributes().add(Attributes.MAX_HEALTH, 50).build()));
        bus.addListener((SpawnPlacementRegisterEvent e) -> e.register(ANTI_ABYSSALZOMBIE.get(), SpawnPlacements.Type.ON_GROUND,
                Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, Monster::checkMonsterSpawnRules, SpawnPlacementRegisterEvent.Operation.REPLACE));
        EGGS.register("antighoul_spawn_egg", () -> new ForgeSpawnEggItem(ANTI_GHOUL, 0xFFFFFF, 0xFFFFFF, new Item.Properties()));
        bus.addListener((EntityAttributeCreationEvent e) -> e.put(ANTI_GHOUL.get(), AntiUndead.Ghoul.attributes().build()));
        bus.addListener((SpawnPlacementRegisterEvent e) -> e.register(ANTI_GHOUL.get(), SpawnPlacements.Type.ON_GROUND,
                Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, Monster::checkMonsterSpawnRules, SpawnPlacementRegisterEvent.Operation.REPLACE));
        EGGS.register("dreadspawn_spawn_egg", () -> new ForgeSpawnEggItem(DREAD_SPAWN, 0xE60000, 0xCC0000, new Item.Properties()));
        bus.addListener((EntityAttributeCreationEvent e) -> e.put(DREAD_SPAWN.get(), DreadSpawn.Rank.SMALL.attributes().build()));
        EGGS.register("greaterdreadspawn_spawn_egg", () -> new ForgeSpawnEggItem(GREATER, 0xE60000, 0xCC0000, new Item.Properties()));
        bus.addListener((EntityAttributeCreationEvent e) -> e.put(GREATER.get(), DreadSpawn.Rank.GREATER.attributes().build()));
        EGGS.register("lesserdreadbeast_spawn_egg", () -> new ForgeSpawnEggItem(BEAST, 0xE60000, 0xCC0000, new Item.Properties()));
        bus.addListener((EntityAttributeCreationEvent e) -> e.put(BEAST.get(), DreadSpawn.Rank.BEAST.attributes().build()));
        bus.addListener((SpawnPlacementRegisterEvent e) -> {
            for (var type : java.util.List.of(DREAD_SPAWN, GREATER, BEAST))
                e.register(type.get(), SpawnPlacements.Type.ON_GROUND, Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,
                        Monster::checkMonsterSpawnRules, SpawnPlacementRegisterEvent.Operation.REPLACE);
            e.register(SPAWN.get(), SpawnPlacements.Type.ON_GROUND, Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,
                    Monster::checkMonsterSpawnRules, SpawnPlacementRegisterEvent.Operation.REPLACE);
            e.register(FIST.get(), SpawnPlacements.Type.ON_GROUND, Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,
                    Monster::checkMonsterSpawnRules, SpawnPlacementRegisterEvent.Operation.REPLACE);
            e.register(GUARD.get(), SpawnPlacements.Type.ON_GROUND, Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,
                    Monster::checkMonsterSpawnRules, SpawnPlacementRegisterEvent.Operation.REPLACE);
        });
        EGGS.register("chagarothfist_spawn_egg", () -> new ForgeSpawnEggItem(FIST, 0xE60000, 0xCC0000, new Item.Properties()));
        EGGS.register("chagarothspawn_spawn_egg", () -> new ForgeSpawnEggItem(SPAWN, 0xE60000, 0xCC0000, new Item.Properties()));
        bus.addListener((EntityAttributeCreationEvent e) -> {
            e.put(FIST.get(), DreadServant.attributes(false).build());
            e.put(SPAWN.get(), DreadServant.attributes(true).build());
        });
        EGGS.register("dreadguard_spawn_egg", () -> new ForgeSpawnEggItem(GUARD, 0xE60000, 0xCC0000, new Item.Properties()));
        bus.addListener((EntityAttributeCreationEvent e) -> e.put(GUARD.get(), Dreadguard.attributes().build()));
        EGGS.register("chagaroth_spawn_egg", () -> new ForgeSpawnEggItem(CHAGAROTH, 0xE60000, 0xCC0000, new Item.Properties()));
        bus.addListener((EntityAttributeCreationEvent e) -> e.put(CHAGAROTH.get(), Chagaroth.attributes().build()));
        EGGS.register("shadowboss_spawn_egg", () -> new ForgeSpawnEggItem(SACTHOTH, 0, 0xffffff, new Item.Properties()));
        bus.addListener((EntityAttributeCreationEvent e) -> e.put(SACTHOTH.get(), Sacthoth.attributes().build()));
        EGGS.register("gskeleton_spawn_egg", () -> new ForgeSpawnEggItem(GOLIATH, 0xD6D6C9, 0xC6C7AD, new Item.Properties()));
        bus.addListener((EntityAttributeCreationEvent e) -> e.put(GOLIATH.get(), SkeletonGoliath.attributes().build()));
        bus.addListener((SpawnPlacementRegisterEvent e) -> e.register(GOLIATH.get(), SpawnPlacements.Type.ON_GROUND,
                Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, Monster::checkMonsterSpawnRules,
                SpawnPlacementRegisterEvent.Operation.REPLACE));
        EGGS.register("coraliumsquid_spawn_egg", () -> new ForgeSpawnEggItem(SQUID, 0x014e43, 0x148f7e, new Item.Properties()));
        bus.addListener((EntityAttributeCreationEvent e) -> e.put(SQUID.get(), CoralSquid.attributes().build()));
        bus.addListener((SpawnPlacementRegisterEvent e) -> e.register(SQUID.get(), SpawnPlacements.Type.NO_RESTRICTIONS,
                Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, CoralSquid::spawn,
                SpawnPlacementRegisterEvent.Operation.REPLACE));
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
        bus.addListener((SpawnPlacementRegisterEvent e) -> e.register(MINION.get(), SpawnPlacements.Type.ON_GROUND,
                Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, Monster::checkMonsterSpawnRules,
                SpawnPlacementRegisterEvent.Operation.REPLACE));
        bus.addListener((SpawnPlacementRegisterEvent e) -> e.register(REMNANT.get(), SpawnPlacements.Type.ON_GROUND,
                Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, Monster::checkMonsterSpawnRules,
                SpawnPlacementRegisterEvent.Operation.REPLACE));
        bus.addListener((SpawnPlacementRegisterEvent e) -> e.register(ZOMBIE.get(), SpawnPlacements.Type.ON_GROUND,
                Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, Monster::checkMonsterSpawnRules,
                SpawnPlacementRegisterEvent.Operation.REPLACE));
        MinecraftForge.EVENT_BUS.addListener(EventPriority.LOWEST, AbyssalMobs::conversion);
    }

    private static void conversion(LivingDeathEvent event) {
        var victim = event.getEntity();
        if (!(victim.level() instanceof ServerLevel world)) return;
        if (victim instanceof AntiUndead.Ghoul && (event.getSource().is(Afflictions.CORAL_DAMAGE) || event.getSource().is(Afflictions.DREAD_DAMAGE))) {
            var ghoul = GHOUL.get().create(world, null, null, victim.blockPosition(), MobSpawnType.CONVERSION, false, false);
            if (ghoul != null) {
                ghoul.copyPosition(victim);
                world.addFreshEntity(ghoul);
            }
            return;
        }
        if (victim instanceof AntiUndead.Husk && event.getSource().getEntity() instanceof AntiUndead.Abyssal anti) {
            if (world.getDifficulty() != Difficulty.HARD && (world.getDifficulty() != Difficulty.NORMAL || anti.getRandom().nextBoolean())) return;
            var undead = ANTI_ABYSSALZOMBIE.get().create(world, null, null, victim.blockPosition(), MobSpawnType.CONVERSION, false, false);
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
        var converted = ZOMBIE.get().create(world, null, null, victim.blockPosition(), MobSpawnType.CONVERSION, false, false);
        if (converted == null) return;
        converted.moveTo(victim.getX(), victim.getY(), victim.getZ(), victim.getYRot(), victim.getXRot());
        if (victim.isBaby()) converted.setBaby(true);
        if (world.addFreshEntity(converted)) world.levelEvent(1026, killer.blockPosition(), 0);
    }

    static void pierce(Mob attacker, Entity target, float amount) {
        if (target instanceof Player && hardcore.get()) {
            var holder = attacker.level().registryAccess().registryOrThrow(Registries.DAMAGE_TYPE).getHolderOrThrow(PIERCING);
            target.hurt(new DamageSource(holder, attacker), amount * amplifier.get().floatValue());
        }
    }
}
