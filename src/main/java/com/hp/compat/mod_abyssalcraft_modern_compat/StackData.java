package com.hp.compat.mod_abyssalcraft_modern_compat;

import com.mojang.serialization.Codec;
import java.util.UUID;
import java.util.function.Consumer;
import java.util.function.Function;
import java.util.function.Supplier;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.UUIDUtil;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.*;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.saveddata.SavedDataType;

// 统一封装 26.1.2 CUSTOM_DATA 数据组件、物品堆编解码与 SavedDataType 辅助，保留全部原有键名语义。
final class StackData {
    static boolean has(ItemStack stack, String key) {
        return read(stack).contains(key);
    }

    static boolean has(ItemStack stack, String key, int tagType) {
        Tag value = read(stack).get(key);
        return value != null && value.getId() == tagType;
    }

    static CompoundTag read(ItemStack stack) {
        CustomData data = stack.get(DataComponents.CUSTOM_DATA);
        return data == null ? new CompoundTag() : data.copyTag();
    }

    static void update(ItemStack stack, Consumer<CompoundTag> editor) {
        CustomData.update(DataComponents.CUSTOM_DATA, stack, editor);
    }

    static void remove(ItemStack stack, String key) {
        if (has(stack, key)) {
            CustomData.update(DataComponents.CUSTOM_DATA, stack, tag -> tag.remove(key));
        }
    }

    static int getInt(ItemStack stack, String key) { return read(stack).getIntOr(key, 0); }
    static void putInt(ItemStack stack, String key, int value) { update(stack, tag -> tag.putInt(key, value)); }

    static float getFloat(ItemStack stack, String key) { return read(stack).getFloatOr(key, 0F); }
    static void putFloat(ItemStack stack, String key, float value) { update(stack, tag -> tag.putFloat(key, value)); }

    static String getString(ItemStack stack, String key) { return read(stack).getStringOr(key, ""); }
    static void putString(ItemStack stack, String key, String value) { update(stack, tag -> tag.putString(key, value)); }

    static boolean getBoolean(ItemStack stack, String key) { return read(stack).getBooleanOr(key, false); }
    static void putBoolean(ItemStack stack, String key, boolean value) { update(stack, tag -> tag.putBoolean(key, value)); }

    static CompoundTag getCompound(ItemStack stack, String key) { return read(stack).getCompoundOrEmpty(key); }
    static ListTag getList(ItemStack stack, String key, int type) { return read(stack).getListOrEmpty(key); }
    static void putTag(ItemStack stack, String key, Tag value) { update(stack, tag -> tag.put(key, value)); }

    static void putUuid(CompoundTag tag, String key, UUID id) {
        tag.putIntArray(key, UUIDUtil.uuidToIntArray(id));
    }

    static UUID getUuid(CompoundTag tag, String key) {
        return tag.read(key, UUIDUtil.CODEC).orElse(null);
    }

    static boolean hasUuid(CompoundTag tag, String key) {
        return getUuid(tag, key) != null;
    }

    static void copyCustomData(ItemStack from, ItemStack to) {
        CustomData data = from.get(DataComponents.CUSTOM_DATA);
        if (data != null) to.set(DataComponents.CUSTOM_DATA, data);
    }

    static ItemStack load(HolderLookup.Provider registries, CompoundTag tag) {
        if (tag == null || tag.isEmpty()) return ItemStack.EMPTY;
        return ItemStack.OPTIONAL_CODEC.parse(registries.createSerializationContext(NbtOps.INSTANCE), tag)
                .result().orElse(ItemStack.EMPTY);
    }

    static CompoundTag save(HolderLookup.Provider registries, ItemStack stack) {
        if (stack.isEmpty()) return new CompoundTag();
        Tag encoded = ItemStack.OPTIONAL_CODEC.encodeStart(registries.createSerializationContext(NbtOps.INSTANCE), stack)
                .result().orElse(null);
        return encoded instanceof CompoundTag compound ? compound : new CompoundTag();
    }

    static ItemStack load(Level level, CompoundTag tag) {
        return load(level.registryAccess(), tag);
    }

    static CompoundTag save(Level level, ItemStack stack) {
        return save(level.registryAccess(), stack);
    }

    static <T extends SavedData> SavedDataType<T> savedData(String id, Supplier<T> factory,
            Function<CompoundTag, T> loader, Function<T, CompoundTag> saver) {
        Codec<T> codec = CompoundTag.CODEC.xmap(loader, saver);
        return new SavedDataType<>(Identifier.fromNamespaceAndPath(Catalog.NS, id), factory, codec, null);
    }
}
