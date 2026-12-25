package com.hp.compat.mod_abyssalcraft_modern_compat;

import java.util.*;
import net.minecraft.core.RegistryAccess;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.*;
import net.minecraft.world.item.*;
import net.minecraft.world.item.enchantment.*;
import net.minecraft.world.item.trading.*;

final class RemnantTrades {
    private static final String COIN = "eldercoin";
    private static final List<Rule> RULES = Catalog.lines("remnant_trades").stream().map(Rule::parse).toList();
    private static final List<String> ENCHANT = List.of("ethaxiumsword", "ethaxiumplate", "ethaxiumaxe",
            "ethaxiumpickaxe", "ethaxiumshovel");
    private static final List<String> SCROLLS = List.of("minecraft:book", "scroll_basic", "scroll_lesser", "scroll_moderate");

    private record Rule(int profession, String mode, String id, float chance, int min, int end, String condition) {
        static Rule parse(String row) {
            String[] fields = row.split(" ");
            if (fields.length != 7) throw new IllegalArgumentException(row);
            return new Rule(Integer.parseInt(fields[0]), fields[1], fields[2], Float.parseFloat(fields[3]),
                    Integer.parseInt(fields[4]), Integer.parseInt(fields[5]), fields[6]);
        }

        void add(RemnantTrades target, boolean food) {
            if (condition.equals("food") && !food || condition.equals("plain") && food) return;
            if (mode.equals("swap")) {
                target.add(stack(COIN, min), ItemStack.EMPTY, stack(id, end));
            } else if (target.roll(chance)) {
                int count = min >= end ? min : min + target.random.nextInt(end - min);
                if (mode.equals("buy")) target.add(stack(id, count), ItemStack.EMPTY, stack(COIN, 1));
                // 旧价表用负数表达一币多件，写入物品堆时取绝对值，防止产生空交易。
                else target.add(stack(COIN, count < 0 ? 1 : count), ItemStack.EMPTY, stack(id, count < 0 ? -count : 1));
            }
        }
    }

    private final List<MerchantOffer> candidates = new ArrayList<>();
    private final RandomSource random;
    private final float bias;

    private RemnantTrades(RandomSource random, int size) {
        this.random = random;
        bias = (float)Math.sqrt(size) * 0.2F;
    }

    private static ItemStack stack(String id, int count) {
        Item item = id.startsWith("minecraft:") ? BuiltInRegistries.ITEM.get(ResourceLocation.parse(id)) : Materials.items.get(id).get();
        if (item == Items.AIR || count < 1) throw new IllegalArgumentException("Invalid trade " + id);
        return new ItemStack(item, count);
    }

    private boolean roll(float initial) {
        float chance = initial + bias;
        return random.nextFloat() < (chance > 0.9F ? 0.9F - (chance - 0.9F) : chance);
    }

    private void add(ItemStack buy, ItemStack extra, ItemStack sell) {
        ItemCost costA = new ItemCost(buy.getItem(), buy.getCount());
        Optional<ItemCost> costB = extra.isEmpty() ? Optional.empty() : Optional.of(new ItemCost(extra.getItem(), extra.getCount()));
        candidates.add(new MerchantOffer(costA, costB, sell, shard(sell) ? 1 : 7, 0, 0));
    }

    private void specials(int job, RegistryAccess registries) {
        if (job == 0 && roll(0.5F))
            add(new ItemStack(Items.GRAVEL, 10), stack(COIN, 1), new ItemStack(Items.FLINT, 4 + random.nextInt(2)));
        if (job == 1) {
            for (int i = 0; i < 3; i++) if (roll(0.1F)) {
                int price = 4 + random.nextInt(10)*3;
                add(stack(SCROLLS.get(i), 1), stack(COIN, price), stack(SCROLLS.get(i+1), 1));
            }
            if (roll(0.07F)) {
                var magic = registries.registryOrThrow(Registries.ENCHANTMENT).getRandom(random).orElseThrow();
                int level = Mth.nextInt(random, magic.value().getMinLevel(), magic.value().getMaxLevel());
                int cost = 2 + random.nextInt(5 + level * 10) + 3 * level;
                add(new ItemStack(Items.BOOK), stack(COIN, cost),
                        EnchantedBookItem.createForEnchantment(new EnchantmentInstance(magic, level)));
            }
        }
        if (job == 2) {
            if (roll(0.1F)) add(stack("scroll_greater", 1), stack("antiwater", 1), stack("scroll_unique_anti", 1));
            if (roll(0.1F)) add(stack("scroll_greater", 1), stack("oc", 1), stack("scroll_unique_oblivion", 1));
            for (String id : ENCHANT) if (roll(0.05F))
                add(stack(id, 1), stack(COIN, 2 + random.nextInt(3)),
                        EnchantmentHelper.enchantItem(random, stack(id, 1), 5 + random.nextInt(15), registries, Optional.empty()));
        }
    }

    static void unlock(MerchantOffers list, int job, RandomSource random, RegistryAccess registries) {
        var generator = new RemnantTrades(random, list.size());
        boolean food = ModuleOption.enabled("foodstuff");
        for (var rule : RULES) if (rule.profession == job) rule.add(generator, food);
        generator.specials(job, registries);
        if (generator.candidates.isEmpty()) {
            random.nextFloat();
            generator.add(new ItemStack(Items.GOLD_INGOT), ItemStack.EMPTY, stack(COIN, 1));
        }
        Collections.shuffle(generator.candidates);
        var offer = generator.candidates.get(0);
        for (int i = 0; i < list.size(); i++) {
            var old = list.get(i);
            if (!same(offer, old)) continue;
            if (offer.getBaseCostA().getCount() < old.getBaseCostA().getCount()
                    || offer.getCostB().getCount() < old.getCostB().getCount()) list.set(i, offer);
            return;
        }
        list.add(offer);
    }

    static boolean shard(ItemStack stack) {
        var key = BuiltInRegistries.ITEM.getKey(stack.getItem());
        return key.getNamespace().equals(Catalog.NS) && key.getPath().startsWith("configurator_shard_");
    }

    private static boolean sameItem(ItemStack first, ItemStack second) {
        if (first.getItem() == second.getItem()) return true;
        if (shard(first) && shard(second)) return true;
        for (String key : List.of("scroll", "unique_scroll")) {
            boolean a = false, b = false;
            for (int i = 0; i < (key.equals("scroll") ? 4 : 2); i++) {
                var item = Materials.items.get(Catalog.LEGACY.get(key + "/" + i)).get();
                a |= first.is(item);
                b |= second.is(item);
            }
            if (a && b) return true;
        }
        return false;
    }

    static boolean same(MerchantOffer a, MerchantOffer b) {
        return sameItem(a.getBaseCostA(), b.getBaseCostA()) && sameItem(a.getCostB(), b.getCostB())
                && sameItem(a.getResult(), b.getResult());
    }

    static void restock(MerchantOffers list, int job, RandomSource random, RegistryAccess registries) {
        if (list.size() > 1) {
            for (int i = 0; i < list.size(); i++) {
                var offer = list.get(i);
                if (!offer.isOutOfStock() || shard(offer.getResult())) continue;
                int extraUses = random.nextInt(6) + random.nextInt(6) + 2;
                list.set(i, new MerchantOffer(offer.getItemCostA(), offer.getItemCostB(), offer.getResult(),
                        offer.getUses(), offer.getMaxUses() + extraUses, offer.getXp(),
                        offer.getPriceMultiplier(), offer.getDemand()));
            }
        }
        unlock(list, job, random, registries);
    }
}
