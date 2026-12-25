package com.hp.compat.mod_abyssalcraft_modern_compat;

import net.minecraft.core.NonNullList;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.util.ProblemReporter;
import net.minecraft.world.*;
import net.minecraft.world.entity.player.*;
import net.minecraft.world.inventory.*;
import net.minecraft.world.item.*;
import net.minecraft.world.level.block.ShulkerBoxBlock;
import net.minecraft.world.level.storage.TagValueInput;
import net.minecraft.world.level.storage.TagValueOutput;

final class SpiritMenu extends AbstractContainerMenu {
    private final ItemStack tablet;
    private final int locked;
    private final InteractionHand hand;
    private final DataSlot[] flags = { DataSlot.standalone(), DataSlot.standalone() };
    private static final String[] KEYS = {"FilterSubtype", "FilterNBT"};

    SpiritMenu(int id, Inventory inv, RegistryFriendlyByteBuf buf) { this(id, inv, buf.readEnum(InteractionHand.class)); }
    SpiritMenu(int id, Inventory inv, InteractionHand hand) {
        super(Storage.FILTER.get(), id);
        this.hand = hand;
        tablet = inv.player.getItemInHand(hand);
        locked = hand == InteractionHand.MAIN_HAND ? inv.getSelectedSlot() : 40;
        for (int i = 0; i < flags.length; i++) {
            flags[i].set(StackData.getBoolean(tablet, KEYS[i]) ? 1 : 0);
            addDataSlot(flags[i]);
        }
        var stacks = NonNullList.withSize(5, ItemStack.EMPTY);
        var registries = inv.player.registryAccess();
        boolean[] ready = {false};
        var contents = new SimpleContainer(5) {
            @Override public void setChanged() {
                super.setChanged();
                if (!ready[0] || inv.player.level().isClientSide()) return;
                for (int i = 0; i < 5; i++) stacks.set(i, getItem(i));
                if (isEmpty()) StackData.remove(tablet, "Items");
                else {
                    var out = TagValueOutput.createWithContext(ProblemReporter.DISCARDING, registries);
                    ContainerHelper.saveAllItems(out, stacks);
                    var encoded = out.buildResult();
                    StackData.update(tablet, tag -> tag.put("Items", encoded.getListOrEmpty("Items")));
                }
            }
        };
        if (!inv.player.level().isClientSide()) {
            var saved = StackData.read(tablet);
            if (!saved.isEmpty())
                ContainerHelper.loadAllItems(TagValueInput.create(ProblemReporter.DISCARDING, registries, saved), stacks);
            for (int i = 0; i < 5; i++) contents.setItem(i, stacks.get(i));
            ready[0] = true;
        }
        for (int i = 0; i < 5; i++) addSlot(new Slot(contents, i, 44 + i * 18, 17) {
            @Override public boolean mayPlace(ItemStack stack) {
                var item = stack.getItem();
                return !(item instanceof SpiritTablet || item instanceof StoneTablet || item instanceof CrystalBag ||
                        item instanceof BlockItem block && block.getBlock() instanceof ShulkerBoxBlock);
            }
        });
        for (int i = 0; i < 27; i++) addSlot(new Slot(inv, i + 9, 8 + i % 9 * 18, 84 + i / 9 * 18));
        for (int i = 0; i < 9; i++) addSlot(new Slot(inv, i, 8 + 18 * i, 142) {
            @Override public boolean mayPickup(Player player) { return getContainerSlot() != locked; }
            @Override public boolean mayPlace(ItemStack stack) { return getContainerSlot() != locked; }
        });
    }
    boolean flag(int id) { return flags[id].get() != 0; }
    @Override public boolean clickMenuButton(Player player, int id) {
        if (!stillValid(player) || id < 0 || id >= flags.length) return false;
        flags[id].set(flag(id) ? 0 : 1);
        if (!player.level().isClientSide()) StackData.putBoolean(tablet, KEYS[id], flag(id));
        return true;
    }
    @Override public boolean stillValid(Player player) {
        return player.isAlive() && (player.level().isClientSide() || player.getItemInHand(hand) == tablet
                && tablet.getItem() instanceof SpiritTablet && tablet.getCount() == 1);
    }
    @Override public void clicked(int index, int button, ContainerInput action, Player player) {
        if (!stillValid(player) || action == ContainerInput.SWAP && button == locked) return;
        if (index >= 0 && index < slots.size() && getSlot(index).getItem().getItem() instanceof SpiritTablet) return;
        super.clicked(index, button, action, player);
    }
    @Override public ItemStack quickMoveStack(Player player, int index) {
        if (!stillValid(player) || index < 0 || index >= slots.size()) return ItemStack.EMPTY;
        Slot slot = getSlot(index);
        if (!slot.hasItem() || !slot.mayPickup(player)) return ItemStack.EMPTY;
        var stack = slot.getItem();
        var copy = stack.copy();
        if (index < 5 ? !moveItemStackTo(stack, 5, 41, true) :
                !getSlot(0).mayPlace(stack) || !moveItemStackTo(stack, 0, 5, false)) return ItemStack.EMPTY;
        if (stack.isEmpty()) slot.setByPlayer(ItemStack.EMPTY);
        else slot.setChanged();
        slot.onTake(player, stack);
        return copy;
    }
}
