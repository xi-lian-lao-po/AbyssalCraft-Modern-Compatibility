package com.hp.compat.mod_abyssalcraft_modern_compat;

import java.util.*;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.registries.*;
import net.minecraft.nbt.*;
import net.minecraft.resources.Identifier;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.*;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.DefaultDataComponentsBoundEvent;

final class MatterRecipes {
    record Recipe(ItemStack output, Map<Item, Integer> costs) {
        Recipe(Item item, Map<Item,Integer> costs) { this(new ItemStack(item),costs); }
        int available(Map<Item, Integer> owned) {
            int count = output.getMaxStackSize() / output.getCount();
            for (var part : costs.entrySet()) {
                count = Math.min(count, owned.getOrDefault(part.getKey(), 0) / part.getValue());
                if (count == 0) break;
            }
            return count;
        }
    }

    static volatile List<Recipe> recipes = List.of();
    private static final List<String> RULES = Catalog.lines("materialization");

    static void prepare() {
        NeoForge.EVENT_BUS.addListener((DefaultDataComponentsBoundEvent event) -> {
            if (event.shouldUpdateStaticData()) reload();
        });
    }

    private static Item item(String key) {
        var result = BuiltInRegistries.ITEM.getValue(Identifier.parse(key));
        if (result == Items.AIR) throw new IllegalArgumentException("Invalid materialization item " + key);
        return result;
    }

    private static void reload() {
        var list = new ArrayList<Recipe>();
        for (String row : RULES) {
            String[] v = row.split(" ");
            var parts = new LinkedHashMap<Item, Integer>();
            for (int i = 1; i < v.length; i += 2) parts.merge(item(v[i]), Integer.parseInt(v[i + 1]), Integer::sum);
            var costs = Collections.unmodifiableMap(parts);
            if (v[0].startsWith("#")) {
                var key = TagKey.create(Registries.ITEM, Identifier.parse(v[0].substring(1)));
                for (var holder : BuiltInRegistries.ITEM.getTagOrEmpty(key)) {
                    if (holder.value() != Items.AIR) list.add(new Recipe(holder.value(), costs));
                }
            } else list.add(new Recipe(item(v[0]), costs));
        }
        list.addAll(CompatMessages.materials);
        recipes = List.copyOf(list);
    }

    // 仅把袋中真实的水晶槽计入库存。槽号冲突或含非水晶物品时不允许改写。
    private static ItemStack[] read(HolderLookup.Provider registries, ItemStack bag) {
        if (!(bag.getItem() instanceof CrystalBag type) || bag.getCount() != 1) return null;
        var entries = StackData.getList(bag, "ItemInventory", 10);
        if (entries.isEmpty() || entries.size() > type.capacity) return null;
        var slots = new ItemStack[type.capacity];
        for (int i = 0; i < entries.size(); i++) {
            var entry = entries.getCompoundOrEmpty(i);
            int slot = entry.getIntOr("Slot", -1);
            if (slot < 0 || slot >= slots.length || slots[slot] != null) return null;
            ItemStack crystal = StackData.load(registries, entry);
            if (crystal.isEmpty() || (!crystal.is(CrystalBag.ACCEPTED) && !CompatMessages.crystals.contains(crystal.getItem())) || crystal.getItem() instanceof CrystalBag) return null;
            slots[slot] = crystal;
        }
        return slots;
    }

    static List<Recipe> available(HolderLookup.Provider registries, ItemStack bag, List<Recipe> registry) {
        var slots = read(registries, bag);
        if (slots == null) return List.of();
        var counts = new IdentityHashMap<Item, Integer>();
        for (var crystal : slots) if (crystal != null) counts.merge(crystal.getItem(), crystal.getCount(), Integer::sum);
        var results = new ArrayList<Recipe>();
        for (var recipe : registry) {
            if (recipe.available(counts) > 0) results.add(recipe);
            if (results.size() == 548) break;
        }
        return List.copyOf(results);
    }

    static ItemStack make(HolderLookup.Provider registries, ItemStack bag, Recipe recipe, int limit, boolean simulate) {
        if (limit <= 0) return ItemStack.EMPTY;
        var slots = read(registries, bag);
        if (slots == null) return ItemStack.EMPTY;
        var counts = new IdentityHashMap<Item, Integer>();
        for (var crystal : slots) if (crystal != null) counts.merge(crystal.getItem(), crystal.getCount(), Integer::sum);
        int amount = Math.min(limit, recipe.available(counts));
        if (amount <= 0) return ItemStack.EMPTY;
        if (!simulate) {
            var needs = new IdentityHashMap<Item, Integer>();
            recipe.costs.forEach((type, cost) -> needs.put(type, amount * cost));
            var remaining = new ListTag();
            for (int i = 0; i < slots.length; i++) {
                var stack = slots[i];
                if (stack == null) continue;
                var type = stack.getItem();
                int missing = needs.getOrDefault(type, 0);
                if (missing > 0) {
                    int used = Math.min(missing, stack.getCount());
                    stack.shrink(used);
                    if (used == missing) needs.remove(type);
                    else needs.put(type, missing - used);
                }
                if (!stack.isEmpty()) {
                    var entry = StackData.save(registries, stack);
                    entry.putInt("Slot", i);
                    remaining.add(entry);
                }
            }
            if (!needs.isEmpty()) return ItemStack.EMPTY;
            StackData.putTag(bag, "ItemInventory", remaining);
        }
        return recipe.output.copyWithCount(amount * recipe.output.getCount());
    }
}
