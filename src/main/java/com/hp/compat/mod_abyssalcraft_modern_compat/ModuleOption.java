package com.hp.compat.mod_abyssalcraft_modern_compat;

import com.google.gson.JsonObject;
import java.util.*;
import net.minecraft.resources.ResourceLocation;
import net.minecraftforge.common.ForgeConfigSpec;
import net.minecraftforge.common.crafting.CraftingHelper;
import net.minecraftforge.common.crafting.conditions.ICondition;
import net.minecraftforge.common.crafting.conditions.IConditionSerializer;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegisterEvent;

// 关闭模块时保留已有存档的注册名，停止显示和配方加载。
record ModuleOption(String option) implements ICondition {
    private static final ResourceLocation ID = ResourceLocation.fromNamespaceAndPath(Catalog.NS, "module");
    private static final Map<String, ForgeConfigSpec.BooleanValue> FLAGS = new HashMap<>();
    private static final Set<String> PLATES = Set.of("ironp", "dirtyplate", "cloth", "mre", "beefp",
            "porkp", "chickenp", "fishp", "friedegg", "eggp");
    static ForgeConfigSpec.DoubleValue overlay;

    static void configure(ForgeConfigSpec.Builder builder) {
        for (String name : List.of("foodstuff", "upgradeKits", "crystalRework", "smeltingRecipes", "armorPotionEffects", "nightVisionEverywhere", "plagueEnchantments", "lootTableContent"))
            FLAGS.put(name, builder.define(name, true));
        for (String key : List.of("abyssal_stone_brick_slab", "abyssal_stone_brick_stairs", "abyssal_cobblestone_stairs"))
            FLAGS.put(key, builder.define(key, true));
        for (String key : List.of("darkstone_slab", "darklands_oak_stairs", "darklands_oak_slab",
                "darkstone_brick_slab", "darkstone_cobblestone_slab", "darkstone_brick_stairs",
                "darkstone_cobblestone_stairs", "darkstone_cobblestone_wall", "dreadstone_brick_stairs"))
            FLAGS.put(key, builder.define(key, true));
        for (var spell : Scroll.Spell.ALL) FLAGS.put(spell.option(), builder.define(spell.option(), true));
        Afflictions.configure(builder);
        FLAGS.put("ethaxium_brick_stairs", builder.define("ethaxium_brick_stairs", true));
        FLAGS.put("displayItemNames", builder.define("displayItemNames", false));
        FLAGS.put("noPotionClouds", builder.define("noPotionClouds", false));
        overlay = builder.defineInRange("depthsHelmetOverlayOpacity", 1.0D, 0.5D, 1.0D);
    }

    static boolean enabled(String name) {
        return Objects.requireNonNull(FLAGS.get(name), name).get();
    }

    static boolean visible(String name) {
        if (PLATES.contains(name)) return enabled("foodstuff");
        return !Equipment.isKit(name) || enabled("upgradeKits");
    }

    static void register(IEventBus bus) {
        bus.addListener((RegisterEvent event) -> {
            if (event.getRegistryKey().equals(ForgeRegistries.Keys.RECIPE_SERIALIZERS))
                CraftingHelper.register(new Serializer());
        });
    }

    @Override public ResourceLocation getID() { return ID; }
    @Override public boolean test(IContext context) { return enabled(option); }

    private static final class Serializer implements IConditionSerializer<ModuleOption> {
        @Override public ResourceLocation getID() { return ID; }
        @Override public ModuleOption read(JsonObject json) { return new ModuleOption(json.get("option").getAsString()); }
        @Override public void write(JsonObject json, ModuleOption value) { json.addProperty("option", value.option); }
    }
}
