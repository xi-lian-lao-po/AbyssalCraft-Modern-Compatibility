package com.hp.compat.mod_abyssalcraft_modern_compat;

import java.util.List;
import net.minecraft.core.*;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.*;
import net.minecraft.world.level.material.MapColor;
import net.minecraftforge.common.capabilities.*;
import net.minecraftforge.common.util.LazyOptional;
import net.minecraftforge.items.IItemHandler;

final class Materializer extends WorkshopBlock {
    Materializer() {
        super(Properties.of().mapColor(MapColor.STONE).strength(100, Float.MAX_VALUE).requiresCorrectToolForDrops());
    }

    @Override protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING);
    }
    @Override public BlockEntity newBlockEntity(BlockPos pos, BlockState state) { return new Machine(pos, state); }
    @Override public int getAnalogOutputSignal(BlockState state, Level level, BlockPos pos) {
        if (!(level.getBlockEntity(pos) instanceof Machine machine)) return 0;
        float total = 0;
        for (int i = 0; i < 2; i++) {
            var stack = machine.getItem(i);
            if (!stack.isEmpty()) total += (float)stack.getCount() / stack.getMaxStackSize();
        }
        for (var recipe : machine.available()) total += (float)recipe.output().getCount() / recipe.output().getMaxStackSize();
        return total == 0 ? 0 : 1 + (int)(14 * total / 550);
    }

    static final class Machine extends MachineInventory implements IItemHandler {
        private static final int[] NONE = {};
        private LazyOptional<IItemHandler> bottom = LazyOptional.of(() -> this);
        private List<MatterRecipes.Recipe> revision, available = List.of();
        private int quote;

        Machine(BlockPos pos, BlockState state) { super(Storage.MATERIALIZER.get(), pos, state, 2); }

        @Override protected Component getDefaultName() { return Component.translatable("container.abyssalcraft.materializer"); }
        @Override protected AbstractContainerMenu createMenu(int id, Inventory inventory) { return new MatterMenu(id, inventory, this); }

        @Override public void setItem(int slot, ItemStack stack) {
            if (slot == 1 && !stack.isEmpty() && level != null && !level.isClientSide) quote = level.random.nextInt(7) + 1;
            super.setItem(slot, stack);
        }
        int quote() { return items.get(1).isEmpty() ? 0 : quote; }
        @Override public void load(CompoundTag tag) {
            super.load(tag);
            quote = Math.max(0, Math.min(7, tag.getInt("Quote")));
            revision = null;
        }
        @Override protected void saveAdditional(CompoundTag tag) {
            super.saveAdditional(tag);
            tag.putInt("Quote", quote());
        }
        @Override public void setChanged() {
            revision = null;
            super.setChanged();
        }
        List<MatterRecipes.Recipe> available() {
            var current = MatterRecipes.recipes;
            if (revision != current) {
                available = MatterRecipes.available(items.get(0), current);
                revision = current;
            }
            return available;
        }

        // 预览不存进方块背包。只有校验当前配方仍可用且完整扣料后才产生可取走的物品。
        ItemStack craft(int index, MatterRecipes.Recipe expected, int amount, boolean simulate) {
            if (isRemoved() || level == null || level.isClientSide || index < 0 || index >= available().size()
                    || available.get(index) != expected) return ItemStack.EMPTY;
            var result = MatterRecipes.make(items.get(0), expected, amount, simulate);
            if (!simulate && !result.isEmpty()) setChanged();
            return result;
        }

        @Override public int[] getSlotsForFace(Direction face) { return NONE; }
        @Override public boolean canPlaceItem(int slot, ItemStack stack) { return false; }
        @Override public boolean canPlaceItemThroughFace(int slot, ItemStack stack, Direction face) { return false; }
        @Override public boolean canTakeItemThroughFace(int slot, ItemStack stack, Direction face) { return false; }
        @Override public <T> LazyOptional<T> getCapability(Capability<T> type, Direction side) {
            if (type == ForgeCapabilities.ITEM_HANDLER)
                return side == Direction.DOWN && !isRemoved() ? bottom.cast() : LazyOptional.empty();
            return super.getCapability(type, side);
        }
        @Override public void invalidateCaps() {
            bottom.invalidate();
            super.invalidateCaps();
        }
        @Override public void reviveCaps() {
            super.reviveCaps();
            bottom = LazyOptional.of(() -> this);
        }

        @Override public int getSlots() { return 548; }
        @Override public ItemStack getStackInSlot(int slot) {
            if (slot < 0 || slot >= available().size()) return ItemStack.EMPTY;
            return available.get(slot).output().copy();
        }
        @Override public ItemStack insertItem(int slot, ItemStack stack, boolean simulate) { return stack; }
        @Override public ItemStack extractItem(int slot, int amount, boolean simulate) {
            if (amount <= 0 || slot < 0 || slot >= available().size()) return ItemStack.EMPTY;
            var recipe = available.get(slot);
            return amount < recipe.output().getCount() ? ItemStack.EMPTY : craft(slot, recipe, 1, simulate);
        }
        @Override public int getSlotLimit(int slot) {
            return slot >= 0 && slot < available().size() ? available.get(slot).output().getCount() : 1;
        }
        @Override public boolean isItemValid(int slot, ItemStack stack) { return false; }
    }
}
