package com.hp.compat.mod_abyssalcraft_modern_compat;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.world.*;
import net.minecraft.world.entity.player.*;
import net.minecraft.world.inventory.*;
import net.minecraft.world.item.ItemStack;

final class SpellMenu extends AbstractContainerMenu {
    private final InteractionHand hand;
    private final int locked;
    private final SimpleContainer input = new SimpleContainer(6) {
        @Override public void setChanged() {
            super.setChanged();
            refresh();
        }
    };
    private final SimpleContainer output = new SimpleContainer(1);
    private boolean crafting;
    final ItemStack book;

    SpellMenu(int id, Inventory inv, RegistryFriendlyByteBuf buf) { this(id, inv, buf.readEnum(InteractionHand.class)); }
    SpellMenu(int id, Inventory inv, InteractionHand hand) {
        super(Storage.INSCRIBE.get(), id);
        this.hand = hand;
        locked = hand == InteractionHand.MAIN_HAND ? inv.getSelectedSlot() : 40;
        book = inv.player.getItemInHand(hand);
        int[] x = {51, 51, 76, 65, 37, 26}, y = {91, 66, 87, 116, 116, 87};
        for (int i = 0; i < 6; i++) addSlot(new Slot(input, i, x[i], y[i]) {
            @Override public boolean mayPlace(ItemStack stack) {
                return getContainerSlot() == 0 ? stack.getItem() instanceof Scroll : !(stack.getItem() instanceof Tome);
            }
        });
        addSlot(new Slot(output, 0, 134, 91) {
            @Override public boolean mayPlace(ItemStack stack) { return false; }
            @Override public boolean mayPickup(Player player) {
                return stillValid(player) && hasItem() && ItemStack.isSameItemSameComponents(getItem(), preview());
            }
            @Override public void onTake(Player player, ItemStack stack) {
                crafting = true;
                try {
                    for (int i = 0; i < 6; i++) input.removeItem(i, 1);
                } finally {
                    crafting = false;
                    refresh();
                }
            }
        });
        for (int i = 0; i < 27; i++) addSlot(new Slot(inv, i + 9, 8 + i % 9 * 18, 156 + i / 9 * 18));
        for (int i = 0; i < 9; i++) addSlot(new Slot(inv, i, 8 + i * 18, 214) {
            @Override public boolean mayPickup(Player player) { return getContainerSlot() != locked; }
            @Override public boolean mayPlace(ItemStack stack) { return getContainerSlot() != locked; }
        });
    }
    private ItemStack preview() {
        if (!(book.getItem() instanceof Tome tome)) return ItemStack.EMPTY;
        var spell = Scroll.Spell.match(tome.tier, input);
        return spell == null ? ItemStack.EMPTY : spell.write(input.getItem(0));
    }
    private void refresh() {
        if (!crafting) output.setItem(0, preview());
    }
    @Override public boolean stillValid(Player player) {
        return player.isAlive() && book.getItem() instanceof Tome && (player.level().isClientSide() || player.getItemInHand(hand) == book);
    }
    @Override public boolean canTakeItemForPickAll(ItemStack stack, Slot slot) {
        return slot.container != output && super.canTakeItemForPickAll(stack, slot);
    }
    @Override public boolean canDragTo(Slot slot) { return slot.container != output; }
    @Override public void clicked(int index, int button, ContainerInput action, Player player) {
        if (!stillValid(player) || action == ContainerInput.SWAP && button == locked) return;
        if (index >= 0 && index < slots.size() && getSlot(index).getItem().getItem() instanceof Tome) return;
        super.clicked(index, button, action, player);
    }
    @Override public ItemStack quickMoveStack(Player player, int index) {
        if (!stillValid(player) || index < 0 || index >= slots.size()) return ItemStack.EMPTY;
        var slot = getSlot(index);
        if (!slot.hasItem() || !slot.mayPickup(player)) return ItemStack.EMPTY;
        var stack = slot.getItem();
        var copy = stack.copy();
        boolean moved;
        if (index < 7) moved = moveItemStackTo(stack, 7, 43, true);
        else if (stack.getItem() instanceof Scroll) moved = moveItemStackTo(stack, 0, 1, false);
        else moved = moveItemStackTo(stack, 1, 6, false);
        if (!moved) return ItemStack.EMPTY;
        if (stack.isEmpty()) slot.setByPlayer(ItemStack.EMPTY);
        else slot.setChanged();
        slot.onTake(player, copy);
        return copy;
    }
    @Override public void removed(Player player) {
        super.removed(player);
        if (!player.level().isClientSide()) {
            crafting = true;
            for (int i = 0; i < 6; i++) {
                var stack = input.removeItemNoUpdate(i);
                if (!stack.isEmpty()) player.drop(stack, false);
            }
        }
    }
}
