package com.hp.compat.mod_abyssalcraft_modern_compat;

import java.util.*;
import net.minecraft.core.registries.*;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.*;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.TagsUpdatedEvent;
import net.minecraftforge.fluids.FluidUtil;
import net.minecraftforge.registries.ForgeRegistries;

final class Transmutation {
    private static final Map<Item, Integer> FUELS = new IdentityHashMap<>();
    private static final List<String> RULES = Catalog.lines("transmutator_recipes");
    private static volatile Table classic = new Table(), rework = new Table();

    private static Item item(String key) {
        var name = ResourceLocation.parse(key);
        if (!ForgeRegistries.ITEMS.containsKey(name)) throw new IllegalArgumentException("Unknown transmutator item " + key);
        return ForgeRegistries.ITEMS.getValue(name);
    }

    static void prepare() {
        for (String row : Catalog.lines("transmutator_fuels")) {
            String[] v = row.split(" ");
            FUELS.put(item(v[0]), Integer.parseInt(v[1]));
        }
        MinecraftForge.EVENT_BUS.addListener((TagsUpdatedEvent event) -> {
            if (event.shouldUpdateStaticData()) refresh();
        });
    }

    private static void refresh() {
        Table nextClassic = new Table(), nextRework = new Table();
        CompatMessages.resolve(true,(input,output) -> {
            nextClassic.add(input,output);
            nextRework.add(input,output);
        });
        for (String row : RULES) {
            String[] fields = row.split(" ");
            Item output = resolve(fields[2]);
            if (output == null) continue;
            var product = new CrystalRecipes.Products(output, Integer.parseInt(fields[3]), Items.AIR, 0,
                    Float.parseFloat(fields[4]));
            if (!fields[0].equals("classic")) nextRework.add(fields[1], product);
            if (!fields[0].equals("rework")) nextClassic.add(fields[1], product);
        }
        classic = nextClassic;
        rework = nextRework;
    }

    private static Iterable<net.minecraft.core.Holder<Item>> group(String name) {
        return BuiltInRegistries.ITEM.getTagOrEmpty(TagKey.create(Registries.ITEM, ResourceLocation.parse(name.substring(1))));
    }

    private static Item resolve(String name) {
        if (!name.startsWith("#")) return item(name);
        for (var entry : group(name)) return entry.value();
        return null;
    }

    private static Table current() { return ModuleOption.enabled("crystalRework") ? rework : classic; }
    static Set<Item> inputs() { return current().results.keySet(); }
    static CrystalRecipes.Products get(ItemStack input) {
        return input.isEmpty() ? null : current().results.get(input.getItem());
    }
    static float experience(ItemStack result) { return current().xp.getOrDefault(result.getItem(), 0F); }

    static int fuel(ItemStack stack) {
        if (stack.isEmpty()) return 0;
        Integer burn = FUELS.get(stack.getItem());
        if (burn != null) return burn;
        var fluid = FluidUtil.getFluidContained(stack).orElse(null);
        if (fluid == null || !fluid.getFluid().isSame(AbyssalFluids.CORAL.source.get())) return 0;
        return (int)(fluid.getAmount() / 1000F * 20000F);
    }

    private static final class Table {
        final Map<Item, CrystalRecipes.Products> results = new IdentityHashMap<>();
        final Map<Item, Float> xp = new IdentityHashMap<>();
        void add(String key, CrystalRecipes.Products product) {
            if (key.startsWith("#")) {
                for (var entry : group(key)) results.putIfAbsent(entry.value(), product);
            } else results.putIfAbsent(item(key), product);
            xp.putIfAbsent(product.first().getItem(), product.experience());
        }
    }
}
