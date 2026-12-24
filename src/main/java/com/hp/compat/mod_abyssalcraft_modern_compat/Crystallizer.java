package com.hp.compat.mod_abyssalcraft_modern_compat;

import net.minecraft.core.*;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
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

final class Crystallizer extends WorkshopBlock {
    private static final BooleanProperty LIT = BlockStateProperties.LIT;
    Crystallizer() {
        super(Properties.of().strength(2.5F, 12).sound(SoundType.STONE).mapColor(MapColor.STONE)
                .requiresCorrectToolForDrops().lightLevel(state -> state.getValue(LIT) ? 13 : 0));
        registerDefaultState(defaultBlockState().setValue(LIT, false));
    }
    @Override protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) { builder.add(FACING, LIT); }
    @Override public BlockEntity newBlockEntity(BlockPos pos, BlockState state) { return new Machine(pos, state); }
    @Override public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
        return level.isClientSide ? null : createTickerHelper(type, Storage.CRYSTALLIZER.get(), Machine::process);
    }
    @Override public void animateTick(BlockState state, Level level, BlockPos pos, RandomSource random) {
        if (!state.getValue(LIT)) return;
        Direction facing = state.getValue(FACING);
        double shift = random.nextDouble() * 0.6 - 0.3;
        double x = pos.getX() + 0.5 + (facing.getStepX() == 0 ? shift : facing.getStepX() * 0.52);
        double z = pos.getZ() + 0.5 + (facing.getStepZ() == 0 ? shift : facing.getStepZ() * 0.52);
        double y = pos.getY() + random.nextDouble() * 0.375;
        level.addParticle(ParticleTypes.SMOKE, x, y, z, 0, 0, 0);
        level.addParticle(ParticleTypes.FLAME, x, y, z, 0, 0, 0);
    }

    static final class Machine extends MachineInventory {
        private static final int[] TOP = {0}, BOTTOM = {2, 1, 3}, SIDE = {1};
        private final SimpleContainerData data = new SimpleContainerData(3);
        Machine(BlockPos pos, BlockState state) { super(Storage.CRYSTALLIZER.get(), pos, state, 4); }
        @Override protected Component getDefaultName() { return Component.translatable("container.abyssalcraft.crystallizer"); }
        @Override protected AbstractContainerMenu createMenu(int id, Inventory player) {
            return new CrystallizerMenu(id, player, this, data);
        }
        @Override protected void saveAdditional(CompoundTag tag) {
            super.saveAdditional(tag);
            tag.putInt("ShapeTime", data.get(0));
            tag.putInt("FormTime", data.get(1));
            tag.putInt("FuelLength", data.get(2));
        }
        @Override public void load(CompoundTag tag) {
            super.load(tag);
            data.set(0, Math.max(0, tag.getInt("ShapeTime")));
            data.set(1, Math.max(0, Math.min(199, tag.getInt("FormTime"))));
            data.set(2, Math.max(data.get(0), tag.getInt("FuelLength")));
        }
        @Override public int[] getSlotsForFace(Direction face) {
            return face == Direction.UP ? TOP : face == Direction.DOWN ? BOTTOM : SIDE;
        }
        @Override public boolean canPlaceItem(int slot, ItemStack item) {
            return slot == 0 || slot == 1 && CrystalRecipes.fuel(item) > 0;
        }
        @Override public boolean canPlaceItemThroughFace(int slot, ItemStack item, Direction face) { return canPlaceItem(slot, item); }
        @Override public boolean canTakeItemThroughFace(int slot, ItemStack stack, Direction face) {
            return face != Direction.DOWN || slot != 1 || stack.is(Items.WATER_BUCKET) || stack.is(Items.BUCKET);
        }

        private boolean fits(int slot, Item type, int count) {
            var stack = items.get(slot);
            return count == 0 || stack.isEmpty() || stack.is(type) && !stack.hasTag()
                    && stack.getCount() + count <= Math.min(getMaxStackSize(), stack.getMaxStackSize());
        }
        private void deposit(int slot, Item type, int count) {
            if (count == 0) return;
            if (items.get(slot).isEmpty()) items.set(slot, new ItemStack(type, count));
            else items.get(slot).grow(count);
        }
        private void consume(int slot) {
            var stack = items.get(slot);
            if (stack.getCount() > 1) stack.shrink(1);
            else items.set(slot, stack.is(Items.POTION) ? new ItemStack(Items.GLASS_BOTTLE) : stack.getCraftingRemainingItem());
        }
        private static void process(Level level, BlockPos pos, BlockState state, Machine machine) {
            var data = machine.data;
            int heat = data.get(0), progress = data.get(1);
            if (heat == 0 && progress == 0 && !state.getValue(LIT)
                    && (machine.items.get(0).isEmpty() || machine.items.get(1).isEmpty())) return;
            int fuel = Math.max(0, heat - 1);
            var products = CrystalRecipes.get(machine.items.get(0));
            boolean ready = products != null && machine.fits(2, products.first(), products.amount())
                    && machine.fits(3, products.second(), products.extra());
            boolean changed = false;
            if (fuel == 0 && ready) {
                fuel = CrystalRecipes.fuel(machine.items.get(1));
                if (fuel > 0) {
                    data.set(2, fuel);
                    machine.consume(1);
                    changed = true;
                }
            }
            int next = fuel > 0 && ready ? progress + 1 : 0;
            if (next == 200) {
                machine.deposit(2, products.first(), products.amount());
                machine.deposit(3, products.second(), products.extra());
                machine.consume(0);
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
