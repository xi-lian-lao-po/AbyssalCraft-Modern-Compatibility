package com.hp.compat.mod_abyssalcraft_modern_compat;

import java.util.*;
import net.minecraft.core.*;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.world.*;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.*;
import net.minecraft.world.inventory.*;
import net.minecraft.world.item.*;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.entity.*;
import net.minecraft.world.level.block.state.*;
import net.minecraft.world.level.block.state.properties.*;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraftforge.common.capabilities.*;
import net.minecraftforge.common.util.LazyOptional;
import net.minecraftforge.items.IItemHandler;
import net.minecraftforge.items.wrapper.SidedInvWrapper;

final class Engraver extends WorkshopBlock {
    private static final Map<Item, Relics.Engraving> DIES = new IdentityHashMap<>();
    private static final Map<Item, Float> COINS = new IdentityHashMap<>();

    Engraver() {
        super(Properties.of().mapColor(MapColor.STONE).sound(SoundType.STONE).strength(2.5F, 12).requiresCorrectToolForDrops().noOcclusion());
    }

    static void prepare() {
        for (var pair : Relics.DIES.entrySet()) {
            var spec = pair.getValue();
            DIES.put(Materials.items.get(pair.getKey()).get(), spec);
            COINS.put(Materials.items.get(spec.coin()).get(), spec.experience());
        }
    }
    static boolean die(ItemStack stack) { return DIES.containsKey(stack.getItem()); }
    static boolean coin(ItemStack stack) { return COINS.containsKey(stack.getItem()); }
    static float experience(ItemStack stack) { return COINS.getOrDefault(stack.getItem(), 0F); }

    @Override protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) { builder.add(FACING); }
    @Override public BlockEntity newBlockEntity(BlockPos pos, BlockState state) { return new Machine(pos, state); }
    @Override public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
        return level.isClientSide ? null : createTickerHelper(type, Storage.ENGRAVER.get(), Machine::process);
    }
    static final class Machine extends MachineInventory {
        private static final int[] TOP = {0}, BOTTOM = {2, 1}, SIDES = {1};
        private int progress;
        private final DataSlot synced = new DataSlot() {
            @Override public int get() { return progress; }
            @Override public void set(int value) { progress = value; }
        };
        Machine(BlockPos pos, BlockState state) { super(Storage.ENGRAVER.get(), pos, state, 3); }
        @Override protected Component getDefaultName() { return Component.translatable("container.abyssalcraft.engraver"); }
        @Override protected AbstractContainerMenu createMenu(int window, Inventory inventory) {
            return new EngraverMenu(window, inventory, this, synced);
        }
        @Override protected void saveAdditional(CompoundTag tag) {
            super.saveAdditional(tag);
            tag.putInt("ProcessTime", progress);
        }
        @Override public void load(CompoundTag tag) {
            super.load(tag);
            progress = Math.max(0, Math.min(199, tag.getInt("ProcessTime")));
        }
        private Item result() {
            var input = items.get(0);
            var stamp = items.get(1);
            if (input.isEmpty() || stamp.isEmpty() || stamp.getCount() != 1 || !coin(input)) return null;
            var die = DIES.get(stamp.getItem());
            if (die == null || stamp.getDamageValue() >= die.durability()) return null;
            boolean blank = input.is(Materials.items.get("coin").get());
            if (blank == die.coin().equals("coin")) return null;
            Item target = Materials.items.get(die.coin()).get();
            ItemStack output = items.get(2);
            return output.isEmpty() || output.is(target) && !output.hasTag() && output.getCount() < output.getMaxStackSize() ? target : null;
        }

        private static void process(Level level, BlockPos pos, BlockState state, Machine machine) {
            Item target = machine.result();
            if (target == null) {
                if (machine.progress != 0) {
                    machine.progress = 0;
                    level.blockEntityChanged(pos);
                }
                return;
            }
            if (++machine.progress < 200) {
                level.blockEntityChanged(pos);
                return;
            }
            machine.progress = 0;
            var items = machine.items;
            items.get(0).shrink(1);
            var stamp = items.get(1);
            stamp.setDamageValue(stamp.getDamageValue() + 1);
            if (stamp.getDamageValue() >= stamp.getMaxDamage()) items.set(1, ItemStack.EMPTY);
            if (items.get(2).isEmpty()) items.set(2, new ItemStack(target));
            else items.get(2).grow(1);
            machine.setChanged();
        }
        @Override public boolean canPlaceItem(int slot, ItemStack stack) {
            return slot == 0 || slot == 1 && die(stack) && items.get(1).isEmpty() && stack.getCount() == 1;
        }
        @Override public int[] getSlotsForFace(Direction face) {
            return face == Direction.UP ? TOP : face == Direction.DOWN ? BOTTOM : SIDES;
        }
        @Override public boolean canPlaceItemThroughFace(int slot, ItemStack stack, Direction face) { return canPlaceItem(slot, stack); }
        @Override public boolean canTakeItemThroughFace(int slot, ItemStack stack, Direction face) { return false; }

    }
}
