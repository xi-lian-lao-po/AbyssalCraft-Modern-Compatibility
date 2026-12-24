package com.hp.compat.mod_abyssalcraft_modern_compat;

import java.lang.reflect.Field;
import java.util.*;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.storage.loot.LootPool;
import net.minecraft.world.level.storage.loot.entries.*;
import net.minecraft.world.level.storage.loot.functions.SetItemCountFunction;
import net.minecraft.world.level.storage.loot.providers.number.UniformGenerator;
import net.minecraftforge.event.LootTableLoadEvent;
import net.minecraftforge.fml.util.ObfuscationReflectionHelper;

final class ChestAdditions {
    private record Entry(String item, int weight, int max) {}
    private static final Map<ResourceLocation, List<Entry>> ADDITIONS = new HashMap<>();
    static {
        for (String line : Catalog.lines("chest_additions")) {
            String[] fields = line.split(" ");
            ADDITIONS.computeIfAbsent(ResourceLocation.parse(fields[0]), key -> new ArrayList<>())
                    .add(new Entry(fields[1], Integer.parseInt(fields[2]), Integer.parseInt(fields[3])));
        }
    }
    // 只在战利品表冻结前扩展主池。单独加池会多掷一次，改变原版物品与新增物品的相对概率。
    private static final Field ENTRIES = ObfuscationReflectionHelper.findField(LootPool.class, "f_79023_");
    static void load(LootTableLoadEvent event) {
        var additions = ADDITIONS.get(event.getName());
        if (additions == null || !ModuleOption.enabled("lootTableContent")) return;
        var pool = event.getTable().getPool("main");
        if (pool == null) return;
        try {
            var original = (LootPoolEntryContainer[]) ENTRIES.get(pool);
            var entries = new ArrayList<>(Arrays.asList(original));
            for (var row : additions) {
                if (!ModuleOption.visible(row.item)) continue;
                var builder = LootItem.lootTableItem(Materials.items.get(row.item).get()).setWeight(row.weight);
                if (row.max > 1) builder.apply(SetItemCountFunction.setCount(UniformGenerator.between(1, row.max)));
                entries.add(builder.build());
            }
            if (entries.size() != original.length) ENTRIES.set(pool, entries.toArray(LootPoolEntryContainer[]::new));
        } catch (IllegalAccessException failure) {
            throw new IllegalStateException("Failed to extend loot pool " + event.getName(), failure);
        }
    }
}
