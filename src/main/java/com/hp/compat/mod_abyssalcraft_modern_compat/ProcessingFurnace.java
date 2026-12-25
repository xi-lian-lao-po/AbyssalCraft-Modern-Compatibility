package com.hp.compat.mod_abyssalcraft_modern_compat;

import com.mojang.serialization.MapCodec;
import net.minecraft.core.*;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.*;
import net.minecraft.world.item.*;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.entity.*;
import net.minecraft.world.level.block.state.*;
import net.minecraft.world.level.block.state.properties.*;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;

final class ProcessingFurnace extends WorkshopBlock {
    private static final BooleanProperty LIT = BlockStateProperties.LIT;
    private final boolean transmute;

    ProcessingFurnace(boolean transmute) {
        super(Materials.blockProps().strength(2.5F, 12).sound(SoundType.STONE).mapColor(MapColor.STONE)
                .requiresCorrectToolForDrops().lightLevel(state -> state.getValue(LIT) ? 13 : 0));
        this.transmute = transmute;
        registerDefaultState(defaultBlockState().setValue(LIT, false));
    }
    @Override protected MapCodec<? extends BaseEntityBlock> codec() { return MapCodec.unit(this); }
    @Override protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) { builder.add(FACING, LIT); }
    @Override public BlockEntity newBlockEntity(BlockPos pos, BlockState state) { return new Machine(pos, state); }
    @Override public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
        return level.isClientSide() ? null : createTickerHelper(type, transmute ? Storage.TRANSMUTATOR.get() : Storage.CRYSTALLIZER.get(), Machine::process);
    }
    @Override public void animateTick(BlockState state, Level level, BlockPos pos, RandomSource random) {
        if (!state.getValue(LIT) || !SurfaceOres.BLOCK_PARTICLES.get()) return;
        Direction facing = state.getValue(FACING);
        double y = pos.getY() + random.nextDouble() * 0.375;
        double shift = random.nextDouble() * 0.6 - 0.3;
        double x = pos.getX() + 0.5 + (facing.getStepX() == 0 ? shift : facing.getStepX() * 0.52);
        double z = pos.getZ() + 0.5 + (facing.getStepZ() == 0 ? shift : facing.getStepZ() * 0.52);
        level.addParticle(ParticleTypes.SMOKE, x, y, z, 0, 0, 0);
        level.addParticle(transmute ? Storage.CORAL_DUST.get() : ParticleTypes.FLAME, x, y, z, 0, 0, 0);
    }

    static final class Machine extends MachineInventory {
        private static final int[] TOP = {0}, BOTTOM = {2, 1, 3}, SINGLE = {2, 1}, SIDE = {1};
        private final SimpleContainerData data = new SimpleContainerData(3);
        private final boolean transmute;

        Machine(BlockPos pos, BlockState state) {
            this(pos, state, ((ProcessingFurnace)state.getBlock()).transmute);
        }
        private Machine(BlockPos pos, BlockState state, boolean transmute) {
            super(transmute ? Storage.TRANSMUTATOR.get() : Storage.CRYSTALLIZER.get(), pos, state, transmute ? 3 : 4);
            this.transmute = transmute;
        }
        private int burnTime(ItemStack stack) {
            return transmute ? Transmutation.fuel(stack) : CrystalRecipes.fuel(stack);
        }
        @Override protected Component getDefaultName() { return Component.translatable(transmute ? "container.abyssalcraft.transmutator" : "container.abyssalcraft.crystallizer"); }
        @Override protected AbstractContainerMenu createMenu(int id, Inventory player) {
            return new ProcessingMenu(id, player, this, data);
        }
        @Override protected void saveAdditional(ValueOutput output) {
            super.saveAdditional(output);
            output.putInt(transmute ? "BurnTime" : "ShapeTime", data.get(0));
            output.putInt(transmute ? "ProcessTime" : "FormTime", data.get(1));
            output.putInt("FuelLength", data.get(2));
        }
        @Override protected void loadAdditional(ValueInput input) {
            super.loadAdditional(input);
            data.set(0, Math.max(0, input.getIntOr(transmute ? "BurnTime" : "ShapeTime", 0)));
            data.set(1, Math.max(0, Math.min(199, input.getIntOr(transmute ? "ProcessTime" : "FormTime", 0))));
            data.set(2, Math.max(data.get(0), input.getIntOr("FuelLength", 0)));
        }
        @Override public int[] getSlotsForFace(Direction face) {
            return face == Direction.UP ? TOP : face == Direction.DOWN ? (transmute ? SINGLE : BOTTOM) : SIDE;
        }
        @Override public boolean canPlaceItem(int slot, ItemStack item) {
            return slot == 0 || slot == 1 && burnTime(item) > 0;
        }
        @Override public boolean canPlaceItemThroughFace(int slot, ItemStack item, Direction face) { return canPlaceItem(slot, item); }
        @Override public boolean canTakeItemThroughFace(int slot, ItemStack stack, Direction face) {
            return face != Direction.DOWN || slot != 1 || stack.is(Items.WATER_BUCKET) || stack.is(Items.BUCKET);
        }

        private boolean fits(int slot, ItemStack output) {
            var stack = items.get(slot);
            return output.isEmpty() || (stack.isEmpty() || ItemStack.isSameItemSameComponents(stack, output))
                    && stack.getCount() + output.getCount() <= Math.min(getMaxStackSize(), output.getMaxStackSize());
        }
        private void deposit(int slot, ItemStack output) {
            if (output.isEmpty()) return;
            if (items.get(slot).isEmpty()) items.set(slot,output.copy());
            else items.get(slot).grow(output.getCount());
        }
        private void consume(int slot) {
            var stack = items.get(slot);
            if (stack.getCount() > 1) stack.shrink(1);
            else if (stack.is(Items.POTION)) items.set(slot, new ItemStack(Items.GLASS_BOTTLE));
            else {
                var remainder = stack.getCraftingRemainder();
                items.set(slot, remainder == null ? ItemStack.EMPTY : remainder.create());
            }
        }
        private static void process(Level level, BlockPos pos, BlockState state, Machine machine) {
            var data = machine.data;
            int heat = data.get(0), progress = data.get(1);
            if (heat == 0 && progress == 0 && !state.getValue(LIT)
                    && (machine.items.get(0).isEmpty() || machine.items.get(1).isEmpty())) return;
            int fuel = Math.max(0, heat - 1);
            var input = machine.items.get(0);
            var products = machine.transmute ? Transmutation.get(input) : CrystalRecipes.get(input);
            boolean ready = products != null && machine.fits(2, products.first())
                    && (machine.transmute || machine.fits(3, products.second()));
            boolean changed = false;
            if (fuel == 0 && ready) {
                fuel = machine.burnTime(machine.items.get(1));
                if (fuel > 0) {
                    data.set(2, fuel);
                    machine.consume(1);
                    changed = true;
                }
            }
            int next = fuel > 0 && ready ? progress + 1 : 0;
            if (next == 200) {
                machine.deposit(2, products.first());
                if (machine.transmute) {
                    // 旧转化器只在燃料槽退回容器，水桶和熔岩桶作原料时整体消耗。
                    input.shrink(1);
                } else {
                    machine.deposit(3, products.second());
                    machine.consume(0);
                }
                next = 0;
                changed = true;
            }
            data.set(0, fuel);
            data.set(1, next);
            if (state.getValue(LIT) != (fuel > 0)) level.setBlock(pos, state.setValue(LIT, fuel > 0), 3);
            if (changed) machine.setChanged();
            else if (heat != fuel || progress != next) level.blockEntityChanged(pos);
        }
    }
}
