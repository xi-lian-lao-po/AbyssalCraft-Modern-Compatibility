package com.hp.compat.mod_abyssalcraft_modern_compat;

import java.util.*;
import net.minecraft.nbt.*;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.ProblemReporter;
import net.minecraft.world.entity.*;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.saveddata.SavedDataType;
import net.minecraft.world.level.storage.TagValueInput;
import net.minecraft.world.level.storage.TagValueOutput;

final class Reanimation extends SavedData {
    private static final SavedDataType<Reanimation> TYPE = StackData.savedData(
            "abyssalcraft_necromancy_data", Reanimation::new, Reanimation::load, Reanimation::save);
    private final List<CompoundTag> history = new ArrayList<>();

    static Reanimation get(ServerLevel level) {
        return level.getServer().overworld().getDataStorage().computeIfAbsent(TYPE);
    }
    private static Reanimation load(CompoundTag tag) {
        Reanimation memory = new Reanimation();
        for (var row : tag.getListOrEmpty("History")) {
            if (row instanceof CompoundTag compound) memory.history.add(compound);
        }
        return memory;
    }
    private CompoundTag save() {
        CompoundTag tag = new CompoundTag();
        ListTag list = new ListTag();
        history.forEach(entry -> list.add(entry.copy()));
        tag.put("History", list);
        return tag;
    }
    void record(Mob mob) {
        var out = TagValueOutput.createWithContext(ProblemReporter.DISCARDING, mob.registryAccess());
        if (!mob.save(out)) return;
        var entry = new CompoundTag();
        entry.putString("Name", mob.getName().getString());
        StackData.putUuid(entry, "Identity", mob.getUUID());
        entry.putInt("Size", mob.getBbHeight() >= 1.5F ? 2 : mob.getBbHeight() >= .75F ? 1 : 0);
        entry.put("Mob", out.buildResult());
        while (history.size() >= 20) history.remove(0);
        history.add(entry);
        setDirty();
    }

    boolean prepare(RitualNode node, List<ItemStack> stacks, List<String> layout) {
        String name = node.item.getHoverName().getString();
        for (var entry : history) if (entry.getStringOr("Name", "").equals(name)) {
            int size = entry.getIntOr("Size", 0);
            // 同一仪式的六种元素必须使用与生物体型匹配的同档晶体。
            for (var stack : stacks) if (!stack.isEmpty() && layout.stream().noneMatch(t -> Rite.accepts(t.split("\\|")[size], stack))) return false;
            UUID id = StackData.getUuid(entry, "Identity");
            if (id == null) return false;
            StackData.putUuid(node.context, "Identity", id);
            return true;
        }
        return false;
    }
    void revive(ServerLevel world, RitualNode node) {
        UUID id = StackData.getUuid(node.context, "Identity");
        if (id == null) return;
        for (var it = history.iterator(); it.hasNext();) {
            var row = it.next();
            UUID rowId = StackData.getUuid(row, "Identity");
            if (!id.equals(rowId) || !row.getStringOr("Name", "").equals(node.item.getHoverName().getString())) continue;
            var input = TagValueInput.create(ProblemReporter.DISCARDING, world.registryAccess(), row.getCompoundOrEmpty("Mob").copy());
            if (!(EntityType.create(input, world, EntitySpawnReason.EVENT).orElse(null) instanceof Mob original)) return;
            int times = original.getPersistentData().getIntOr("Reanimations", 0);
            Mob mob = original;
            if (times == 10 || times >= 4 && times < 10 && world.getRandom().nextFloat() < (10 - times) * .15) {
                mob = switch (row.getIntOr("Size", 0)) {
                    case 2 -> AbyssalMobs.BEAST.get().create(world, EntitySpawnReason.EVENT);
                    case 1 -> AbyssalMobs.GREATER.get().create(world, EntitySpawnReason.EVENT);
                    default -> AbyssalMobs.DREAD_SPAWN.get().create(world, EntitySpawnReason.EVENT);
                };
                if (mob == null) return;
                mob.setCustomName(original.getCustomName());
            } else mob.getPersistentData().putInt("Reanimations", times + 1);
            var pos = node.getBlockPos();
            mob.snapTo(pos.getX(), pos.getY() + 1, pos.getZ());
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
