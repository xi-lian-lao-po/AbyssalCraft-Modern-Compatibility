package com.hp.compat.mod_abyssalcraft_modern_compat;

import net.minecraft.world.Container;
import net.minecraft.world.entity.player.*;
import net.minecraft.world.inventory.*;
import net.minecraft.world.item.ItemStack;

final class CrystallizerMenu extends AbstractContainerMenu {
    private final Container machine;
    private final ContainerData data;

    CrystallizerMenu(int id, Inventory inventory, Container machine, ContainerData data) {
        super(Storage.CRYSTALLIZING.get(), id);
        this.machine = machine;
        this.data = data;
        addDataSlots(data);
        addSlot(new Slot(machine, 0, 56, 17));
        addSlot(new Slot(machine, 1, 56, 53) {
            @Override public boolean mayPlace(ItemStack item) { return CrystalRecipes.fuel(item) > 0; }
        });
        addSlot(new MachineOutput(machine, inventory.player, 2, 116, CrystalRecipes::experience));
        addSlot(new MachineOutput(machine, inventory.player, 3, 132, CrystalRecipes::experience));
        for (int i = 0; i < 27; i++) addSlot(new Slot(inventory, i + 9, 8 + 18 * (i % 9), 84 + 18 * (i / 9)));
        for (int i = 0; i < 9; i++) addSlot(new Slot(inventory, i, 8 + 18 * i, 142));
    }
    int width() { return data.get(1) * 24 / 200; }
    int height() { return data.get(0) > 0 ? data.get(0) * 12 / Math.max(1, data.get(2)) : -1; }
    @Override public boolean stillValid(Player player) { return machine.stillValid(player); }
    @Override public ItemStack quickMoveStack(Player player, int index) {
        if (index < 0 || index >= slots.size()) return ItemStack.EMPTY;
        var slot = getSlot(index);
        if (!slot.hasItem()) return ItemStack.EMPTY;
        var stack = slot.getItem();
        var before = stack.copy();
        if (index < 4) {
            if (!moveItemStackTo(stack, 4, 40, true)) return ItemStack.EMPTY;
            if (index >= 2) slot.onQuickCraft(stack, before);
        } else if (CrystalRecipes.get(stack) != null) {
            if (!moveItemStackTo(stack, 0, 1, false)) return ItemStack.EMPTY;
        } else if (CrystalRecipes.fuel(stack) > 0) {
            if (!moveItemStackTo(stack, 1, 2, false)) return ItemStack.EMPTY;
        } else if (index < 31 ? !moveItemStackTo(stack, 31, 40, false) : !moveItemStackTo(stack, 4, 31, false)) return ItemStack.EMPTY;
        if (stack.isEmpty()) slot.setByPlayer(ItemStack.EMPTY);
        else slot.setChanged();
        slot.onTake(player, stack);
        return before;
    }
}
