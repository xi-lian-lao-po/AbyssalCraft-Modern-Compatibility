package com.hp.compat.mod_abyssalcraft_modern_compat;

import java.util.HashMap;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.feature.*;
import net.minecraft.world.level.levelgen.feature.configurations.NoneFeatureConfiguration;
import net.minecraft.world.level.levelgen.feature.configurations.OreConfiguration;
import net.minecraft.world.level.levelgen.structure.templatesystem.BlockMatchTest;
import net.neoforged.neoforge.common.ModConfigSpec;

final class RealmFeatures extends Feature<NoneFeatureConfiguration> {
    private static final Map<String, ModConfigSpec.BooleanValue> enabled = new HashMap<>();
    private final BranchingTree trees = new BranchingTree(true);
    private final boolean surface;

    static void configure(ModConfigSpec.Builder spec) {
        for (String option : new String[]{"CoraliumLake", "AbyssalWastelandPillars", "AbyssalWastelandRuins", "LiquifiedCoraliumOre", "AbyssalCoraliumOre", "AbyssalNitreOre",
                "AbyssalIronOre", "AbyssalCopperOre", "AbyssalGoldOre", "AbyssalDiamondOre", "PearlescentCoraliumOre",
                "AbyssalTinOre", "DreadedAbyssalniteOre", "DreadlandsAbyssalniteOre", "DreadlandsStalagmite"})
            enabled.put(option, spec.define("generate" + option, true));
    }

    // 原版两种湖从中心减去八格开始向下找地面，悬链与遗迹则直接使用中心。
    static boolean wasteland(FeaturePlaceContext<?> ctx) {
        var level = ctx.level();
        var origin = ctx.origin();
        var rng = ctx.random();
        boolean placed = false;
        if (enabled.get("CoraliumLake").get() && rng.nextInt(6) == 0)
            placed = CoralSwamp.lake(level, rng, origin.offset(rng.nextInt(16), rng.nextInt(128), rng.nextInt(16)), "cwater");
        if (rng.nextFloat() < .15F)
            placed |= CoralSwamp.lake(level, rng, origin.offset(rng.nextInt(16), rng.nextInt(128), rng.nextInt(16)), "abystone");
        if (enabled.get("AbyssalWastelandPillars").get())
            placed |= WastelandRuins.chains(level, origin.offset(8 + rng.nextInt(16), 0, 8 + rng.nextInt(16)), rng);
        if (enabled.get("AbyssalWastelandRuins").get())
            placed |= WastelandRuins.small(level, origin.offset(8 + rng.nextInt(16), 0, 8 + rng.nextInt(16)), rng);
        return placed;
    }

    RealmFeatures(boolean surface) {
        super(NoneFeatureConfiguration.CODEC);
        this.surface = surface;
    }

    @Override public boolean place(FeaturePlaceContext<NoneFeatureConfiguration> ctx) {
        var world = ctx.level();
        var key = world.getBiome(ctx.origin().offset(8, 63, 8)).unwrapKey().orElseThrow().identifier();
        if (!key.getNamespace().equals(Catalog.NS)) return false;
        String id = key.getPath();
        boolean waste = id.equals("abyssal_wastelands"), purified = id.equals("purified_dreadlands");
        if (!waste && !purified && !id.equals("dreadlands") && !id.equals("dreadlands_forest")
                && !id.equals("dreadlands_mountains")) return false;
        if (!surface) return ores(ctx, waste, purified);
        var random = ctx.random();
        boolean placed = false;
        if (waste) {
            for (int i = 0; i < 5; i++) {
                if (random.nextInt(4) == 0) placed |= patch(ctx, "luminousthistle");
                if (random.nextInt(8) == 0) placed |= patch(ctx, "wastelandsthorn");
            }
        } else if (id.equals("dreadlands_forest")) {
            int count = random.nextFloat() < 0.1F ? 7 : 6;
            for (int i = 0; i < count; i++) {
                var root = world.getHeightmapPos(Heightmap.Types.WORLD_SURFACE_WG,
                        ctx.origin().offset(random.nextInt(16), 0, random.nextInt(16)));
                placed |= trees.place(NoneFeatureConfiguration.INSTANCE, world, ctx.chunkGenerator(), random, root);
            }
        } else if ((id.equals("dreadlands") || purified) && enabled.get("DreadlandsStalagmite").get()) {
            var root = world.getHeightmapPos(Heightmap.Types.WORLD_SURFACE_WG,
                    ctx.origin().offset(random.nextInt(16), 0, random.nextInt(16))).below();
            var stone = world.getBlockState(root);
            if (!stone.is(Vegetation.block("dreadstone")) && !stone.is(Vegetation.block("abydreadstone"))) return false;
            boolean blue = world.getBiome(root).unwrapKey().orElseThrow().identifier().getPath().equals("purified_dreadlands");
            var state = Vegetation.block(blue ? "abydreadstone" : "dreadstone").defaultBlockState();
            for (int x = -1; x <= 1; x++) for (int z = -1; z <= 1; z++) {
                int height = 7 - 2 * (Math.abs(x) + Math.abs(z)) + random.nextInt(5);
                for (int y = 0; y < height; y++) {
                    BlockPos pos = root.offset(x, y, z);
                    if (world.isOutsideBuildHeight(pos) || !world.ensureCanWrite(pos)) break;
                    var old = world.getBlockState(pos);
                    if (!(old.isAir() || old.is(Vegetation.block("dreadstone")) || old.is(Vegetation.block("abydreadstone")))) break;
                    placed |= world.setBlock(pos, state, 2);
                }
            }
        }
        return placed;
    }

