package com.hp.compat.mod_abyssalcraft_modern_compat;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.*;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.common.ModConfigSpec;
import net.neoforged.neoforge.common.conditions.ICondition;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.registries.NeoForgeRegistries;

// 关闭模块时保留已有存档的注册名，停止显示和配方加载。
record ModuleOption(String option) implements ICondition {
    static final MapCodec<ModuleOption> CODEC = RecordCodecBuilder.mapCodec(instance -> instance.group(
            Codec.STRING.fieldOf("option").forGetter(ModuleOption::option)
    ).apply(instance, ModuleOption::new));
    private static final DeferredRegister<MapCodec<? extends ICondition>> CONDITIONS =
            DeferredRegister.create(NeoForgeRegistries.Keys.CONDITION_CODECS, Catalog.NS);
    private static final Map<String, ModConfigSpec.BooleanValue> FLAGS = new HashMap<>();
    private static final Set<String> PLATES = Set.of("ironp", "dirtyplate", "cloth", "mre", "beefp",
            "porkp", "chickenp", "fishp", "friedegg", "eggp");
    private static final Map<String, String> BUILDINGS = new LinkedHashMap<>();
    static {
        for (String row : Catalog.lines("building_options")) {
            String[] pair = row.split(" ");
            BUILDINGS.put(pair[0], pair[1]);
        }
    }
    static ModConfigSpec.DoubleValue overlay;

    static void configure(ModConfigSpec.Builder builder) {
        for (String name : List.of("foodstuff", "upgradeKits", "crystalRework", "smeltingRecipes", "armorPotionEffects", "nightVisionEverywhere", "plagueEnchantments", "lootTableContent"))
            FLAGS.put(name, builder.define(name, true));
        for (String key : BUILDINGS.values()) FLAGS.put(key, builder.define(key, true));
        for (var spell : Scroll.Spell.ALL) FLAGS.put(spell.option(), builder.define(spell.option(), true));
        Afflictions.configure(builder);
        FLAGS.put("displayItemNames", builder.define("displayItemNames", false));
        FLAGS.put("noPotionClouds", builder.define("noPotionClouds", false));
        overlay = builder.defineInRange("depthsHelmetOverlayOpacity", 1.0D, 0.5D, 1.0D);
    }

    static boolean enabled(String name) {
        return Objects.requireNonNull(FLAGS.get(name), name).get();
    }

    static boolean visible(String name) {
        String option = BUILDINGS.get(name);
        if (option != null) return enabled(option);
        if (PLATES.contains(name)) return enabled("foodstuff");
        return !Equipment.isKit(name) || enabled("upgradeKits");
    }

    static void register(IEventBus bus) {
        CONDITIONS.register("module", () -> CODEC);
        CONDITIONS.register(bus);
    }

    @Override public boolean test(IContext context) { return enabled(option); }
    @Override public MapCodec<? extends ICondition> codec() { return CODEC; }
}
