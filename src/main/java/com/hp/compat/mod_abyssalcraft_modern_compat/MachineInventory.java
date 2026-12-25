package com.hp.compat.mod_abyssalcraft_modern_compat;

import net.minecraft.core.*;
import net.minecraft.world.*;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.*;
import net.minecraft.world.level.block.state.*;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;

abstract class MachineInventory extends RandomizableContainerBlockEntity implements WorldlyContainer {
    protected NonNullList<ItemStack> items;

    MachineInventory(BlockEntityType<?> type, BlockPos pos, BlockState state, int count) {
        super(type, pos, state);
        items = NonNullList.withSize(count, ItemStack.EMPTY);
    }
    @Override public int getContainerSize() { return items.size(); }
    @Override protected NonNullList<ItemStack> getItems() { return items; }
    @Override protected void setItems(NonNullList<ItemStack> entries) { items = entries; }

    @Override protected void saveAdditional(ValueOutput output) {
        super.saveAdditional(output);
        ContainerHelper.saveAllItems(output, items);
    }
    @Override protected void loadAdditional(ValueInput input) {
        super.loadAdditional(input);
        items = NonNullList.withSize(getContainerSize(), ItemStack.EMPTY);
        ContainerHelper.loadAllItems(input, items);
    }
}
