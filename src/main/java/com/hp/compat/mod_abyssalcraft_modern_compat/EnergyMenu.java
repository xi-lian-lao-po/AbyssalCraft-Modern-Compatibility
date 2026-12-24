package com.hp.compat.mod_abyssalcraft_modern_compat;

import net.minecraft.world.Container;
import net.minecraft.world.entity.player.*;
import net.minecraft.world.inventory.*;
import net.minecraft.world.item.ItemStack;

final class EnergyMenu extends AbstractContainerMenu {
    private final Container machine;
    private final ContainerData data;
    EnergyMenu(int id, Inventory inventory, Container machine, ContainerData data) {
        super(machine.getContainerSize() == 6 ? Storage.RENDING_MENU.get() : Storage.ENERGY_MENU.get(), id);
        this.machine = machine;
        this.data = data;
        addDataSlots(data);
        for (int index = 0; index < 2; index++) {
            boolean staff = rending() && index == 1;
            addSlot(new Slot(machine, index, rending() ? 26 : 44 + index * 72, rending() ? (staff ? 21 : 52) : 38) {
                @Override public boolean mayPlace(ItemStack stack) {
                    return staff ? stack.getItem() instanceof RendingStaff : stack.getItem() instanceof PotentialItem;
                }
                @Override public int getMaxStackSize() { return 1; }
            });
        }
        if (rending()) {
            int[] positions = {73, 94, 114, 135};
            for (int i = 0; i < 4; i++) addSlot(new Slot(machine, i + 2, positions[i], 52) {
                @Override public boolean mayPlace(ItemStack stack) { return false; }
            });
        }
        for (int i = 0; i < 27; i++) addSlot(new Slot(inventory, i + 9, 8 + i % 9 * 18, 84 + i / 9 * 18));
        for (int i = 0; i < 9; i++) addSlot(new Slot(inventory, i, 8 + i * 18, 142));
    }
    // 菜单同步的每个数据槽只有十六位，分开传输以保留高阶容器的完整读数。
    boolean rending() { return machine.getContainerSize() == 6; }
    int value(int index) { return (data.get(index) & 65535) | ((data.get(index + 1) & 65535) << 16); }
    @Override public boolean stillValid(Player player) { return machine.stillValid(player); }
    @Override public ItemStack quickMoveStack(Player player, int index) {
        if (index < 0 || index >= slots.size()) return ItemStack.EMPTY;
        Slot slot = getSlot(index);
        if (!slot.hasItem()) return ItemStack.EMPTY;
        ItemStack stack = slot.getItem();
        ItemStack original = stack.copy();
        int start = machine.getContainerSize();
        if (index < start) {
            if (!moveItemStackTo(stack, start, start + 36, true)) return ItemStack.EMPTY;
        } else if (rending() && stack.getItem() instanceof RendingStaff) {
            if (!moveItemStackTo(stack, 1, 2, false)) return ItemStack.EMPTY;
        } else if (stack.getItem() instanceof PotentialItem item) {
            int target = rending() || item.canDischarge(stack) ? 0 : 1;
            if (!rending() && getSlot(target).hasItem()) target = 1 - target;
            if (getSlot(target).hasItem()) return ItemStack.EMPTY;
            getSlot(target).setByPlayer(stack.split(1));
        } else if (index < start + 27 ? !moveItemStackTo(stack, start + 27, start + 36, false) : !moveItemStackTo(stack, start, start + 27, false)) {
            return ItemStack.EMPTY;
        }
        if (stack.isEmpty()) slot.setByPlayer(ItemStack.EMPTY);
        else slot.setChanged();
        slot.onTake(player, stack);
        return original;
    }
}
