package com.hp.compat.mod_abyssalcraft_modern_compat;

import java.util.*;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.*;
import net.minecraft.world.item.alchemy.*;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.DefaultDataComponentsBoundEvent;
import net.neoforged.neoforge.event.furnace.FurnaceFuelBurnTimeEvent;

final class CrystalRecipes {
    record Products(ItemStack first, ItemStack second, float experience) {
        Products(Item a, int count, Item b, int extra, float xp) {
            this(new ItemStack(a,count),extra == 0 ? ItemStack.EMPTY : new ItemStack(b,extra),xp);
        }
        int extra() { return second.getCount(); }
    }
    private static final Map<Item, Integer> FUELS = new IdentityHashMap<>();
    private static final List<String> RULES = Catalog.lines("crystallization");
    private static volatile Table modern = new Table(), classic = new Table();
    private static volatile Table extensions = new Table();
    private static final TagKey<Item> CRYSTALS = tag("abyssalcraft:bag_crystals");

    private static Item item(String name) {
        if (name.equals("-")) return Items.AIR;
        var key = Identifier.parse(name);
        if (!BuiltInRegistries.ITEM.containsKey(key)) throw new IllegalArgumentException("Unregistered crystallizer item: " + name);
        return BuiltInRegistries.ITEM.getValue(key);
    }
    private static TagKey<Item> tag(String name) { return TagKey.create(Registries.ITEM, Identifier.parse(name)); }
    static void prepare() {
        for (String line : Catalog.lines("crystallizer_fuels")) {
            var v = line.split(" ");
            FUELS.put(item(v[0]), Integer.parseInt(v[1]));
        }
        NeoForge.EVENT_BUS.addListener((DefaultDataComponentsBoundEvent event) -> {
            if (event.shouldUpdateStaticData()) refresh();
        });
    }
    private static void refresh() {
        Table nextModern = new Table(), nextClassic = new Table();
        for (String line : RULES) {
            String[] v = line.split(" ");
            Products outputs = new Products(item(v[2]), Integer.parseInt(v[3]), item(v[4]),
                    Integer.parseInt(v[5]), Float.parseFloat(v[6]));
            if (!v[0].equals("classic")) nextModern.add(v[1], outputs);
            if (!v[0].equals("rework")) nextClassic.add(v[1], outputs);
        }
        var extra = new Table();
        CompatMessages.resolve(false, extra::add);
        modern = nextModern;
        classic = nextClassic;
        extensions = extra;
    }
    static void classicFuel(FurnaceFuelBurnTimeEvent event) {
        if (!ModuleOption.enabled("crystalRework") && (event.getItemStack().is(CRYSTALS) || CompatMessages.crystals.contains(event.getItemStack().getItem()))) event.setBurnTime(1000);
    }
    static int fuel(ItemStack stack) {
        if (stack.isEmpty()) return 0;
        // 经典模式的原始事件最后一次赋值覆盖各类水晶的早期赋值。
        if (!ModuleOption.enabled("crystalRework") && (stack.is(CRYSTALS) || CompatMessages.crystals.contains(stack.getItem()))) return 1000;
        return FUELS.getOrDefault(stack.getItem(), 0);
    }
    private static Table current() { return ModuleOption.enabled("crystalRework") ? modern : classic; }
    static Set<Item> inputs() {
        var table = current();
        var inputs = new LinkedHashSet<>(table.direct.keySet());
        for (var key : table.tagged.keySet())
            for (var entry : net.minecraft.core.registries.BuiltInRegistries.ITEM.getTagOrEmpty(key)) inputs.add(entry.value());
        inputs.addAll(extensions.direct.keySet());
        for (var key : extensions.tagged.keySet())
            for (var entry : net.minecraft.core.registries.BuiltInRegistries.ITEM.getTagOrEmpty(key)) inputs.add(entry.value());
        if (table.water != null) inputs.add(Items.POTION);
        return inputs;
    }
    static Products get(ItemStack stack) {
        if (stack.isEmpty()) return null;
        var table = current();
        var extra = extensions;
        var override = extra.direct.get(stack.getItem());
        if (override != null) return override;
        for (var entry : extra.tagged.entrySet()) if (stack.is(entry.getKey())) return entry.getValue();
        if (stack.is(Items.POTION)) return stack.getOrDefault(DataComponents.POTION_CONTENTS, PotionContents.EMPTY).is(Potions.WATER) ? table.water : null;
        var item = stack.getItem();
        var direct = table.direct.get(item);
        if (direct != null) return direct;
        // 仅在首次看到一个物品时扫描标签。数据包重载后刷新匹配结果。
        return table.resolved.computeIfAbsent(item, ignored -> {
            for (var entry : table.tagged.entrySet()) if (stack.is(entry.getKey())) return Optional.of(entry.getValue());
            return Optional.empty();
        }).orElse(null);
    }
    static float experience(ItemStack stack) { return extensions.xp.getOrDefault(stack.getItem(),current().xp.getOrDefault(stack.getItem(), 0F)); }
    private static final class Table {
        private final Map<Item, Products> direct = new IdentityHashMap<>();
        private final Map<TagKey<Item>, Products> tagged = new LinkedHashMap<>();
        private final Map<Item, Optional<Products>> resolved = new java.util.concurrent.ConcurrentHashMap<>();
        private final Map<Item, Float> xp = new IdentityHashMap<>();
        private Products water;
        void add(String input, Products outputs) {
            if (input.equals("water_potion")) water = outputs;
            else if (input.startsWith("#")) tagged.put(tag(input.substring(1)), outputs);
            else direct.put(item(input), outputs);
            xp.putIfAbsent(outputs.first.getItem(), outputs.experience);
        }
    }
}
