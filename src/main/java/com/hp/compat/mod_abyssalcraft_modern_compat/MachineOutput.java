package com.hp.compat.mod_abyssalcraft_modern_compat;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.Container;
import net.minecraft.world.entity.ExperienceOrb;
import net.minecraft.world.entity.player.*;
import net.minecraft.world.inventory.*;
import net.minecraft.world.item.ItemStack;

final class MachineOutput extends Slot {
    private final Player owner;
    private int removed;
    private final java.util.function.ToDoubleFunction<ItemStack> experience;
    MachineOutput(Container machine, Player player, int slot, int x, java.util.function.ToDoubleFunction<ItemStack> experience) {
        super(machine, slot, x, 35);
        this.experience = experience;
        owner = player;
    }
    @Override public boolean mayPlace(ItemStack stack) { return false; }
    @Override public ItemStack remove(int count) {
        var taken = super.remove(count);
        removed += taken.getCount();
        return taken;
    }
    @Override protected void onSwapCraft(int count) { removed += count; }
    @Override protected void onQuickCraft(ItemStack stack, int count) {
        removed += count;
        grant(stack);
    }
    @Override public void onTake(Player player, ItemStack stack) {
        grant(stack);
        super.onTake(player, stack);
    }
    private void grant(ItemStack result) {
        int count = removed;
        removed = 0;
        if (count == 0 || !(owner.level() instanceof ServerLevel level)) return;
        result.onCraftedBy(level, owner, count);
        float xp = count * (float)experience.applyAsDouble(result);
        int whole = (int)xp;
        if (level.getRandom().nextFloat() < xp - whole) whole++;
        if (whole > 0) ExperienceOrb.award(level, owner.position().add(0, 0.5, 0), whole);
    }
}
