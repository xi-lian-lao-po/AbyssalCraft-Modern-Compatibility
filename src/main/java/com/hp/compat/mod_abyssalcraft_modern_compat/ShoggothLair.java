package com.hp.compat.mod_abyssalcraft_modern_compat;

import java.util.*;
import net.minecraft.core.*;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.*;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.feature.*;
import net.minecraft.world.level.levelgen.feature.configurations.NoneFeatureConfiguration;
import net.minecraft.world.level.levelgen.structure.templatesystem.*;
import net.neoforged.neoforge.common.ModConfigSpec;
import net.neoforged.neoforge.common.Tags;

final class ShoggothLair extends Feature<NoneFeatureConfiguration> {
    private static ModConfigSpec.BooleanValue enabled, functional;
    private static ModConfigSpec.IntValue distance, swampRate, riverRate;
    private static ModConfigSpec.ConfigValue<List<? extends String>> blacklist;
    private final Map<ServerLevel, LairPlan> plans = new WeakHashMap<>();

    ShoggothLair() { super(NoneFeatureConfiguration.CODEC); }

    static void configure(ModConfigSpec.Builder config) {
        enabled = config.define("generateShoggothLairs", true);
        functional = config.define("generateStatuesInLairs", true);
        distance = config.defineInRange("shoggothLairGenerationDistance", 100, 40, 1000);
        swampRate = config.defineInRange("shoggothLairSpawnRate", 35, 0, 1000);
        riverRate = config.defineInRange("shoggothLairSpawnRateRivers", 30, 0, 1000);
        blacklist = config.defineListAllowEmpty("structureGenDimBlacklist", List.<String>of(),
                value -> value instanceof String name && ResourceLocation.tryParse(name) != null);
    }

    static boolean blocked(String world) {
        return blacklist.get().stream().anyMatch(id -> world.equals(ResourceLocation.tryParse(id).toString()));
    }

    @Override public boolean place(FeaturePlaceContext<NoneFeatureConfiguration> ctx) {
        var world = ctx.level();
        var level = world.getLevel();
        String key = level.dimension().location().toString();
        int realm = GatewayRoute.WORLDS.indexOf(key);
        boolean terrain = realm == 1 && RealmFeatures.wasteland(ctx);
        return lair(ctx, world, level, key, realm) || terrain;
    }

    private boolean lair(FeaturePlaceContext<NoneFeatureConfiguration> ctx, WorldGenLevel world, ServerLevel level, String key, int realm) {
        if (realm != 3 && !enabled.get()) return false;
        if (realm <= 0 && (!world.dimensionType().natural() || blocked(key))) return false;
        var random = ctx.random();
        var pos = world.getHeightmapPos(Heightmap.Types.WORLD_SURFACE_WG,
                ctx.origin().offset(random.nextInt(16) + 8, 0, random.nextInt(2) + 28));
        int rate = realm == 3 ? 100 : 200;
        if (realm <= 0) {
            var biome = world.getBiome(pos);
            if (biome.is(Tags.Biomes.IS_SWAMP)) rate = swampRate.get();
            else if (biome.is(BiomeTags.IS_RIVER) && !biome.is(BiomeTags.IS_OCEAN)) rate = riverRate.get();
            else return false;
        }
        if (world.getBlockState(pos).getBlock() instanceof BushBlock) pos = pos.below();
        if (rate <= 0 || random.nextInt(rate) != 0 || world.isEmptyBlock(pos.north(13))
                || world.isEmptyBlock(pos.north(20)) || world.isEmptyBlock(pos.north(27))) return false;
        while (world.isEmptyBlock(pos) && pos.getY() > world.getMinBuildHeight() + 2) pos = pos.below();
        var base = world.getBlockState(pos);
        if (base.isAir() || base.is(BlockTags.LEAVES) || base.is(BlockTags.LOGS) || base.is(BlockTags.PLANKS)
                || base.is(Blocks.VINE) || base.is(Blocks.CACTUS) || base.getBlock() instanceof VineBlock) return false;
        if (!base.getFluidState().isEmpty())
            while (pos.getY() < world.getMaxBuildHeight() - 1 && !world.isEmptyBlock(pos.above())) pos = pos.above();
        if (pos.getY() - 9 < world.getMinBuildHeight()) return false;
        LairPlan plan;
        synchronized (plans) {
            plan = plans.computeIfAbsent(level, ignored -> new LairPlan());
        }
        var site = plan.reserve(pos.getX(), pos.getZ(), distance.get(), random::nextInt);
        if (site == null) return false;
        boolean placed = false;
        try {
            var id = ResourceLocation.fromNamespaceAndPath(Catalog.NS, "shoggothlair/shoggothlair_" + site.type());
            var template = level.getServer().getStructureManager().get(id).orElse(null);
            if (template == null) return false;
            var origin = new BlockPos(site.x(), pos.getY() - 9, site.z());
            var end = origin.offset(template.getSize()).offset(-1, -1, -1);
            if (end.getY() >= world.getMaxBuildHeight() || !world.ensureCanWrite(origin) || !world.ensureCanWrite(end))
                return false;
            var settings = new StructurePlaceSettings().setLiquidSettings(LiquidSettings.IGNORE_WATERLOGGING).setIgnoreEntities(true)
                    .addProcessor(BlockIgnoreProcessor.STRUCTURE_BLOCK);
            if (!template.placeInWorld(world, origin, origin, settings, random, 2)) return false;
            // 保留原模板的数据标记散列顺序，先处理雕像，再用独立的区域随机源设置生物质冷却。
            var markers = new HashMap<BlockPos, String>();
            for (var info : template.filterBlocks(origin, settings, Blocks.STRUCTURE_BLOCK)) {
                if (info.nbt() != null) markers.put(info.pos(), info.nbt().getString("metadata"));
            }
            decorate(world, random, site.type(), markers);
            placed = true;
            return true;
        } finally {
            if (!placed) plan.cancel(site);
        }
    }

    private static void decorate(WorldGenLevel world, RandomSource random, int type, Map<BlockPos, String> markers) {
        for (var entry : markers.entrySet()) {
            String face = LairPlan.facing(type, entry.getValue());
            if (face == null) continue;
            String statue = LairPlan.statue(functional.get(), random::nextInt);
            var state = statue == null ? Vegetation.block("monolithstone").defaultBlockState()
                    : Vegetation.block(Catalog.LEGACY.get(statue)).defaultBlockState()
                            .setValue(HorizontalDirectionalBlock.FACING, Direction.byName(face));
            world.setBlock(entry.getKey(), state, 2);
        }
        for (var entry : markers.entrySet()) {
            if (!entry.getValue().startsWith("bm")) continue;
            var pos = entry.getKey();
            world.setBlock(pos, Vegetation.block("shoggothbiomass").defaultBlockState(), 2);
            if (world.getBlockEntity(pos) instanceof EncounterBlock.Trigger trigger)
                trigger.setCooldown(world.getRandom().nextInt(100));
        }
    }
}
