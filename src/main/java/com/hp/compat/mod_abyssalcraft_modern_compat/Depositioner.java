package com.hp.compat.mod_abyssalcraft_modern_compat;

import com.mojang.serialization.MapCodec;
import net.minecraft.core.*;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.*;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.server.level.ServerLevel;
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
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.*;
import net.minecraft.world.phys.shapes.*;

final class Depositioner extends BaseEntityBlock {
    private static final VoxelShape SHAPE = box(1.92, 0, 1.92, 14.08, 12, 14.08);
    Depositioner() { super(Materials.blockProps().mapColor(MapColor.STONE).strength(2, 4).noOcclusion().requiresCorrectToolForDrops()); }
    @Override protected MapCodec<? extends BaseEntityBlock> codec() { return MapCodec.unit(this); }
    @Override public VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) { return SHAPE; }
    @Override public RenderShape getRenderShape(BlockState state) { return RenderShape.MODEL; }
    @Override public BlockEntity newBlockEntity(BlockPos pos, BlockState state) { return new Machine(pos, state); }
    @Override public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
        return createTickerHelper(type, Storage.DEPOSITIONER.get(), Machine::tick);
    }
    @Override protected InteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand, BlockHitResult hit) {
        if (stack.getItem() instanceof Charm) return InteractionResult.PASS;
        return InteractionResult.TRY_WITH_EMPTY_HAND;
    }
    @Override protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (!level.isClientSide() && level.getBlockEntity(pos) instanceof Machine machine) player.openMenu(machine);
        return InteractionResult.SUCCESS;
    }
    @Override public void setPlacedBy(Level level, BlockPos pos, BlockState state, LivingEntity placer, ItemStack stack) {
        if (!level.isClientSide() && level.getBlockEntity(pos) instanceof Machine machine) {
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
        @Override protected void saveAdditional(ValueOutput output) {
            super.saveAdditional(output);
            output.putInt("ProcessingTime", data.get(0));
            output.putFloat("PotEnergy", energy);
            output.putInt("Tolerance", tolerance);
            if (boost != Charm.Boost.EMPTY) output.putString("ActiveAmplifier", boost.name());
            if (!tablet.isEmpty()) output.store("ProcessingStack", ItemStack.OPTIONAL_CODEC, tablet);
            CompoundTag areaTag = new CompoundTag();
            area.write(areaTag);
            if (!areaTag.isEmpty()) {
                output.putLong("AreaOrigin", areaTag.getLongOr("AreaOrigin", 0L));
                output.putString("AreaDimension", areaTag.getStringOr("AreaDimension", ""));
                areaTag.getIntArray("Conversion").ifPresent(arr -> output.putIntArray("Conversion", arr));
                areaTag.getIntArray("Converted").ifPresent(arr -> output.putIntArray("Converted", arr));
            }
        }
        @Override protected void loadAdditional(ValueInput input) {
            super.loadAdditional(input);
            boost = Charm.Boost.EMPTY;
            String savedBoost = input.getStringOr("ActiveAmplifier", "");
            for (var value : Charm.Boost.values()) if (value.name().equals(savedBoost)) boost = value;
            float stored = input.getFloatOr("PotEnergy", 0F);
            energy = Float.isFinite(stored) ? Math.max(0, Math.min(10000, stored)) : 0;
            tolerance = Math.max(0, Math.min(200, input.getIntOr("Tolerance", 0)));
            tablet = input.read("ProcessingStack", ItemStack.OPTIONAL_CODEC).orElse(ItemStack.EMPTY);
            if (!StoneTablet.accepts(tablet) || !StoneTablet.filled(tablet)) tablet = ItemStack.EMPTY;
            data.set(0, tablet.isEmpty() ? 0 : Math.max(0, Math.min(199, input.getIntOr("ProcessingTime", 0))));
            data.set(1, (int)energy);
            CompoundTag areaTag = new CompoundTag();
            input.getLong("AreaOrigin").ifPresent(v -> areaTag.putLong("AreaOrigin", v));
            input.getString("AreaDimension").ifPresent(v -> areaTag.putString("AreaDimension", v));
            input.getIntArray("Conversion").ifPresent(arr -> areaTag.putIntArray("Conversion", arr));
            input.getIntArray("Converted").ifPresent(arr -> areaTag.putIntArray("Converted", arr));
            area.read(areaTag);
            network.invalidate();
        }
        private void readWork(HolderLookup.Provider registries, CompoundTag tag) {
            boost = Charm.Boost.EMPTY;
            String savedBoost = tag.getStringOr("ActiveAmplifier", "");
            for (var value : Charm.Boost.values()) if (value.name().equals(savedBoost)) boost = value;
            float stored = tag.getFloatOr("PotEnergy", 0F);
            energy = Float.isFinite(stored) ? Math.max(0, Math.min(10000, stored)) : 0;
            tolerance = Math.max(0, Math.min(200, tag.getIntOr("Tolerance", 0)));
            tablet = tag.contains("ProcessingStack") ? StackData.load(registries, tag.getCompoundOrEmpty("ProcessingStack")) : ItemStack.EMPTY;
            if (!StoneTablet.accepts(tablet) || !StoneTablet.filled(tablet)) tablet = ItemStack.EMPTY;
            data.set(0, tablet.isEmpty() ? 0 : Math.max(0, Math.min(199, tag.getIntOr("ProcessingTime", 0))));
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
                boolean cursed = world.getRandom().nextFloat() < chance;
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
                Disruptions.trigger(world, pos, world.getRandom().nextInt(7) == 5);
            }
        }
    }
}
