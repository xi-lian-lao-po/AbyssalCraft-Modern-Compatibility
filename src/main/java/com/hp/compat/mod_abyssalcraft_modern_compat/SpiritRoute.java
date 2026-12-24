package com.hp.compat.mod_abyssalcraft_modern_compat;

import java.util.*;
import net.minecraft.core.*;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.*;
import net.minecraft.world.*;
import net.minecraft.world.item.*;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraftforge.common.ForgeConfigSpec;
import net.minecraftforge.common.capabilities.ForgeCapabilities;
import net.minecraftforge.items.*;
import net.minecraftforge.items.wrapper.*;

record SpiritRoute(long[] route, Direction exit, Direction entry, List<ItemStack> filter, boolean subtypes, boolean nbt) {
    static ForgeConfigSpec.ConfigValue<List<? extends String>> blacklist;
    private static final String SETTINGS = "abyssalcraft:itemtransfer";
    private static final Map<String, String> FAMILIES = new HashMap<>();
    static {
        Catalog.LEGACY.forEach((key, item) -> FAMILIES.put(Catalog.PREFIX + item, key.split("/")[0]));
        for (String family : List.of("wool", "stained_glass", "stained_glass_pane", "carpet", "terracotta",
                "concrete", "concrete_powder", "bed", "banner"))
            for (DyeColor color : DyeColor.values()) FAMILIES.put("minecraft:" + color.getName() + "_" + family, family);
        for (String family : List.of("planks", "sapling", "log", "leaves", "wooden_slab"))
            for (String wood : List.of("oak", "spruce", "birch", "jungle", "acacia", "dark_oak")) {
                String group = (family.equals("log") || family.equals("leaves")) && (wood.equals("acacia") || wood.equals("dark_oak"))
                        ? family + "2" : family;
                FAMILIES.put("minecraft:" + wood + "_" + (family.equals("wooden_slab") ? "slab" : family), group);
            }
        for (String item : List.of("stone", "granite", "polished_granite", "diorite", "polished_diorite", "andesite", "polished_andesite"))
            FAMILIES.put("minecraft:" + item, "stone");
        FAMILIES.put("minecraft:coal", "coal");
        FAMILIES.put("minecraft:charcoal", "coal");
    }

    static boolean allowed(BlockEntity tile) {
        return tile != null && !tile.isRemoved() && !blacklist.get().contains(BuiltInRegistries.BLOCK_ENTITY_TYPE.getKey(tile.getType()).toString());
    }
    static IItemHandler items(BlockEntity tile, Direction side) {
        if (tile == null || tile.isRemoved()) return null;
        var value = tile.getCapability(ForgeCapabilities.ITEM_HANDLER, side).orElse(null);
        if (value != null) return value;
        if (tile instanceof WorldlyContainer sided) return new SidedInvWrapper(sided, side);
        return tile instanceof Container inv ? new InvWrapper(inv) : null;
    }
    static IItemHandler at(Level level, BlockPos pos, Direction side) {
        if (!level.hasChunkAt(pos)) return null;
        var end = level.getBlockEntity(pos);
        return allowed(end) ? items(end, side) : null;
    }
    BlockPos destination() { return BlockPos.of(route[route.length - 1]); }
    private static String family(ItemStack stack) {
        return FAMILIES.get(BuiltInRegistries.ITEM.getKey(stack.getItem()).toString());
    }
    private static boolean contains(CompoundTag pattern, CompoundTag actual) {
        if (pattern == null) return true;
        if (actual == null) return false;
        for (var name : pattern.getAllKeys()) {
            if (pattern.get(name) instanceof CompoundTag child) {
                if (!(actual.get(name) instanceof CompoundTag other) || !contains(child, other)) return false;
            } else if (actual.contains(name) && !Objects.equals(pattern.get(name), actual.get(name))) return false;
        }
        return true;
    }
    boolean matches(ItemStack stack) {
        if (filter.isEmpty()) return true;
        for (var sample : filter) {
            boolean same = sample.is(stack.getItem()) && sample.getDamageValue() == stack.getDamageValue();
            if (!same && (!subtypes || family(sample) == null || !family(sample).equals(family(stack)))) continue;
            if (!nbt || contains(sample.getTag(), stack.getTag())) return true;
        }
        return false;
    }

    private boolean duplicate(SpiritRoute other) {
        if (!destination().equals(other.destination())) return false;
        if (filter.isEmpty() || other.filter.isEmpty()) return true;
        var rest = new ArrayList<>(other.filter);
        for (var sample : filter) {
            int i = 0;
            while (i < rest.size() && (!sample.is(rest.get(i).getItem()) ||
                    sample.getDamageValue() != rest.get(i).getDamageValue())) i++;
            if (i == rest.size()) return false;
            rest.remove(i);
        }
        return rest.isEmpty();
    }

    static SpiritRoute read(CompoundTag tag) {
        long[] path = tag.getLongArray("Path");
        var samples = NonNullList.withSize(5, ItemStack.EMPTY);
        ContainerHelper.loadAllItems(tag, samples);
        return new SpiritRoute(path, Direction.from3DDataValue(tag.getInt("ExitFacing")),
                Direction.from3DDataValue(tag.getInt("EntryFacing")), samples.stream().filter(s -> !s.isEmpty()).toList(),
                tag.getBoolean("FilterSubtype"), tag.getBoolean("FilterNBT"));
    }
    static CompoundTag settings(BlockEntity tile) { return tile.getPersistentData().getCompound(SETTINGS); }
    static List<SpiritRoute> routes(CompoundTag cfg) {
        var result = new ArrayList<SpiritRoute>();
        for (var tag : cfg.getList("configurations", Tag.TAG_COMPOUND)) {
            var plan = read((CompoundTag)tag);
            if (plan.route.length > 0) result.add(plan);
        }
        return result;
    }
    private static void save(BlockEntity tile, CompoundTag cfg) {
        tile.getPersistentData().put(SETTINGS, cfg);
        tile.setChanged();
    }
    static void add(BlockEntity tile, Direction side, CompoundTag tablet) {
        CompoundTag tag = new CompoundTag();
        for (String key : List.of("Path", "EntryFacing", "Items", "FilterSubtype", "FilterNBT"))
            if (tablet.contains(key)) tag.put(key, tablet.get(key).copy());
        tag.putInt("ExitFacing", side.get3DDataValue());
        var plan = read(tag);
        var cfg = settings(tile);
        if (routes(cfg).stream().anyMatch(plan::duplicate)) return;
        var list = cfg.getList("configurations", Tag.TAG_COMPOUND);
        list.add(tag);
        cfg.put("configurations", list);
        save(tile, cfg);
    }
    static void control(BlockEntity tile, boolean clear, boolean running) {
        var cfg = settings(tile);
        if (clear) cfg.remove("configurations");
        else cfg.putBoolean("isRunning", running);
        save(tile, cfg);
    }
}
