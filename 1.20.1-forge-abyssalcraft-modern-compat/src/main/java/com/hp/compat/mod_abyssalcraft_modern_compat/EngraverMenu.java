package com.hp.compat.mod_abyssalcraft_modern_compat;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.Container;
import net.minecraft.world.entity.ExperienceOrb;
import net.minecraft.world.entity.player.*;
import net.minecraft.world.inventory.*;
import net.minecraft.world.item.ItemStack;

final class EngraverMenu extends AbstractContainerMenu {
    private final Container machine;
    private final DataSlot progress;

    EngraverMenu(int id, Inventory inventory, Container machine, DataSlot progress) {
        super(Storage.ENGRAVING.get(), id);
        this.machine = machine;
        this.progress = addDataSlot(progress);
        addSlot(new Slot(machine, 0, 56, 17));
        addSlot(new Slot(machine, 1, 56, 53) {
            @Override public boolean mayPlace(ItemStack stack) { return Engraver.die(stack); }
            @Override public int getMaxStackSize() { return 1; }
        });
        addSlot(new MachineOutput(machine, inventory.player, 2, 116, Engraver::experience));
        for (int i = 0; i < 27; i++) addSlot(new Slot(inventory, 9 + i, 8 + i % 9 * 18, 84 + i / 9 * 18));
        for (int i = 0; i < 9; i++) addSlot(new Slot(inventory, i, 8 + i * 18, 142));
    }
    int width() { return progress.get() * 24 / 200; }
    @Override public boolean stillValid(Player player) { return machine.stillValid(player); }
    @Override public ItemStack quickMoveStack(Player player, int index) {
        if (index < 0 || index >= slots.size()) return ItemStack.EMPTY;
        Slot slot = getSlot(index);
        if (!slot.hasItem()) return ItemStack.EMPTY;
        var stack = slot.getItem();
        var original = stack.copy();
        if (index < 3) {
            if (!moveItemStackTo(stack, 3, 39, true)) return ItemStack.EMPTY;
            if (index == 2) slot.onQuickCraft(stack, original);
        } else if (Engraver.die(stack) && !getSlot(1).hasItem()) {
            getSlot(1).setByPlayer(stack.split(1));
        } else if (Engraver.coin(stack)) {
            if (!moveItemStackTo(stack, 0, 1, false)) return ItemStack.EMPTY;
        } else if (index < 30 ? !moveItemStackTo(stack, 30, 39, false) : !moveItemStackTo(stack, 3, 30, false)) {
            return ItemStack.EMPTY;
        }
        if (stack.isEmpty()) slot.setByPlayer(ItemStack.EMPTY);
        else slot.setChanged();
        slot.onTake(player, stack);
        return original;
    }
}
