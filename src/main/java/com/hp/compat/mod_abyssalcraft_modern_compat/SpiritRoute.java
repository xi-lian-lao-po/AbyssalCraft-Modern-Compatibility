package com.hp.compat.mod_abyssalcraft_modern_compat;

import java.util.*;
import net.minecraft.core.*;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.*;
import net.minecraft.util.ProblemReporter;
import net.minecraft.world.*;
import net.minecraft.world.item.*;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.storage.TagValueInput;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.common.ModConfigSpec;
import net.neoforged.neoforge.transfer.ResourceHandler;
import net.neoforged.neoforge.transfer.item.ItemResource;
import net.neoforged.neoforge.transfer.item.VanillaContainerWrapper;
import net.neoforged.neoforge.transfer.item.WorldlyContainerWrapper;

record SpiritRoute(long[] route, Direction exit, Direction entry, List<ItemStack> filter, boolean subtypes, boolean nbt) {
    static ModConfigSpec.ConfigValue<List<? extends String>> blacklist;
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
    static ResourceHandler<ItemResource> items(BlockEntity tile, Direction side) {
        if (tile == null || tile.isRemoved() || tile.getLevel() == null) return null;
        var value = tile.getLevel().getCapability(Capabilities.Item.BLOCK, tile.getBlockPos(), tile.getBlockState(), tile, side);
        if (value != null) return value;
        if (tile instanceof WorldlyContainer sided) return new WorldlyContainerWrapper(sided, side);
        return tile instanceof Container inv ? VanillaContainerWrapper.of(inv) : null;
    }
    static ResourceHandler<ItemResource> at(Level level, BlockPos pos, Direction side) {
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
        for (var name : pattern.keySet()) {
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
            if (!nbt) return true;
            var pattern = sample.get(DataComponents.CUSTOM_DATA);
            if (pattern == null) return true;
            var actual = stack.get(DataComponents.CUSTOM_DATA);
            if (actual != null && contains(pattern.copyTag(), actual.copyTag())) return true;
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

    static SpiritRoute read(HolderLookup.Provider registries, CompoundTag tag) {
        long[] path = tag.getLongArray("Path").orElse(new long[0]);
        var samples = NonNullList.withSize(5, ItemStack.EMPTY);
        ContainerHelper.loadAllItems(TagValueInput.create(ProblemReporter.DISCARDING, registries, tag), samples);
        return new SpiritRoute(path, Direction.from3DDataValue(tag.getIntOr("ExitFacing", 0)),
                Direction.from3DDataValue(tag.getIntOr("EntryFacing", 0)), samples.stream().filter(s -> !s.isEmpty()).toList(),
                tag.getBooleanOr("FilterSubtype", false), tag.getBooleanOr("FilterNBT", false));
    }
    static CompoundTag settings(BlockEntity tile) { return tile.getPersistentData().getCompoundOrEmpty(SETTINGS); }
    static List<SpiritRoute> routes(HolderLookup.Provider registries, CompoundTag cfg) {
        var result = new ArrayList<SpiritRoute>();
        for (var tag : cfg.getListOrEmpty("configurations")) {
            if (!(tag instanceof CompoundTag compound)) continue;
            var plan = read(registries, compound);
            if (plan.route.length > 0) result.add(plan);
        }
        return result;
    }
    private static void save(BlockEntity tile, CompoundTag cfg) {
        tile.getPersistentData().put(SETTINGS, cfg);
        tile.setChanged();
    }
    static void add(BlockEntity tile, Direction side, CompoundTag tablet) {
        if (tile.getLevel() == null) return;
        var registries = tile.getLevel().registryAccess();
        CompoundTag tag = new CompoundTag();
        for (String key : List.of("Path", "EntryFacing", "Items", "FilterSubtype", "FilterNBT"))
            if (tablet.contains(key)) tag.put(key, tablet.get(key).copy());
        tag.putInt("ExitFacing", side.get3DDataValue());
        var plan = read(registries, tag);
        var cfg = settings(tile);
        if (routes(registries, cfg).stream().anyMatch(plan::duplicate)) return;
        var list = cfg.getListOrEmpty("configurations");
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
