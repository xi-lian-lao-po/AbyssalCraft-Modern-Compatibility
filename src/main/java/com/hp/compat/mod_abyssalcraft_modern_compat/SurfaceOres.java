package com.hp.compat.mod_abyssalcraft_modern_compat;

import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.tags.BiomeTags;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.level.levelgen.feature.*;
import net.minecraft.world.level.levelgen.feature.configurations.NoneFeatureConfiguration;
import net.minecraft.world.level.levelgen.feature.configurations.OreConfiguration;
import net.minecraft.world.level.levelgen.structure.templatesystem.TagMatchTest;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.config.ModConfig;
import net.neoforged.neoforge.common.ModConfigSpec;
import net.neoforged.neoforge.common.Tags;
import net.neoforged.neoforge.registries.DeferredRegister;

final class SurfaceOres extends Feature<NoneFeatureConfiguration> {
    private static final DeferredRegister<Feature<?>> FEATURES = DeferredRegister.create(Registries.FEATURE, Catalog.NS);
    static ModConfigSpec spec;
    private static final ModConfigSpec.Builder CONFIG = new ModConfigSpec.Builder();
    private static final ModConfigSpec.ConfigValue<java.util.List<? extends String>> ORE_BLACKLIST =
            CONFIG.defineListAllowEmpty("oreGenDimBlacklist", java.util.List.<String>of(),
                    value -> value instanceof String id && net.minecraft.resources.Identifier.tryParse(id) != null);
    static final ModConfigSpec.BooleanValue NUCLEAR_ANTI = CONFIG.define("nuclearAntimatterExplosions", false);
    static final ModConfigSpec.IntValue ANTI_SIZE = CONFIG.defineInRange("antimatterExplosionSize", 80, 40, 200);
    static final ModConfigSpec.IntValue ODB_SIZE = CONFIG.defineInRange("odbExplosionSize", 160, 80, 800);
    static final ModConfigSpec.BooleanValue DISABLE_DREAD_SPREAD = CONFIG.define("disableDreadlandsSpread", false);
    static final ModConfigSpec.BooleanValue AMPLIFIED = CONFIG.define("useAmplifiedWorldType", true);
    static final ModConfigSpec.BooleanValue PURGE_SPAWNS = CONFIG.define("purgeMobSpawns", false);
    static final ModConfigSpec.BooleanValue SYNC_BOOK = CONFIG.define("syncDataOnBookOpening", true);
    static final ModConfigSpec.IntValue SYNC_DELAY = CONFIG.defineInRange("knowledgeSyncDelay", 60, 20, 400);
    static final ModConfigSpec.BooleanValue NO_ODB = CONFIG.define("disableODBExplosions", false);
    static final ModConfigSpec.IntValue PORTAL_COOLDOWN = CONFIG.defineInRange("portalCooldown", 100, 10, 300);
    static final ModConfigSpec.BooleanValue PORTAL_NEAR_PLAYER = CONFIG.define("portalSpawnsNearPlayer", true);
    static final ModConfigSpec.BooleanValue TRANSMUTE = CONFIG.define("liquidCoraliumTransmutation", true);
    static final ModConfigSpec.BooleanValue POLLUTE_OCEAN = CONFIG.define("oceanicCoraliumPollution", false);
    static final ModConfigSpec.BooleanValue UPWARD_CORAL = CONFIG.define("liquidCoraliumPhysics", false);
    static final ModConfigSpec.BooleanValue DISSOLVE_ITEMS = CONFIG.define("antiItemDisintegration", true);
    static final ModConfigSpec.ConfigValue<java.util.List<? extends String>> RITUAL_DIMENSIONS =
            CONFIG.defineListAllowEmpty("ritualDimensions", java.util.List.<String>of(),
                    v -> v instanceof String text && text.matches("[a-z0-9_.-]+:[a-z0-9_./-]+=[0-4]"));
    static final ModConfigSpec.IntValue CORRUPTION_RANGE = CONFIG.defineInRange("corruptionRitualRange", 32, 3, 100);
    static final ModConfigSpec.IntValue CLEANSING_RANGE = CONFIG.defineInRange("cleansingRitualRange", 32, 3, 100);
    static final ModConfigSpec.IntValue PURGING_RANGE = CONFIG.defineInRange("purgingRitualRange", 32, 3, 100);
    static final ModConfigSpec.IntValue CURING_RANGE = CONFIG.defineInRange("curingRitualRange", 32, 3, 100);
    static final ModConfigSpec.IntValue MAX_RITUAL_ENCHANT = CONFIG.defineInRange("enchantmentMaxLevel", 10, 1, 100);
    static final ModConfigSpec.BooleanValue ENCHANT_BOOKS = CONFIG.define("enchantBooks", true);
    static final ModConfigSpec.BooleanValue MERGED_BOOKS = CONFIG.define("enchantMergedBooks", true);
    static final ModConfigSpec.BooleanValue BLOCK_PARTICLES = CONFIG.define("particleBlock", true);
    static final ModConfigSpec.BooleanValue ENTITY_PARTICLES = CONFIG.define("particleEntity", true);
    static final ModConfigSpec.BooleanValue OOZE_EXPIRES = CONFIG.define("oozeExpire", true);
    static final ModConfigSpec.BooleanValue NO_DISRUPTIONS = CONFIG.define("disableDisruptions", false);
    static final ModConfigSpec.BooleanValue ABYSSALNITE = CONFIG.define("generateAbyssalniteOre", true);
    static final ModConfigSpec.BooleanValue SPREAD = CONFIG.define("dreadGrassSpread", true);
    static final ModConfigSpec.BooleanValue LAKES = CONFIG.define("generateAntimatterLake", true);
    static final ModConfigSpec.BooleanValue CORALIUM = CONFIG.define("generateCoraliumOre", true);
    private static final ModConfigSpec.BooleanValue NITRE = CONFIG.define("generateNitreOre", true);
    private static final ModConfigSpec.IntValue VEINS = CONFIG.defineInRange("coraliumVeins", 12, 0, 128);
    private static final ModConfigSpec.IntValue SIZE = CONFIG.defineInRange("coraliumVeinSize", 8, 1, 64);
    private static final ModConfigSpec.IntValue HEIGHT = CONFIG.defineInRange("coraliumMaxHeightExclusive", 40, 1, 320);
    private static final TagMatchTest STONE = new TagMatchTest(BlockTags.STONE_ORE_REPLACEABLES);

