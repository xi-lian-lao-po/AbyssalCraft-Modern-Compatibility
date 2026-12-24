package com.hp.compat.mod_abyssalcraft_modern_compat;

import net.minecraft.world.Container;
import net.minecraft.world.entity.player.*;
import net.minecraft.world.inventory.*;
import net.minecraft.world.item.ItemStack;

final class DepositionMenu extends AbstractContainerMenu {
    private final Container machine;
    private final ContainerData data;
    DepositionMenu(int id, Inventory inventory, Container machine, ContainerData data) {
        super(Storage.DEPOSITION.get(), id);
        this.machine = machine;
        this.data = data;
        addDataSlots(data);
        addSlot(new Slot(machine, 0, 44, 38) {
            @Override public boolean mayPlace(ItemStack stack) { return StoneTablet.accepts(stack); }
        });
        addSlot(new Slot(machine, 1, 116, 38) {
            @Override public boolean mayPlace(ItemStack stack) { return false; }
        });
        for (int i = 0; i < 27; i++) addSlot(new Slot(inventory, i + 9, 8 + i % 9 * 18, 84 + i / 9 * 18));
        for (int i = 0; i < 9; i++) addSlot(new Slot(inventory, i, 8 + i * 18, 142));
    }
    int progress() { return data.get(0); }
    int stored() { return data.get(1); }
    @Override public boolean stillValid(Player player) { return machine.stillValid(player); }
    @Override public ItemStack quickMoveStack(Player player, int index) {
        if (index < 0 || index >= slots.size()) return ItemStack.EMPTY;
        Slot slot = getSlot(index);
        if (!slot.hasItem()) return ItemStack.EMPTY;
        ItemStack stack = slot.getItem();
        ItemStack original = stack.copy();
        if (index < 2) {
            if (!moveItemStackTo(stack, 2, 38, true)) return ItemStack.EMPTY;
        } else if (StoneTablet.accepts(stack)) {
            if (!moveItemStackTo(stack, 0, 1, false)) return ItemStack.EMPTY;
        } else if (index < 29 ? !moveItemStackTo(stack, 29, 38, false) : !moveItemStackTo(stack, 2, 29, false)) {
            return ItemStack.EMPTY;
        }
        if (stack.isEmpty()) slot.setByPlayer(ItemStack.EMPTY);
        else slot.setChanged();
        slot.onTake(player, stack);
        return original;
    }
}