    private static boolean patch(FeaturePlaceContext<?> ctx, String id) {
        WorldGenLevel world = ctx.level();
        var random = ctx.random();
        var center = world.getHeightmapPos(Heightmap.Types.WORLD_SURFACE_WG,
                ctx.origin().offset(random.nextInt(16), 0, random.nextInt(16)));
        if (center.getY() <= 0) return false;
        var start = center.atY(random.nextInt(center.getY()*2));
        var state = Vegetation.block(id).defaultBlockState();
        boolean placed = false;
        for (int i = 0; i < 64; i++) {
            var pos = start.offset(random.nextInt(8)-random.nextInt(8), random.nextInt(4)-random.nextInt(4),
                    random.nextInt(8)-random.nextInt(8));
            if (!world.isOutsideBuildHeight(pos) && world.isEmptyBlock(pos) && state.canSurvive(world, pos))
                placed |= world.setBlock(pos, state, 2);
        }
        return placed;
    }

    private static boolean ores(FeaturePlaceContext<?> ctx, boolean waste, boolean purified) {
        boolean placed;
        if (waste) {
            int count = 3 + ctx.random().nextInt(6);
            placed = veins(ctx, "LiquifiedCoraliumOre", "abylcorore", 8, 1, 4, 30);
            placed |= veins(ctx, "AbyssalCoraliumOre", "abycorore", count + 5, 2, 8, 75);
            placed |= veins(ctx, "AbyssalNitreOre", "abynitore", 8, 2, 6, 60);
            placed |= veins(ctx, "AbyssalIronOre", "abyiroore", 8, 2, 6, 60);
            placed |= veins(ctx, "AbyssalCopperOre", "abycopore", 8, 2, 6, 60);
            placed |= veins(ctx, "AbyssalGoldOre", "abygolore", 5, 2, 3, 35);
            placed |= veins(ctx, "AbyssalDiamondOre", "abydiaore", 5, 1, 4, 20);
            placed |= veins(ctx, "PearlescentCoraliumOre", "abypcorore", count, 1, 4, 15);
            placed |= veins(ctx, "AbyssalTinOre", "abytinore", 8, 2, 6, 60);
        } else {
            placed = veins(ctx, "DreadedAbyssalniteOre", "dreadore", 8, 4, 12, 60);
            placed |= veins(ctx, "", "abydreadstone", 3, 16, 0, 55);
            if (purified) {
                placed |= veins(ctx, "DreadlandsAbyssalniteOre", "abydreadore", 10, 8, 12, 60);
                placed |= veins(ctx, "", "abydreadstone", 7, 48, 0, 64);
                placed |= veins(ctx, "", "abydreadstone", 7, 36, 0, 64);
                placed |= veins(ctx, "", "abydreadstone", 7, 24, 0, 64);
                placed |= veins(ctx, "DreadlandsAbyssalniteOre", "abydreadore", 8, 2, 4, 55);
            }
        }
        return placed;
    }

    private static boolean veins(FeaturePlaceContext<?> ctx, String option, String id, int count, int base, int extra, int range) {
        if (!option.isEmpty() && !enabled.get(option).get()) return false;
        var host = new BlockMatchTest(Vegetation.block(id.contains("dread") ? "dreadstone" : "abystone"));
        var output = Vegetation.block(id).defaultBlockState();
        var random = ctx.random();
        boolean placed = false;
        for (int i = 0; i < count + (id.equals("abycorore") ? random.nextInt(3) : 0); i++) {
            int size = base + (extra == 0 ? 0 : random.nextInt(extra));
            var pos = ctx.origin().offset(random.nextInt(16), 5 + random.nextInt(range), random.nextInt(16));
            placed |= Feature.ORE.place(new OreConfiguration(host, output, size), ctx.level(), ctx.chunkGenerator(), random, pos);
        }
        return placed;
    }
}
