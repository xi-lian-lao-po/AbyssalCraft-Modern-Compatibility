package com.hp.compat.mod_abyssalcraft_modern_compat;

import com.mojang.serialization.MapCodec;
import java.util.List;
import net.minecraft.core.*;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.*;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.neoforged.neoforge.transfer.ResourceHandler;
import net.neoforged.neoforge.transfer.item.ItemResource;
import net.neoforged.neoforge.transfer.transaction.SnapshotJournal;
import net.neoforged.neoforge.transfer.transaction.TransactionContext;

final class Materializer extends WorkshopBlock {
    Materializer() {
        super(Materials.blockProps().mapColor(MapColor.STONE).strength(100, Float.MAX_VALUE).requiresCorrectToolForDrops());
    }

    @Override protected MapCodec<? extends BaseEntityBlock> codec() { return MapCodec.unit(this); }
    @Override protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING);
    }
    @Override public BlockEntity newBlockEntity(BlockPos pos, BlockState state) { return new Machine(pos, state); }
    @Override public int getAnalogOutputSignal(BlockState state, Level level, BlockPos pos, Direction direction) {
        if (!(level.getBlockEntity(pos) instanceof Machine machine)) return 0;
        float total = 0;
        for (int i = 0; i < 2; i++) {
            var stack = machine.getItem(i);
            if (!stack.isEmpty()) total += (float)stack.getCount() / stack.getMaxStackSize();
        }
        for (var recipe : machine.available()) total += (float)recipe.output().getCount() / recipe.output().getMaxStackSize();
        return total == 0 ? 0 : 1 + (int)(14 * total / 550);
    }

    static final class Machine extends MachineInventory implements ResourceHandler<ItemResource> {
        private static final int[] NONE = {};
        private List<MatterRecipes.Recipe> revision, available = List.of();
        private int quote;
        // 提取事务失败或回滚时恢复 0 号槽物品，仅在根事务提交时触发 setChanged。
        private final SnapshotJournal<ItemStack> journal = new SnapshotJournal<>() {
            @Override protected ItemStack createSnapshot() { return items.get(0).copy(); }
            @Override protected void revertToSnapshot(ItemStack snapshot) { items.set(0, snapshot); revision = null; }
            @Override protected void onRootCommit(ItemStack originalState) { setChanged(); }
        };

        Machine(BlockPos pos, BlockState state) { super(Storage.MATERIALIZER.get(), pos, state, 2); }

        @Override protected Component getDefaultName() { return Component.translatable("container.abyssalcraft.materializer"); }
        @Override protected AbstractContainerMenu createMenu(int id, Inventory inventory) { return new MatterMenu(id, inventory, this); }

        @Override public void setItem(int slot, ItemStack stack) {
            if (slot == 1 && !stack.isEmpty() && level != null && !level.isClientSide()) quote = level.getRandom().nextInt(7) + 1;
            super.setItem(slot, stack);
        }
        int quote() { return items.get(1).isEmpty() ? 0 : quote; }
        @Override protected void loadAdditional(ValueInput input) {
            super.loadAdditional(input);
            quote = Math.max(0, Math.min(7, input.getIntOr("Quote", 0)));
            revision = null;
        }
        @Override protected void saveAdditional(ValueOutput output) {
            super.saveAdditional(output);
            output.putInt("Quote", quote());
        }
        @Override public void setChanged() {
            revision = null;
            super.setChanged();
        }
        List<MatterRecipes.Recipe> available() {
            if (level == null) return List.of();
            var current = MatterRecipes.recipes;
            if (revision != current) {
                available = MatterRecipes.available(level.registryAccess(), items.get(0), current);
                revision = current;
            }
            return available;
        }

        // 预览不存进方块背包。只有校验当前配方仍可用且完整扣料后才产生可取走的物品。
        ItemStack craft(int index, MatterRecipes.Recipe expected, int amount, boolean simulate) {
            if (isRemoved() || level == null || level.isClientSide() || index < 0 || index >= available().size()
                    || available.get(index) != expected) return ItemStack.EMPTY;
            var result = MatterRecipes.make(level.registryAccess(), items.get(0), expected, amount, simulate);
            if (!simulate && !result.isEmpty()) setChanged();
            return result;
        }

        @Override public int[] getSlotsForFace(Direction face) { return NONE; }
        @Override public boolean canPlaceItem(int slot, ItemStack stack) { return false; }
        @Override public boolean canPlaceItemThroughFace(int slot, ItemStack stack, Direction face) { return false; }
        @Override public boolean canTakeItemThroughFace(int slot, ItemStack stack, Direction face) { return false; }

        @Override public int size() { return 548; }
        @Override public ItemResource getResource(int slot) {
            if (slot < 0 || slot >= available().size()) return ItemResource.EMPTY;
            return ItemResource.of(available.get(slot).output());
        }
        @Override public long getAmountAsLong(int slot) {
            if (slot < 0 || slot >= available().size()) return 0;
            return available.get(slot).output().getCount();
        }
        @Override public long getCapacityAsLong(int slot, ItemResource resource) {
            if (slot < 0 || slot >= available().size()) return 0;
            return available.get(slot).output().getCount();
        }
        @Override public boolean isValid(int slot, ItemResource resource) { return false; }
        @Override public int insert(int slot, ItemResource resource, int amount, TransactionContext transaction) { return 0; }
        @Override public int extract(int slot, ItemResource resource, int amount, TransactionContext transaction) {
            if (amount <= 0 || slot < 0 || slot >= available().size()) return 0;
            var recipe = available.get(slot);
            var output = recipe.output();
            if (!resource.matches(output) || amount < output.getCount()) return 0;
            if (craft(slot, recipe, 1, true).isEmpty()) return 0;
            journal.updateSnapshots(transaction);
            var crafted = MatterRecipes.make(level.registryAccess(), items.get(0), recipe, 1, false);
            if (crafted.isEmpty()) return 0;
            revision = null;
            return crafted.getCount();
        }
    }
}
