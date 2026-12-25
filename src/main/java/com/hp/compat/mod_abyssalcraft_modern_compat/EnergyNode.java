package com.hp.compat.mod_abyssalcraft_modern_compat;

import net.minecraft.core.*;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.util.ProblemReporter;
import net.minecraft.world.ContainerHelper;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.*;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.TagValueOutput;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;

final class EnergyNode extends MachineInventory {
    private static final int[] BOTH = {0, 1}, NONE = {};
    final Catalog.Potential spec;
    final RendingPedestal rending;
    final Sacrifice sacrifice;
    private float energy;
    private int clock = -1;

    EnergyNode(BlockPos pos, BlockState state) {
        super(Storage.ENERGY.get(), pos, state, switch (((EnergyBlock)state.getBlock()).spec.kind()) {
            case "pedestal", "sacrifice" -> 1;
            case "container" -> 2;
            case "rending" -> 6;
            default -> 0;
        });
        spec = ((EnergyBlock)state.getBlock()).spec;
        rending = spec.kind().equals("rending") ? new RendingPedestal() : null;
        sacrifice = spec.kind().equals("sacrifice") ? new Sacrifice(spec) : null;
    }
    @Override protected Component getDefaultName() {
        if (rending != null) return Component.translatable("container.abyssalcraft.rendingpedestal");
        return Component.translatable(spec.tier() == 0 ? "container.abyssalcraft.energycontainer" : "container.abyssalcraft.tieredenergycontainer");
    }
    @Override protected AbstractContainerMenu createMenu(int id, Inventory player) {
        if (!spec.kind().equals("container") && rending == null) return null;
        return new EnergyMenu(id, player, this, new ContainerData() {
            @Override public int get(int index) {
                int value = index < 2 ? (int)energy : index < 4 ? spec.capacity() : rending.value((index - 4) / 2);
                return value >>> (16 * (index & 1)) & 65535;
            }
            @Override public void set(int index, int value) {}
            @Override public int getCount() { return rending == null ? 4 : 12; }
        });
    }
    @Override public int[] getSlotsForFace(Direction face) {
        if (rending != null && face == Direction.DOWN) return RendingPedestal.OUTPUTS;
        return spec.kind().equals("container") ? BOTH : NONE;
    }
    @Override public boolean canPlaceItem(int slot, ItemStack stack) {
        if (rending != null) return slot == 0 && stack.getItem() instanceof PotentialItem || slot == 1 && stack.getItem() instanceof RendingStaff;
        return spec.kind().equals("container") && stack.getItem() instanceof PotentialItem;
    }
    @Override public boolean canPlaceItemThroughFace(int slot, ItemStack stack, Direction face) { return rending == null && canPlaceItem(slot, stack); }
    @Override public boolean canTakeItemThroughFace(int slot, ItemStack stack, Direction face) {
        return rending != null ? face == Direction.DOWN && slot > 1 : spec.kind().equals("container");
    }
    @Override public int getMaxStackSize() { return rending == null ? 1 : 64; }
    @Override protected void saveAdditional(ValueOutput output) {
        super.saveAdditional(output);
        if (rending != null) {
            CompoundTag tag = new CompoundTag();
            rending.write(tag);
            output.store("Rending", CompoundTag.CODEC, tag);
        }
        if (sacrifice != null) {
            CompoundTag tag = new CompoundTag();
            sacrifice.write(tag);
            output.store("Sacrifice", CompoundTag.CODEC, tag);
        }
        if (energy > 0) output.putFloat("PotEnergy", energy);
    }
    @Override protected void loadAdditional(ValueInput input) {
        super.loadAdditional(input);
        if (rending != null) input.read("Rending", CompoundTag.CODEC).ifPresent(rending::read);
        if (sacrifice != null) input.read("Sacrifice", CompoundTag.CODEC).ifPresent(sacrifice::read);
        float value = input.getFloatOr("PotEnergy", 0F);
        energy = Float.isFinite(value) ? Math.max(0, Math.min(value, spec.capacity())) : 0;
    }
    boolean displayItem() { return sacrifice != null || spec.kind().equals("pedestal"); }
    @Override public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
        var out = TagValueOutput.createWithContext(ProblemReporter.DISCARDING, registries);
        if (sacrifice != null) {
            CompoundTag sac = new CompoundTag();
            sacrifice.write(sac);
            out.store("Sacrifice", CompoundTag.CODEC, sac);
        }
        if (displayItem()) ContainerHelper.saveAllItems(out, items, true);
        return out.buildResult();
    }
    @Override public ClientboundBlockEntityDataPacket getUpdatePacket() { return ClientboundBlockEntityDataPacket.create(this); }
    void syncDisplay() {
        if (level != null) level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), 2);
    }
    float stored() { return energy; }
    float room() { return spec.capacity() - energy; }
    float receive(float amount) {
        if (!Float.isFinite(amount) || amount <= 0) return 0;
        float accepted = Math.min(amount, room());
        if (accepted > 0) {
            energy += accepted;
            setChanged();
        }
        return accepted;
    }
    float extract(float amount) {
        if (!Float.isFinite(amount) || amount <= 0) return 0;
        float taken = Math.min(energy, amount);
        if (taken > 0) {
            energy -= taken;
            setChanged();
        }
        return taken;
    }
    private boolean exchange(ItemStack stack, boolean charge) {
        if (stack.getCount() != 1 || !(stack.getItem() instanceof PotentialItem item)) return false;
        float initial = item.energy(stack);
        if (charge && item.canCharge(stack) && energy > 0) {
            item.store(stack, initial + extract(Math.min(20, item.capacity(stack) - initial)));
            return true;
        }
        if (!charge && item.canDischarge(stack) && room() > 0) {
            item.store(stack, initial - receive(Math.min(20, initial)));
            return true;
        }
        return false;
    }

    static void tick(Level world, BlockPos pos, BlockState state, EnergyNode node) {
        switch (node.spec.kind()) {
            case "pedestal", "sacrifice" -> {
                if (node.exchange(node.items.get(0), true)) node.syncDisplay();
                if (node.sacrifice != null) node.sacrifice.tick(world, pos, node);
            }
            case "container" -> {
                node.exchange(node.items.get(0), false);
                node.exchange(node.items.get(1), true);
            }
            case "rending" -> {
                node.exchange(node.items.get(0), false);
                node.rending.tick(world, pos, node);
            }
            case "relay" -> {
                if (world.hasNeighborSignal(pos)) return;
                if (node.clock < 0) node.clock = world.getRandom().nextInt(100);
                node.clock = (node.clock + 1) % 40;
                if (node.clock % 20 == 0) node.transport(world, pos, state);
            }
        }
    }

    private void transport(Level world, BlockPos pos, BlockState state) {
        Direction front = state.getValue(EnergyBlock.FACING);
        BlockPos back = pos.relative(front.getOpposite());
        if (room() > 0 && world.hasChunkAt(back) && world.getBlockEntity(back) instanceof EnergyNode source && source.rending == null)
            receive(source.extract(Math.min(spec.drain(), room())));
        if (clock != 0 || energy <= 0) return;
        for (int step = 1; step <= spec.range(); step++) {
            BlockPos next = pos.relative(front, step);
            if (!world.hasChunkAt(next)) return;
            BlockState barrier = world.getBlockState(next);
            if (barrier.isCollisionShapeFullBlock(world, next)) return;
            if (world.getBlockEntity(next) instanceof EnergyNode target) {
                if (target.sacrifice != null) return;
                float sent = target.receive(Math.min(spec.send(), energy));
                if (sent > 0) {
                    extract(sent);
                    world.blockEvent(pos, state.getBlock(), 1, step * 8 + front.get3DDataValue());
                }
                return;
            }
        }
    }

    @Override public boolean triggerEvent(int id, int data) {
        if (id != 1 || data < 8 || data / 8 > spec.range() || (data & 7) >= 6) return super.triggerEvent(id, data);
        if (level != null && level.isClientSide()) {
            EnergyMote.emit(level, worldPosition, Direction.from3DDataValue(data & 7), data / 8);
        }
        return true;
    }
}
