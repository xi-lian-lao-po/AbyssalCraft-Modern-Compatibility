package com.hp.compat.mod_abyssalcraft_modern_compat;

import net.minecraft.world.Container;
import net.minecraft.world.entity.player.*;
import net.minecraft.world.inventory.*;
import net.minecraft.world.item.ItemStack;

final class TransformerMenu extends AbstractContainerMenu {
    private final Container machine;
    private final ContainerData data;

    TransformerMenu(int id, Inventory inventory, Container machine, ContainerData data) {
        super(Storage.TRANSFORMING.get(), id);
        this.machine = machine;
        this.data = data;
        addDataSlots(data);
        addSlot(new Slot(machine, 0, 8, 71) {
            @Override public boolean mayPlace(ItemStack stack) { return StoneTablet.accepts(stack); }
        });
        for (int i = 0; i < 49; i++) addSlot(new Slot(machine, i + 1, 44 + i % 7 * 18, 17 + i / 7 * 18) {
            @Override public boolean mayPlace(ItemStack stack) { return StoneTablet.cargo(stack); }
        });
        for (int i = 0; i < 27; i++) addSlot(new Slot(inventory, 9 + i, 8 + i % 9 * 18, 156 + i / 9 * 18));
        for (int i = 0; i < 9; i++) addSlot(new Slot(inventory, i, 8 + i * 18, 214));
    }
    int progress() { return data.get(0); }
    int mode() { return data.get(1); }
    @Override public boolean stillValid(Player player) { return machine.stillValid(player); }
    @Override public boolean clickMenuButton(Player player, int next) {
        if (progress() != 0 || next != 1 - mode() || !stillValid(player) || player.isSpectator()) return false;
        data.set(1, next);
        machine.setChanged();
        broadcastChanges();
        return true;
    }
    @Override public ItemStack quickMoveStack(Player player, int index) {
        if (index < 0 || index >= slots.size()) return ItemStack.EMPTY;
        Slot slot = getSlot(index);
        if (!slot.hasItem()) return ItemStack.EMPTY;
        ItemStack stack = slot.getItem();
        ItemStack original = stack.copy();
        if (index < 50) {
            if (!moveItemStackTo(stack, 50, 86, true)) return ItemStack.EMPTY;
        } else if (StoneTablet.accepts(stack)) {
            if (!moveItemStackTo(stack, 0, 1, false)) return ItemStack.EMPTY;
        } else if (StoneTablet.cargo(stack)) {
            if (!moveItemStackTo(stack, 1, 50, false)) return ItemStack.EMPTY;
        } else if (index < 77 ? !moveItemStackTo(stack, 77, 86, false) : !moveItemStackTo(stack, 50, 77, false)) {
            return ItemStack.EMPTY;
        }
        if (stack.isEmpty()) slot.setByPlayer(ItemStack.EMPTY);
        else slot.setChanged();
        slot.onTake(player, stack);
        return original;
    }
}
