package com.hp.compat.mod_abyssalcraft_modern_compat;

import com.mojang.datafixers.util.Pair;
import java.util.*;
import java.util.function.Function;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.*;
import net.minecraft.world.level.biome.*;
import net.minecraftforge.common.ForgeConfigSpec;

public final class DarklandsPlacement {
    private static final List<String> REGIONS = List.of("darklands", "darklands_forest", "darklands_plains",
            "darklands_hills", "darklands_mountains", "coralium_infested_swamp");
    private static final List<ForgeConfigSpec.IntValue> WEIGHTS = new ArrayList<>();

    static void configure(ForgeConfigSpec.Builder config) {
        config.push("biomeWeight");
        for (String name : REGIONS) WEIGHTS.add(config.defineInRange(name, name.equals("coralium_infested_swamp") ? 6 : 4, 0, 100));
        config.pop();
    }

    public static <T> Climate.ParameterList<T> apply(Function<ResourceKey<Biome>, T> lookup, Climate.ParameterList<T> original) {
        if (WEIGHTS.size() != REGIONS.size() || original.values().isEmpty()
                || !(original.values().get(0).getSecond() instanceof Holder<?>)) return original;
        if (SurfaceOres.spec == null || !SurfaceOres.spec.isLoaded()) return original;
        int[] weights = WEIGHTS.stream().mapToInt(ForgeConfigSpec.IntValue::get).toArray();
        if (Arrays.stream(weights).sum() == 0) return original;
        List<T> regions = new ArrayList<>();
        for (String id : REGIONS) {
            ResourceKey<Biome> key = ResourceKey.create(Registries.BIOME, ResourceLocation.fromNamespaceAndPath(Catalog.NS, id));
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
            int chosen = key == null || !key.location().getNamespace().equals("minecraft") ? -1 :
                    select(pair.getFirst(), key.location().getPath(), weights);
            if (chosen < 0) entries.add(pair);
            else {
                entries.add(Pair.of(pair.getFirst(), regions.get(chosen)));
                changed = true;
            }
        }
        return changed ? new Climate.ParameterList<>(entries) : original;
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
