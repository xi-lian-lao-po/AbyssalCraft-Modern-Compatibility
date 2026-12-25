package com.hp.compat.mod_abyssalcraft_modern_compat;

import java.util.function.Consumer;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.*;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.level.Level;

// 统一封装 1.21.1 CUSTOM_DATA 数据组件与物品堆序列化，保留原有键名语义。
final class StackData {
    static boolean has(ItemStack stack, String key) {
        CustomData data = stack.get(DataComponents.CUSTOM_DATA);
        return data != null && data.contains(key);
    }

    static boolean has(ItemStack stack, String key, int tagType) {
        return read(stack).contains(key, tagType);
    }

    static CompoundTag read(ItemStack stack) {
        CustomData data = stack.get(DataComponents.CUSTOM_DATA);
        return data == null ? new CompoundTag() : data.copyTag();
    }

    static void update(ItemStack stack, Consumer<CompoundTag> editor) {
        CustomData.update(DataComponents.CUSTOM_DATA, stack, editor);
    }

    static void remove(ItemStack stack, String key) {
        CustomData data = stack.get(DataComponents.CUSTOM_DATA);
        if (data != null && data.contains(key)) {
            CustomData.update(DataComponents.CUSTOM_DATA, stack, tag -> tag.remove(key));
        }
    }

    static int getInt(ItemStack stack, String key) { return read(stack).getInt(key); }
    static void putInt(ItemStack stack, String key, int value) { update(stack, tag -> tag.putInt(key, value)); }

    static float getFloat(ItemStack stack, String key) { return read(stack).getFloat(key); }
    static void putFloat(ItemStack stack, String key, float value) { update(stack, tag -> tag.putFloat(key, value)); }

    static String getString(ItemStack stack, String key) { return read(stack).getString(key); }
    static void putString(ItemStack stack, String key, String value) { update(stack, tag -> tag.putString(key, value)); }

    static boolean getBoolean(ItemStack stack, String key) { return read(stack).getBoolean(key); }
    static void putBoolean(ItemStack stack, String key, boolean value) { update(stack, tag -> tag.putBoolean(key, value)); }

    static CompoundTag getCompound(ItemStack stack, String key) { return read(stack).getCompound(key); }
    static ListTag getList(ItemStack stack, String key, int type) { return read(stack).getList(key, type); }
    static void putTag(ItemStack stack, String key, Tag value) { update(stack, tag -> tag.put(key, value)); }

    static void copyCustomData(ItemStack from, ItemStack to) {
        CustomData data = from.get(DataComponents.CUSTOM_DATA);
        if (data != null) to.set(DataComponents.CUSTOM_DATA, data);
    }

    static ItemStack load(HolderLookup.Provider registries, CompoundTag tag) {
        return ItemStack.parseOptional(registries, tag);
    }

    static CompoundTag save(HolderLookup.Provider registries, ItemStack stack) {
        return stack.isEmpty() ? new CompoundTag() : (CompoundTag) stack.save(registries);
    }

    static ItemStack load(Level level, CompoundTag tag) {
        return load(level.registryAccess(), tag);
    }

    static CompoundTag save(Level level, ItemStack stack) {
        return save(level.registryAccess(), stack);
    }
}
