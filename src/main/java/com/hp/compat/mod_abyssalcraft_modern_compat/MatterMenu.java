package com.hp.compat.mod_abyssalcraft_modern_compat;

import java.util.List;
import net.minecraft.world.*;
import net.minecraft.world.entity.player.*;
import net.minecraft.world.inventory.*;
import net.minecraft.world.item.ItemStack;

final class MatterMenu extends AbstractContainerMenu {
    private final Container source;
    private final SimpleContainer preview = new SimpleContainer(18);
    private final DataSlot first = DataSlot.standalone(), rows = DataSlot.standalone(), quote = DataSlot.standalone();
    private List<MatterRecipes.Recipe> displayed = List.of();
    private int shown = -1;

    MatterMenu(int id, Inventory inventory, Container source) {
        super(Storage.MATERIALIZING.get(), id);
        this.source = source;
        addDataSlot(first);
        addDataSlot(rows);
        addDataSlot(quote);
        addSlot(new Slot(source, 0, 14, 17) {
            @Override public boolean mayPlace(ItemStack stack) { return stack.getItem() instanceof CrystalBag; }
        });
        addSlot(new Slot(source, 1, 14, 53) {
            @Override public boolean mayPlace(ItemStack stack) { return stack.getItem() instanceof Tome; }
        });
        for (int i = 0; i < 18; i++) addSlot(new Slot(preview, i, 44 + i % 6 * 17, 17 + i / 6 * 17) {
            @Override public boolean mayPlace(ItemStack stack) { return false; }
            @Override public boolean mayPickup(Player player) { return false; }
        });
        for (int i = 0; i < 27; i++) addSlot(new Slot(inventory, i + 9, 8 + 18 * (i % 9), 84 + 18 * (i / 9)));
        for (int i = 0; i < 9; i++) addSlot(new Slot(inventory, i, 8 + 18 * i, 142));
        refresh();
    }
    int offset() { return first.get(); }
    int maxOffset() { return rows.get(); }
    int quote() { return quote.get(); }
    @Override public boolean stillValid(Player player) { return source.stillValid(player); }
    @Override public boolean canTakeItemForPickAll(ItemStack stack, Slot slot) {
        return slot.container != preview && super.canTakeItemForPickAll(stack, slot);
    }
    @Override public boolean canDragTo(Slot slot) { return slot.container != preview; }

    private void refresh() {
        if (!(source instanceof Materializer.Machine tile)) return;
        quote.set(tile.quote());
        var list = tile.available();
        rows.set(Math.max(0, (list.size() + 5) / 6 - 3));
        first.set(Math.min(first.get(), rows.get()));
        if (shown == first.get() && displayed == list) return;
        shown = first.get();
        displayed = list;
        for (int i = 0; i < 18; i++) {
            int index = shown * 6 + i;
            preview.setItem(i, index < list.size() ? list.get(index).output().copy() : ItemStack.EMPTY);
        }
    }

    @Override public void broadcastChanges() {
        refresh();
        super.broadcastChanges();
    }
    @Override public boolean clickMenuButton(Player player, int id) {
        if (!stillValid(player) || id < 0 || id > maxOffset()) return false;
        first.set(id);
        broadcastChanges();
        return true;
    }

    @Override public void clicked(int slot, int button, ContainerInput action, Player player) {
        if (slot < 2 || slot >= 20) {
            super.clicked(slot, button, action, player);
            return;
        }
        if (!(source instanceof Materializer.Machine tile) || !stillValid(player)) return;
        int index = shown * 6 + slot - 2;
        if (index < 0 || index >= displayed.size()) return;
        var recipe = displayed.get(index);
        ItemStack output = recipe.output().copy();
        if (action == ContainerInput.PICKUP) {
            var carried = getCarried();
            if (!carried.isEmpty() && (!ItemStack.isSameItemSameComponents(carried, output)
                    || carried.getCount() + output.getCount() > carried.getMaxStackSize())) return;
            var made = tile.craft(index, recipe, 1, false);
            if (made.isEmpty()) return;
            if (carried.isEmpty()) setCarried(made);
            else carried.grow(made.getCount());
        } else if (action == ContainerInput.QUICK_MOVE) {
            int room = 0;
            for (int i = 20; i < 56; i++) {
                var dest = getSlot(i);
                var stack = dest.getItem();
                if (dest.mayPlace(output) && (stack.isEmpty() || ItemStack.isSameItemSameComponents(stack, output)))
                    room += Math.max(0, dest.getMaxStackSize(output) - stack.getCount());
                if (room >= output.getMaxStackSize()) break;
            }
            var made = tile.craft(index, recipe, room / output.getCount(), false);
            if (made.isEmpty()) return;
            moveItemStackTo(made, 20, 56, false);
            if (!made.isEmpty()) player.getInventory().placeItemBackInInventory(made);
        } else if (action == ContainerInput.SWAP && (button >= 0 && button < 9 || button == 40)) {
            var inv = player.getInventory();
            if (!inv.getItem(button).isEmpty()) return;
            var made = tile.craft(index, recipe, 1, false);
            if (!made.isEmpty()) inv.setItem(button, made);
        } else if (action == ContainerInput.THROW && getCarried().isEmpty()) {
            var made = tile.craft(index, recipe, 1, false);
            if (!made.isEmpty()) player.drop(made, true);
        }
        refresh();
    }

    @Override public ItemStack quickMoveStack(Player player, int index) {
        if (index < 0 || index >= slots.size() || index >= 2 && index < 20) return ItemStack.EMPTY;
        Slot slot = getSlot(index);
        if (!slot.hasItem()) return ItemStack.EMPTY;
        var stack = slot.getItem();
        var before = stack.copy();
        boolean moved;
        if (index < 2) moved = moveItemStackTo(stack, 20, 56, false);
        else if (stack.getItem() instanceof CrystalBag) moved = moveItemStackTo(stack, 0, 1, false);
        else if (stack.getItem() instanceof Tome) moved = moveItemStackTo(stack, 1, 2, false);
        else moved = index < 47 ? moveItemStackTo(stack, 47, 56, false) : moveItemStackTo(stack, 20, 47, false);
        if (!moved) return ItemStack.EMPTY;
        if (stack.isEmpty()) slot.setByPlayer(ItemStack.EMPTY);
        else slot.setChanged();
        slot.onTake(player, stack);
        return before;
    }
}
