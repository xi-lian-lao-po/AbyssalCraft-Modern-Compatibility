package com.hp.compat.mod_abyssalcraft_modern_compat;

import java.util.*;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.*;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.*;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.saveddata.SavedData;

final class Reanimation extends SavedData {
    private final List<CompoundTag> history = new ArrayList<>();

    static Reanimation get(ServerLevel level) {
        return level.getServer().overworld().getDataStorage().computeIfAbsent(
                new SavedData.Factory<>(Reanimation::new, Reanimation::load), "abyssalcraft_necromancy_data");
    }
    private static Reanimation load(CompoundTag tag, HolderLookup.Provider registries) {
        Reanimation memory = new Reanimation();
        for (var row : tag.getList("History", Tag.TAG_COMPOUND)) memory.history.add((CompoundTag)row);
        return memory;
    }
    @Override public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
        ListTag list = new ListTag();
        history.forEach(entry -> list.add(entry.copy()));
        tag.put("History", list);
        return tag;
    }
    void record(Mob mob) {
        var payload = new CompoundTag();
        if (!mob.save(payload)) return;
        var entry = new CompoundTag();
        entry.putString("Name", mob.getName().getString());
        entry.putUUID("Identity", mob.getUUID());
        entry.putInt("Size", mob.getBbHeight() >= 1.5F ? 2 : mob.getBbHeight() >= .75F ? 1 : 0);
        entry.put("Mob", payload);
        while (history.size() >= 20) history.remove(0);
        history.add(entry);
        setDirty();
    }

    boolean prepare(RitualNode node, List<ItemStack> stacks, List<String> layout) {
        String name = node.item.getHoverName().getString();
        for (var entry : history) if (entry.getString("Name").equals(name)) {
            int size = entry.getInt("Size");
            // 同一仪式的六种元素必须使用与生物体型匹配的同档晶体。
            for (var stack : stacks) if (!stack.isEmpty() && layout.stream().noneMatch(t -> Rite.accepts(t.split("\\|")[size], stack))) return false;
            node.context.putUUID("Identity", entry.getUUID("Identity"));
            return true;
        }
        return false;
    }
    void revive(ServerLevel world, RitualNode node) {
        if (!node.context.hasUUID("Identity")) return;
        UUID id = node.context.getUUID("Identity");
        for (var it = history.iterator(); it.hasNext();) {
            var row = it.next();
            if (!row.getUUID("Identity").equals(id) || !row.getString("Name").equals(node.item.getHoverName().getString())) continue;
            if (!(EntityType.create(row.getCompound("Mob").copy(), world).orElse(null) instanceof Mob original)) return;
            int times = original.getPersistentData().getInt("Reanimations");
            Mob mob = original;
            if (times == 10 || times >= 4 && times < 10 && world.random.nextFloat() < (10 - times) * .15) {
                mob = switch (row.getInt("Size")) {
                    case 2 -> AbyssalMobs.BEAST.get().create(world);
                    case 1 -> AbyssalMobs.GREATER.get().create(world);
                    default -> AbyssalMobs.DREAD_SPAWN.get().create(world);
                };
                if (mob == null) return;
                mob.setCustomName(original.getCustomName());
            } else mob.getPersistentData().putInt("Reanimations", times + 1);
            var pos = node.getBlockPos();
            mob.moveTo(pos.getX(), pos.getY() + 1, pos.getZ());
            mob.setHealth(mob.getMaxHealth());
            mob.deathTime = 0;
            if (!world.addFreshEntity(mob)) return;
            Rite.lightning(world, pos.above(2), true);
            it.remove();
            setDirty();
            node.item = ItemStack.EMPTY;
            return;
        }
    }
}
