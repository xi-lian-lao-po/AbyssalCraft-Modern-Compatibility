package com.hp.compat.mod_abyssalcraft_modern_compat;

import com.mojang.serialization.MapCodec;
import java.util.stream.IntStream;
import net.minecraft.core.*;
import net.minecraft.nbt.*;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.*;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.*;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.*;
import net.minecraft.world.level.block.state.*;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.shapes.*;

final class StateTransformer extends WorkshopBlock {
    private static final BooleanProperty TABLET = BooleanProperty.create("tablet");
    private static final VoxelShape SHAPE = box(1.6, 0, 1.6, 14.4, 12, 14.4);

    StateTransformer() {
        super(Materials.blockProps().mapColor(MapColor.STONE).strength(2, 4).requiresCorrectToolForDrops().noOcclusion());
        registerDefaultState(defaultBlockState().setValue(TABLET, false));
    }
    @Override protected MapCodec<? extends BaseEntityBlock> codec() { return MapCodec.unit(this); }
    @Override protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) { builder.add(FACING, TABLET); }
    @Override public VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) { return SHAPE; }
    @Override public BlockEntity newBlockEntity(BlockPos pos, BlockState state) { return new Machine(pos, state); }
    @Override public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
        return level.isClientSide() ? null : createTickerHelper(type, Storage.TRANSFORMER.get(), Machine::process);
    }

    static final class Machine extends MachineInventory {
        private static final int[] NONE = {}, TABLET_SLOT = {0}, ALL = IntStream.range(0, 50).toArray();
        private final SimpleContainerData data = new SimpleContainerData(2);
        private boolean changed = true;
        private boolean ready;

        Machine(BlockPos pos, BlockState state) { super(Storage.TRANSFORMER.get(), pos, state, 50); }
        @Override protected Component getDefaultName() { return Component.translatable("container.abyssalcraft.statetransformer"); }
        @Override protected AbstractContainerMenu createMenu(int id, Inventory player) {
            return new TransformerMenu(id, player, this, data);
        }
        @Override public void setChanged() {
            changed = true;
            super.setChanged();
        }
        @Override protected void saveAdditional(ValueOutput output) {
            super.saveAdditional(output);
            output.putInt("ProcessingTime", data.get(0));
            output.putInt("Mode", data.get(1));
        }
        @Override protected void loadAdditional(ValueInput input) {
            super.loadAdditional(input);
            data.set(0, Math.max(0, Math.min(199, input.getIntOr("ProcessingTime", 0))));
            data.set(1, input.getIntOr("Mode", 0) == 1 ? 1 : 0);
            changed = true;
        }
        private boolean extracting() { return data.get(1) == 1; }
        @Override public int[] getSlotsForFace(Direction side) {
            if (extracting()) return side == Direction.UP ? TABLET_SLOT : side == Direction.DOWN ? ALL : NONE;
            return side == Direction.UP ? ALL : TABLET_SLOT;
        }
        @Override public boolean canPlaceItem(int slot, ItemStack stack) {
            return slot == 0 ? StoneTablet.accepts(stack) : StoneTablet.cargo(stack);
        }
        @Override public boolean canPlaceItemThroughFace(int slot, ItemStack stack, Direction face) {
            if (data.get(0) != 0 || !canPlaceItem(slot, stack)) return false;
            if (extracting()) return slot == 0 && face == Direction.UP && StoneTablet.filled(stack);
            return slot == 0 ? face.getAxis().isHorizontal() && StackData.read(stack).isEmpty() : face == Direction.UP;
        }
        @Override public boolean canTakeItemThroughFace(int slot, ItemStack stack, Direction face) {
            if (data.get(0) != 0 || face != Direction.DOWN) return false;
            if (extracting()) return slot != 0 || !StoneTablet.filled(stack);
            return slot == 0 && StoneTablet.filled(stack);
        }

        private boolean canRun() {
            var tablet = items.get(0);
            if (!StoneTablet.accepts(tablet) || tablet.getCount() != 1) return false;
            boolean cargo = false;
            for (int i = 1; i < items.size(); i++) {
                if (items.get(i).isEmpty()) continue;
                if (extracting() || !StoneTablet.cargo(items.get(i))) return false;
                cargo = true;
            }
            return extracting() ? StoneTablet.filled(tablet) : cargo && StackData.read(tablet).isEmpty();
        }

        private boolean pack(HolderLookup.Provider registries, ItemStack tablet) {
            ListTag entries = new ListTag();
            float energy = 0;
            for (int i = 1; i < items.size(); i++) {
                ItemStack stack = items.get(i);
                if (stack.isEmpty()) continue;
                CompoundTag entry = StackData.save(registries, stack);
                entry.putInt("Slot", i);
                entries.add(entry);
                energy += stack.getCount() * (64 / stack.getMaxStackSize());
            }
            // 防止封存后单件物品超过网络同步的标签大小上限。
            if (entries.sizeInBytes() > 2_000_000) return false;
            float stored = energy;
            StackData.update(tablet, tag -> {
                tag.put("ItemInventory", entries);
                tag.putFloat("PotEnergy", stored);
            });
            for (int i = 1; i < items.size(); i++) items.set(i, ItemStack.EMPTY);
            return true;
        }

        private boolean unpack(HolderLookup.Provider registries, ItemStack tablet) {
            ListTag entries = StackData.getList(tablet, "ItemInventory", Tag.TAG_COMPOUND);
            if (entries.size() > 49) return false;
            // 整张石板核对成功后统一写入，避免坏槽位覆盖物品或部分取出。
            var restored = NonNullList.withSize(50, ItemStack.EMPTY);
            for (int i = 0; i < entries.size(); i++) {
                CompoundTag entry = entries.getCompoundOrEmpty(i);
                int slot = entry.getIntOr("Slot", -1);
                if (slot < 1 || slot >= 50 || !restored.get(slot).isEmpty()) return false;
                ItemStack stack = StackData.load(registries, entry.copy());
                if (!StoneTablet.cargo(stack) || stack.getCount() > Math.min(64, stack.getMaxStackSize())) return false;
                restored.set(slot, stack);
            }
            for (int i = 1; i < items.size(); i++) items.set(i, restored.get(i));
            StackData.update(tablet, tag -> {
                tag.remove("ItemInventory");
                tag.remove("PotEnergy");
            });
            return true;
        }

        static void process(Level level, BlockPos pos, BlockState state, Machine machine) {
            if (machine.changed) {
                machine.changed = false;
                boolean present = !machine.items.get(0).isEmpty();
                if (state.getValue(TABLET) != present)
                    level.setBlock(pos, state.setValue(TABLET, present), Block.UPDATE_ALL);
                machine.ready = machine.canRun();
            }
            int progress = machine.data.get(0);
            if (!machine.ready && progress == 0) return;
            progress = machine.ready ? progress + 1 : 0;
            if (progress == 200) {
                progress = 0;
                ItemStack tablet = machine.items.get(0);
                machine.ready = false;
                var registries = level.registryAccess();
                if (machine.canRun() && (machine.extracting() ? machine.unpack(registries, tablet) : machine.pack(registries, tablet)))
                    machine.setChanged();
            }
            machine.data.set(0, progress);
            level.blockEntityChanged(pos);
        }
    }
}