    private SurfaceOres() { super(NoneFeatureConfiguration.CODEC); }

    static void register(IEventBus bus, ModContainer container) {
        FEATURES.register("surface_ores", SurfaceOres::new);
        FEATURES.register("darklands_oak", () -> new BranchingTree(false));
        FEATURES.register("dreadlands_tree", () -> new BranchingTree(true));
        FEATURES.register("coralium_swamp", CoralSwamp::new);
        FEATURES.register("darklands_stone", () -> new DarklandsFeatures(false));
        FEATURES.register("darklands_trees", () -> new DarklandsFeatures(true));
        FEATURES.register("darklands_ruins", DarklandsRuins::new);
        FEATURES.register("realm_ores", () -> new RealmFeatures(false));
        FEATURES.register("realm_surface", () -> new RealmFeatures(true));
        FEATURES.register("shoggoth_lair", ShoggothLair::new);
        FEATURES.register("omothol_city", OmotholCity::new);
        FEATURES.register(bus);
        VillagePalette.PROCESSORS.register(bus);
        ModuleOption.configure(CONFIG);
        DarklandsPlacement.configure(CONFIG);
        DarklandsRuins.configure(CONFIG);
        RealmFeatures.configure(CONFIG);
        AbyssalMobs.configure(CONFIG);
        GatekeeperForce.configure(CONFIG);
        EncounterBlock.configure(CONFIG);
        ShoggothLair.configure(CONFIG);
        OmotholCity.configure(CONFIG);
        spec = CONFIG.build();
        container.registerConfig(ModConfig.Type.COMMON, spec);
    }

    // 26.1.2 已移除 DimensionType#natural()，改按固定时间、天空光照与床规则还原自然维度判定。
    static boolean natural(net.minecraft.world.level.dimension.DimensionType type) {
        return !type.hasFixedTime() && type.hasSkyLight()
                && !type.attributes().applyModifier(
                        net.minecraft.world.attribute.EnvironmentAttributes.BED_RULE,
                        net.minecraft.world.attribute.EnvironmentAttributes.BED_RULE.defaultValue()).explodes();
    }

    @Override public boolean place(FeaturePlaceContext<NoneFeatureConfiguration> ctx) {
        var dimension = ctx.level().getLevel().dimension();
        if (!natural(ctx.level().dimensionType()) || ORE_BLACKLIST.get().stream().anyMatch(
                id -> dimension.identifier().equals(net.minecraft.resources.Identifier.tryParse(id)))) return false;
        boolean placed = false;
        if (CORALIUM.get()) {
            int attempts = VEINS.get();
            var ore = ore("coraliumore", SIZE.get());
            placed |= coralium(ctx, ore, attempts / 2, true);
            placed |= coralium(ctx, ore, attempts, false);
        }
        if (NITRE.get()) {
            var random = ctx.random();
            for (int i = 0; i < 3; i++) {
                var vein = ore("nitreore", 4 + random.nextInt(2));
                var pos = sample(ctx, 30);
                placed |= Feature.ORE.place(vein, ctx.level(), ctx.chunkGenerator(), random, pos);
            }
        }
        return placed;
    }

    static OreConfiguration ore(String id, int size) {
        return new OreConfiguration(STONE, Materials.blocks.get(id).get().defaultBlockState(), size);
    }

    private static BlockPos sample(FeaturePlaceContext<?> ctx, int ceiling) {
        var rand = ctx.random();
        return new BlockPos(ctx.origin().getX() + rand.nextInt(16), rand.nextInt(ceiling),
                ctx.origin().getZ() + rand.nextInt(16));
    }

    private static boolean coralium(FeaturePlaceContext<?> ctx, OreConfiguration ore, int attempts, boolean swamp) {
        boolean placed = false;
        for (int i = 0; i < attempts; i++) {
            var pos = sample(ctx, HEIGHT.get());
            var biome = ctx.level().getBiome(new BlockPos(pos.getX(), 0, pos.getZ()));
            if (swamp ? !biome.is(Tags.Biomes.IS_SWAMP) : !biome.is(BiomeTags.IS_OCEAN)) continue;
            if (!swamp && biome.is(BiomeTags.IS_DEEP_OCEAN)) pos = pos.below(20);
            placed |= Feature.ORE.place(ore, ctx.level(), ctx.chunkGenerator(), ctx.random(), pos);
        }
        return placed;
    }
}
