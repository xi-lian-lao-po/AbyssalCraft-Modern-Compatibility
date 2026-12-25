package com.hp.compat.mod_abyssalcraft_modern_compat;

import com.mojang.serialization.MapCodec;
import java.util.*;
import net.minecraft.core.*;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.*;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.*;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.player.*;
import net.minecraft.world.inventory.*;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.*;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.entity.*;
import net.minecraft.world.level.block.state.*;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.phys.*;
import net.minecraft.world.phys.shapes.*;

final class Depositioner extends BaseEntityBlock {
    private static final VoxelShape SHAPE = box(1.92, 0, 1.92, 14.08, 12, 14.08);
    Depositioner() { super(Properties.of().mapColor(MapColor.STONE).strength(2, 4).noOcclusion().requiresCorrectToolForDrops()); }
    @Override protected MapCodec<? extends BaseEntityBlock> codec() { return MapCodec.unit(this); }
    @Override public VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) { return SHAPE; }
    @Override public RenderShape getRenderShape(BlockState state) { return RenderShape.MODEL; }
    @Override public BlockEntity newBlockEntity(BlockPos pos, BlockState state) { return new Machine(pos, state); }
    @Override public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
        return createTickerHelper(type, Storage.DEPOSITIONER.get(), Machine::tick);
    }
    @Override protected ItemInteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand, BlockHitResult hit) {
        if (stack.getItem() instanceof Charm) return ItemInteractionResult.SKIP_DEFAULT_BLOCK_INTERACTION;
        return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
    }
    @Override protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (!level.isClientSide && level.getBlockEntity(pos) instanceof Machine machine) player.openMenu(machine);
        return InteractionResult.sidedSuccess(level.isClientSide);
    }
    @Override public void onRemove(BlockState state, Level world, BlockPos pos, BlockState next, boolean moving) {
        if (!next.is(this) && !world.isClientSide && world.getBlockEntity(pos) instanceof Machine node)
            Containers.dropContents(world, pos, node);
        super.onRemove(state, world, pos, next, moving);
    }
    @Override public void setPlacedBy(Level level, BlockPos pos, BlockState state, LivingEntity placer, ItemStack stack) {
        if (!level.isClientSide && level.getBlockEntity(pos) instanceof Machine machine) {
            var data = StackData.read(stack);
            if (!data.isEmpty()) {
                machine.readWork(level.registryAccess(), data);
                machine.changedBoost();
            }
        }
    }

    static final class Machine extends MachineInventory implements Charm.Target {
        private static final int[] TOP = {0}, BOTTOM = {1}, NONE = {};
        private final SimpleContainerData data = new SimpleContainerData(2);
        private final DarklandsConversion area = new DarklandsConversion();
        private final PotentialNetwork network = new PotentialNetwork();
        private Charm.Boost boost = Charm.Boost.EMPTY;
        private ItemStack tablet = ItemStack.EMPTY;
        private float energy;
        private int tolerance;

        Machine(BlockPos pos, BlockState state) { super(Storage.DEPOSITIONER.get(), pos, state, 2); }
        @Override protected Component getDefaultName() { return Component.translatable("container.abyssalcraft.energydepositioner"); }
        @Override protected AbstractContainerMenu createMenu(int id, Inventory player) { return new DepositionMenu(id, player, this, data); }
        @Override public int[] getSlotsForFace(Direction side) { return side == Direction.UP ? TOP : side == Direction.DOWN ? BOTTOM : NONE; }
        @Override public boolean canPlaceItem(int slot, ItemStack stack) { return slot == 0 && StoneTablet.accepts(stack); }
        @Override public boolean canPlaceItemThroughFace(int slot, ItemStack stack, Direction face) {
            return face == Direction.UP && canPlaceItem(slot, stack);
        }
        @Override public boolean canTakeItemThroughFace(int slot, ItemStack stack, Direction face) {
            return face == Direction.DOWN && slot == 1;
        }
        @Override public Charm.Boost boost() { return boost; }
        @Override public void changeBoost(Charm.Boost next, String deity) {
            boost = next;
            changedBoost();
        }
        private void changedBoost() {
            network.invalidate();
            setChanged();
            if (level != null) level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), 2);
        }
        @Override public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
            CompoundTag tag = new CompoundTag();
            tag.putString("ActiveAmplifier", boost.name());
            return tag;
        }
        @Override public ClientboundBlockEntityDataPacket getUpdatePacket() { return ClientboundBlockEntityDataPacket.create(this); }
        @Override protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
            super.saveAdditional(tag, registries);
            tag.putInt("ProcessingTime", data.get(0));
            tag.putFloat("PotEnergy", energy);
            tag.putInt("Tolerance", tolerance);
            if (boost != Charm.Boost.EMPTY) tag.putString("ActiveAmplifier", boost.name());
            if (!tablet.isEmpty()) tag.put("ProcessingStack", StackData.save(registries, tablet));
            area.write(tag);
        }
        @Override protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
            super.loadAdditional(tag, registries);
            readWork(registries, tag);
        }
        private void readWork(HolderLookup.Provider registries, CompoundTag tag) {
            boost = Charm.Boost.EMPTY;
            for (var value : Charm.Boost.values()) if (value.name().equals(tag.getString("ActiveAmplifier"))) boost = value;
            float stored = tag.getFloat("PotEnergy");
            energy = Float.isFinite(stored) ? Math.max(0, Math.min(10000, stored)) : 0;
            tolerance = Math.max(0, Math.min(200, tag.getInt("Tolerance")));
            tablet = tag.contains("ProcessingStack", Tag.TAG_COMPOUND) ? StackData.load(registries, tag.getCompound("ProcessingStack")) : ItemStack.EMPTY;
            if (!StoneTablet.accepts(tablet) || !StoneTablet.filled(tablet)) tablet = ItemStack.EMPTY;
            data.set(0, tablet.isEmpty() ? 0 : Math.max(0, Math.min(199, tag.getInt("ProcessingTime"))));
            data.set(1, (int)energy);
            area.read(tag);
            network.invalidate();
        }

        private void process(ServerLevel world, BlockPos pos) {
            if (area.pending()) {
                if (area.step(world, pos)) setChanged();
                return;
            }
            if (!items.get(1).isEmpty()) return;
            if (tablet.isEmpty()) {
                var next = items.get(0);
                if (!StoneTablet.accepts(next) || !StoneTablet.filled(next)) return;
                float content = StackData.getFloat(next, "PotEnergy");
                if (!Float.isFinite(content) || content < 0) return;
                tablet = removeItemNoUpdate(0);
            }
            int progress = data.get(0) + 1;
            energy = Math.min(10000, energy + StackData.getFloat(tablet, "PotEnergy") / 200F);
            if (progress == 200) {
                progress = 0;
                float chance = area.start(world, pos);
                boolean cursed = world.random.nextFloat() < chance;
                StackData.update(tablet, tag -> {
                    tag.remove("ItemInventory");
                    tag.remove("PotEnergy");
                    if (cursed) tag.putBoolean("Cursed", true);
                });
                items.set(1, tablet);
                tablet = ItemStack.EMPTY;
            }
            data.set(0, progress);
            setChanged();
        }

        @Override public int rangeBonus() { return boost == Charm.Boost.RANGE ? 4 : 0; }
        private void distribute(ServerLevel world, BlockPos pos) {
            if (PotentialNetwork.nearSource(world, pos)) return;
            int period = boost == Charm.Boost.DURATION ? 80 : 120;
            float quanta = boost == Charm.Boost.POWER ? 30 : boost == Charm.Boost.EMPTY ? 15 : 20;
            float sent = network.distribute(world, pos, rangeBonus(), period, quanta, energy,
                    () -> tolerance += boost == Charm.Boost.EMPTY ? 1 : 2);
            if (sent > 0) {
                energy = Math.max(0, energy - sent);
                setChanged();
            }
        }
        @Override public boolean triggerEvent(int id, int data) {
            return PotentialNetwork.receive(level, worldPosition, id, data);
        }
        static void tick(Level level, BlockPos pos, BlockState state, Machine machine) {
            if (!(level instanceof ServerLevel world)) {
                if (machine.boost != Charm.Boost.EMPTY)
                    level.addParticle(ParticleTypes.PORTAL, pos.getX() + 0.5, pos.getY() + 0.9, pos.getZ() + 0.5, 0, 0, 0);
                return;
            }
            machine.process(world, pos);
            if (machine.energy > 0) machine.distribute(world, pos);
            machine.data.set(1, (int)machine.energy);
            if (machine.tolerance >= 200) {
                machine.tolerance = 0;
                machine.setChanged();
                Disruptions.trigger(world, pos, world.random.nextInt(7) == 5);
            }
        }
    }
}
