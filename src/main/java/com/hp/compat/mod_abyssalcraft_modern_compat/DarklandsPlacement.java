package com.hp.compat.mod_abyssalcraft_modern_compat;

import com.mojang.datafixers.util.Pair;
import java.util.*;
import java.util.function.Function;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.*;
import net.minecraft.world.level.biome.*;
import net.neoforged.neoforge.common.ModConfigSpec;

public final class DarklandsPlacement {
    private static final List<String> REGIONS = List.of("darklands", "darklands_forest", "darklands_plains",
            "darklands_hills", "darklands_mountains", "coralium_infested_swamp");
    private static final List<ModConfigSpec.BooleanValue> GENERATE = new ArrayList<>(), SPAWN = new ArrayList<>();
    private static final List<ModConfigSpec.IntValue> WEIGHTS = new ArrayList<>();

    static void configure(ModConfigSpec.Builder config) {
        config.push("biomeGeneration");
        for (String name : REGIONS) GENERATE.add(config.define(name, true));
        config.pop();
        config.push("biomeSpawning");
        for (String name : REGIONS) SPAWN.add(config.define(name, true));
        config.pop();
        config.push("biomeWeight");
        for (String name : REGIONS) WEIGHTS.add(config.defineInRange(name, name.equals("coralium_infested_swamp") ? 6 : 4, 0, 100));
        config.pop();
    }

    public static <T> Climate.ParameterList<T> apply(Function<ResourceKey<Biome>, T> lookup, Climate.ParameterList<T> original) {
        if (WEIGHTS.size() != REGIONS.size() || original.values().isEmpty()
                || !(original.values().get(0).getSecond() instanceof Holder<?>)) return original;
        if (SurfaceOres.spec == null || !SurfaceOres.spec.isLoaded()) return original;
        int[] weights = WEIGHTS.stream().mapToInt(ModConfigSpec.IntValue::get).toArray();
        for (int i = 0; i < weights.length; i++) if (!GENERATE.get(i).get()) weights[i] = 0;
        if (Arrays.stream(weights).sum() == 0) return original;
        List<T> regions = new ArrayList<>();
        for (String id : REGIONS) {
            ResourceKey<Biome> key = ResourceKey.create(Registries.BIOME, Identifier.fromNamespaceAndPath(Catalog.NS, id));
            T value;
            try {
                value = lookup.apply(key);
            } catch (IllegalStateException missing) {
                // 创建纯原版注册表或数据生成时不向其加入模组群系。
                return original;
            }
            if (value == null) return original;
            regions.add(value);
        }
        List<Pair<Climate.ParameterPoint, T>> entries = new ArrayList<>(original.values().size());
        boolean changed = false;
        for (var pair : original.values()) {
            var key = ((Holder<?>)pair.getSecond()).unwrapKey().orElse(null);
            int chosen = key == null || !key.identifier().getNamespace().equals("minecraft") ? -1 :
                    select(pair.getFirst(), key.identifier().getPath(), weights);
            if (chosen < 0) entries.add(pair);
            else {
                entries.add(Pair.of(pair.getFirst(), regions.get(chosen)));
                changed = true;
            }
        }
        return changed ? new Climate.ParameterList<>(entries) : original;
    }

    private static boolean allowed(Holder<Biome> biome) {
        var id = biome.unwrapKey().orElseThrow().identifier();
        int index = id.getNamespace().equals(Catalog.NS) ? REGIONS.indexOf(id.getPath()) : -1;
        return index < 0 || SPAWN.get(index).get();
    }

    // 只调整新存档的初始搜索中心，重生点、床和奖励箱仍交给原版。
    public static net.minecraft.world.level.ChunkPos spawn(net.minecraft.world.level.ChunkPos start,
                                                           net.minecraft.server.level.ServerLevel world) {
        if (SPAWN.stream().allMatch(ModConfigSpec.BooleanValue::get)) return start;
        var source = world.getChunkSource();
        var biomes = source.getGenerator().getBiomeSource();
        var sampler = source.randomState().sampler();
        int x = start.getMiddleBlockX(), z = start.getMiddleBlockZ(), y = world.getSeaLevel();
        if (allowed(biomes.getNoiseBiome(x >> 2, y >> 2, z >> 2, sampler))) return start;
        var candidate = biomes.findBiomeHorizontal(x, y, z, 2048, 8,
                b -> allowed(b) && !b.is(net.minecraft.tags.BiomeTags.IS_OCEAN) && !b.is(net.minecraft.tags.BiomeTags.IS_RIVER),
                world.getRandom(), true, sampler);
        return candidate == null ? start : net.minecraft.world.level.ChunkPos.containing(candidate.getFirst());
    }

    static int select(Climate.ParameterPoint p, String biome, int[] weights) {
        if (p.continentalness().min() < -1100 || p.depth().min() != p.depth().max()
                || p.depth().min() != 0 && p.depth().min() != 10000) return -1;
        switch (biome) {
            case "forest", "plains", "birch_forest", "dark_forest", "taiga", "old_growth_spruce_taiga",
                    "old_growth_pine_taiga", "windswept_forest", "windswept_hills", "windswept_gravelly_hills",
                    "meadow", "stony_peaks", "jagged_peaks", "grove", "savanna", "savanna_plateau" -> {}
            default -> { return -1; }
        }
        long middle = p.temperature().min() + p.temperature().max();
        if (middle < -9000 || middle > 11000) return -1;
        boolean cool = middle < -3000;
        int start = cool ? 3 : 0, end = cool ? 5 : 3;
        int swamp = cool || weights.length <= 5 ? 0 : weights[5];
        int total = swamp;
        for (int i = start; i < end; i++) total += weights[i];
        if (total == 0) return -1;
        // 两个地表深度端点使用相同抽签结果，防止同一气候带在上下层断开。
        int hash = Objects.hash(p.temperature(), p.humidity(), p.continentalness(), p.erosion(), p.weirdness(), p.offset());
        hash = (hash ^ hash >>> 16) * 0x7feb352d;
        hash = (hash ^ hash >>> 15) * 0x846ca68b;
        int roll = Math.floorMod(hash ^ hash >>> 16, Math.max(100, total));
        for (int i = start; i < end; i++) {
            roll -= weights[i];
            if (roll < 0) return i;
        }
        return roll < swamp ? 5 : -1;
    }
}
