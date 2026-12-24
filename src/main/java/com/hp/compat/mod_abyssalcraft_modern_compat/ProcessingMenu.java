package com.hp.compat.mod_abyssalcraft_modern_compat;

import net.minecraft.world.Container;
import net.minecraft.world.entity.player.*;
import net.minecraft.world.inventory.*;
import net.minecraft.world.item.ItemStack;

final class ProcessingMenu extends AbstractContainerMenu {
    final boolean transmute;
    private final int start;
    private final Container machine;
    private final ContainerData data;

    ProcessingMenu(int id, Inventory inventory, Container machine, ContainerData data) {
        super(machine.getContainerSize() == 3 ? Storage.TRANSMUTING.get() : Storage.CRYSTALLIZING.get(), id);
        start = machine.getContainerSize();
        transmute = start == 3;
        this.machine = machine;
        this.data = data;
        // 菜单同步包只传有符号短整数。大容量流体容器的热量单独分成高低两段。
        addDataSlot(DataSlot.forContainer(data, 1));
        for (int index : new int[]{0, 2}) {
            for (int shift : new int[]{0, 16}) {
                addDataSlot(new DataSlot() {
                    @Override public int get() { return data.get(index) >>> shift & 0xffff; }
                    @Override public void set(int value) {
                        int keep = data.get(index) & ~(0xffff << shift);
                        data.set(index, keep | (value & 0xffff) << shift);
                    }
                });
            }
        }
        addSlot(new Slot(machine, 0, 56, 17));
        addSlot(new Slot(machine, 1, 56, 53) {
            @Override public boolean mayPlace(ItemStack item) { return fuel(item) > 0; }
        });
        addSlot(new MachineOutput(machine, inventory.player, 2, 116, transmute ? Transmutation::experience : CrystalRecipes::experience));
        if (!transmute) addSlot(new MachineOutput(machine, inventory.player, 3, 132, CrystalRecipes::experience));
        for (int i = 0; i < 27; i++) addSlot(new Slot(inventory, i + 9, 8 + 18 * (i % 9), 84 + 18 * (i / 9)));
        for (int i = 0; i < 9; i++) addSlot(new Slot(inventory, i, 8 + 18 * i, 142));
    }
    private int fuel(ItemStack stack) { return transmute ? Transmutation.fuel(stack) : CrystalRecipes.fuel(stack); }

    int width() { return data.get(1) * 24 / 200; }
    int height() { return data.get(0) > 0 ? (int)(data.get(0) * 12L / Math.max(1, data.get(2))) : -1; }
    @Override public boolean stillValid(Player player) { return machine.stillValid(player); }
    @Override public ItemStack quickMoveStack(Player player, int index) {
        if (index < 0 || index >= slots.size()) return ItemStack.EMPTY;
        var slot = getSlot(index);
        if (!slot.hasItem()) return ItemStack.EMPTY;
        var stack = slot.getItem();
        var before = stack.copy();
        if (index < start) {
            if (!moveItemStackTo(stack, start, start + 36, true)) return ItemStack.EMPTY;
            if (index >= 2) slot.onQuickCraft(stack, before);
        } else if ((transmute ? Transmutation.get(stack) : CrystalRecipes.get(stack)) != null) {
            if (!moveItemStackTo(stack, 0, 1, false)) return ItemStack.EMPTY;
        } else if (fuel(stack) > 0) {
            if (!moveItemStackTo(stack, 1, 2, false)) return ItemStack.EMPTY;
        } else if (index < start + 27 ? !moveItemStackTo(stack, start + 27, start + 36, false)
                : !moveItemStackTo(stack, start, start + 27, false)) return ItemStack.EMPTY;
        if (stack.isEmpty()) slot.setByPlayer(ItemStack.EMPTY);
        else slot.setChanged();
        slot.onTake(player, stack);
        return before;
    }
}
