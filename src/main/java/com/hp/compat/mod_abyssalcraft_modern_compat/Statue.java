package com.hp.compat.mod_abyssalcraft_modern_compat;

import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.entity.*;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.AABB;

final class Statue extends DecorativeStatue implements EntityBlock {
    private final String deity;

    Statue(String id) {
        deity = Charm.nameOf(id.substring(0, id.length() - "statue".length()));
    }
    @Override public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new Source(pos, state);
    }
    @Override public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
        if (type != Storage.STATUE.get()) return null;
        return (world, pos, current, tile) -> {
            if (tile instanceof Source source) source.tick(world, pos);
        };
    }
    @Override public boolean triggerEvent(BlockState state, Level level, BlockPos pos, int id, int data) {
        return PotentialNetwork.receive(level, pos, id, data);
    }

    static final class Source extends BlockEntity implements Charm.Target {
        private final PotentialNetwork network = new PotentialNetwork();
        private Charm.Boost boost = Charm.Boost.EMPTY;
        private String activeDeity = "";
        private int timer;
        private int tolerance;
        private BlockPos base;
        private int range;

        void attach(BlockPos origin, int bonus) {
            if (bonus == 0 && !origin.equals(base) || bonus == range && origin.equals(base)) return;
            base = bonus == 0 ? null : origin.immutable();
            range = bonus;
            network.invalidate();
            setChanged();
        }
        int siteRange() { return range; }

        Source(BlockPos pos, BlockState state) { super(Storage.STATUE.get(), pos, state); }
        @Override public Charm.Boost boost() { return boost; }
        @Override public void changeBoost(Charm.Boost next, String deity) {
            boost = next;
            activeDeity = next == Charm.Boost.EMPTY ? "" : deity;
            network.invalidate();
            setChanged();
            if (level != null) level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), 2);
        }
        @Override public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
            var tag = new CompoundTag();
            tag.putString("ActiveAmplifier", boost.name());
            tag.putString("ActiveDeity", activeDeity);
            return tag;
        }
        @Override public ClientboundBlockEntityDataPacket getUpdatePacket() {
            return ClientboundBlockEntityDataPacket.create(this);
        }
        @Override protected void saveAdditional(ValueOutput output) {
            super.saveAdditional(output);
            output.putString("ActiveAmplifier", boost.name());
            output.putString("ActiveDeity", activeDeity);
            output.putInt("Timer", timer);
            output.putInt("Tolerance", tolerance);
            if (base != null) {
                output.putLong("BasePosition", base.asLong());
                output.putInt("SiteRange", range);
            }
        }
        @Override protected void loadAdditional(ValueInput input) {
            super.loadAdditional(input);
            boost = Charm.Boost.EMPTY;
            String savedBoost = input.getStringOr("ActiveAmplifier", "");
            for (var value : Charm.Boost.values()) if (value.name().equals(savedBoost)) boost = value;
            activeDeity = input.getStringOr("ActiveDeity", "");
            base = input.getLong("BasePosition").map(BlockPos::of).orElse(null);
            range = base == null ? 0 : Math.max(0, Math.min(3, input.getIntOr("SiteRange", 0)));
            timer = Math.max(0, Math.min(120, input.getIntOr("Timer", 0)));
            tolerance = Math.max(0, Math.min(200, input.getIntOr("Tolerance", 0)));
            network.invalidate();
        }
        private boolean matched() { return ((Statue)getBlockState().getBlock()).deity.equals(activeDeity); }
        @Override public int rangeBonus() { return boost != Charm.Boost.RANGE ? 0 : matched() ? 6 : 4; }
        private int duration() { return boost != Charm.Boost.DURATION ? 0 : matched() ? 4 : 2; }
        private float quantum() {
            if (boost == Charm.Boost.EMPTY) return 5;
            return boost != Charm.Boost.POWER ? 10 : matched() ? 25 : 15;
        }
        private void account(int cost) {
            if (base != null) return;
            tolerance += boost == Charm.Boost.EMPTY ? cost : 2 * cost;
            setChanged();
        }
        private static boolean accepts(ItemStack stack) {
            return stack.getCount() == 1 && stack.getItem() instanceof PotentialItem.Transporter item && item.canCharge(stack);
        }
        private boolean charge(ItemStack stack) {
            if (!accepts(stack)) return false;
            var item = (PotentialItem.Transporter)stack.getItem();
            item.store(stack, item.energy(stack) + quantum());
            account(2);
            return true;
        }
        private static boolean holding(Player player) {
            return player.getMainHandItem().getItem() instanceof PotentialItem.Transporter
                    || player.getOffhandItem().getItem() instanceof PotentialItem.Transporter;
        }
        private void chargeNearby(ServerLevel world, BlockPos pos, int range, int period) {
            var area = new AABB(pos).inflate(range);
            Player nearest = world.getNearestPlayer(pos.getX(), pos.getY(), pos.getZ(), range, false);
            if (nearest != null && holding(nearest)) {
                timer++;
                setChanged();
                if (timer >= 120 / Math.max(duration(), 1)) {
                    timer = world.getRandom().nextInt(10);
                    for (Player player : world.getEntitiesOfClass(Player.class, area, Source::holding)) {
                        boolean main = charge(player.getMainHandItem());
                        boolean off = charge(player.getOffhandItem());
                        if (main || off) PotentialNetwork.stream(world, pos, player.blockPosition());
                    }
                }
            }
            for (ItemEntity drop : world.getEntitiesOfClass(ItemEntity.class, area, e -> accepts(e.getItem()))) {
                if (world.getRandom().nextInt(period) != 0) continue;
                ItemStack copy = drop.getItem().copy();
                if (charge(copy)) {
                    drop.setItem(copy);
                    PotentialNetwork.stream(world, pos, drop.blockPosition());
                }
            }
        }
        private void tick(Level level, BlockPos pos) {
            if (!(level instanceof ServerLevel world)) {
                if (boost != Charm.Boost.EMPTY)
                    level.addParticle(ParticleTypes.PORTAL, pos.getX() + 0.5, pos.getY() + 0.9, pos.getZ() + 0.5, 0, 0, 0);
                return;
            }
            if (base != null) {
                if (!world.hasChunkAt(base)) return;
                if (!(world.getBlockEntity(base) instanceof PowerSite.Base site) || !site.owns(pos)) attach(base, 0);
            }
            if (base != null || world.canSeeSky(pos) && !PotentialNetwork.nearSource(world, pos)) {
                int period = 120 - 20 * duration();
                int range = 7 + PotentialNetwork.pillars(world, pos) * 4 + rangeBonus();
                chargeNearby(world, pos, range, period);
                network.distribute(world, pos, rangeBonus(), period, quantum(), Float.MAX_VALUE, () -> account(1));
            }
            if (tolerance >= 100) {
                tolerance = 0;
                setChanged();
                if (base == null && !world.dimension().identifier().toString().equals("abyssalcraft:omothol"))
                    Disruptions.trigger(world, pos, ((Statue)getBlockState().getBlock()).deity.equals("Shub-Niggurath"));
            }
        }
    }
}
