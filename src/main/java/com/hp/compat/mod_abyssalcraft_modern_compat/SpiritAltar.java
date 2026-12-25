package com.hp.compat.mod_abyssalcraft_modern_compat;

import java.util.*;
import net.minecraft.core.*;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.server.level.*;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.*;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.entity.*;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.phys.shapes.*;
import net.neoforged.neoforge.items.ItemHandlerHelper;

final class SpiritAltar extends Block implements EntityBlock {
    private static final VoxelShape SHAPE = box(2.4, 0, 2.4, 13.6, 10.4, 13.6);
    SpiritAltar() {
        super(Properties.of().mapColor(MapColor.METAL).strength(2.5F, 20).sound(SoundType.METAL).noOcclusion());
    }
    @Override public VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return SHAPE;
    }
    @Override public BlockEntity newBlockEntity(BlockPos pos, BlockState state) { return new Controller(pos, state); }
    @Override public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
        return level.isClientSide || type != Storage.SPIRIT_ALTAR.get() ? null :
                (world, pos, block, tile) -> ((Controller)tile).tick((ServerLevel)world);
    }
    @Override public void animateTick(BlockState state, Level level, BlockPos pos, RandomSource random) {
        if (level.getBlockEntity(pos) instanceof Controller tile && tile.enabled) {
            level.addParticle(Storage.BLUE_FLAME.get(), pos.getX() + .5, pos.getY() + .7, pos.getZ() + .5, 0, 0, 0);
            level.addParticle(ParticleTypes.SMOKE, pos.getX() + .5, pos.getY() + .7, pos.getZ() + .5, 0, 0, 0);
        }
    }

    static final class Controller extends BlockEntity {
        private final Set<BlockPos> nearby = new TreeSet<>(Comparator.<BlockPos>comparingInt(BlockPos::getX)
                .thenComparingInt(BlockPos::getY).thenComparingInt(BlockPos::getZ));
        private boolean enabled, scanned;

        Controller(BlockPos pos, BlockState state) { super(Storage.SPIRIT_ALTAR.get(), pos, state); }
        @Override protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
            super.saveAdditional(tag, registries);
            tag.putBoolean("Enabled", enabled);
        }
        @Override protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
            super.loadAdditional(tag, registries);
            enabled = tag.getBoolean("Enabled");
        }
        @Override public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
            var tag = new CompoundTag();
            tag.putBoolean("Enabled", enabled);
            return tag;
        }
        @Override public ClientboundBlockEntityDataPacket getUpdatePacket() { return ClientboundBlockEntityDataPacket.create(this); }

        private void scan(ServerLevel world) {
            nearby.clear();
            var min = worldPosition.offset(-16, -16, -16);
            var max = worldPosition.offset(15, 15, 15);
            for (int x = min.getX() >> 4; x <= max.getX() >> 4; x++) {
                for (int z = min.getZ() >> 4; z <= max.getZ() >> 4; z++) {
                    var chunk = world.getChunkSource().getChunkNow(x, z);
                    if (chunk == null) continue;
                    for (var pos : chunk.getBlockEntitiesPos()) {
                        if (pos.getX() < min.getX() || pos.getY() < min.getY() || pos.getZ() < min.getZ()
                                || pos.getX() > max.getX() || pos.getY() > max.getY() || pos.getZ() > max.getZ()) continue;
                        if (SpiritRoute.at(world, pos, Direction.DOWN) != null) nearby.add(pos.immutable());
                    }
                }
            }
            scanned = true;
        }

        void interact(ServerPlayer player, int mode) {
            if (!(level instanceof ServerLevel world)) return;
            boolean display = player.isShiftKeyDown();
            if (!scanned || !display && mode == 0) scan(world);
            int status = 2;
            if (display || mode != 0) {
                status = display ? 1 : mode == 2 ? 5 : enabled ? 4 : 3;
                if (!display && mode == 1) {
                    enabled = !enabled;
                    setChanged();
                    world.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), 2);
                    world.sendParticles(enabled ? ParticleTypes.HAPPY_VILLAGER : ParticleTypes.ANGRY_VILLAGER,
                            worldPosition.getX() + .5, worldPosition.getY() + 1, worldPosition.getZ() + .5, 1, 0, 0, 0, 1);
                }
                for (var pos : nearby) {
                    if (!world.hasChunkAt(pos)) continue;
                    var tile = world.getBlockEntity(pos);
                    if (!SpiritRoute.allowed(tile)) continue;
                    if (display) {
                        for (var plan : SpiritRoute.routes(world.registryAccess(), SpiritRoute.settings(tile))) {
                            long[] path = new long[plan.route().length + 1];
                            path[0] = pos.asLong();
                            System.arraycopy(plan.route(), 0, path, 1, plan.route().length);
                            ToolAction.display(player, path);
                        }
                    } else if (world.mayInteract(player, pos)) SpiritRoute.control(tile, mode == 2, enabled);
                }
            }
            player.displayClientMessage(Component.translatable("message.spiritaltar." + status), true);
        }

        private void tick(ServerLevel world) {
            if (!scanned) scan(world);
            long time = world.getGameTime();
            if (time % 20 != 0) return;
            if (time % 400 == 0) nearby.removeIf(pos -> SpiritRoute.at(world, pos, Direction.DOWN) == null);
            for (var pos : nearby) {
                if (!world.hasChunkAt(pos)) continue;
                var tile = world.getBlockEntity(pos);
                if (!SpiritRoute.allowed(tile)) continue;
                var cfg = SpiritRoute.settings(tile);
                if (!cfg.getBoolean("isRunning")) continue;
                for (var plan : SpiritRoute.routes(world.registryAccess(), cfg)) dispatch(world, tile, plan);
            }
        }

        private static void dispatch(ServerLevel world, BlockEntity tile, SpiritRoute plan) {
            var source = SpiritRoute.items(tile, plan.exit());
            if (source == null) return;
            var destination = SpiritRoute.at(world, plan.destination(), plan.entry());
            if (destination == null) return;
            for (int i = 0; i < source.getSlots(); i++) {
                var sample = source.getStackInSlot(i);
                if (sample.isEmpty() || !plan.matches(sample)) continue;
                var preview = source.extractItem(i, 1, true);
                if (preview.isEmpty() || !ItemHandlerHelper.insertItem(destination, preview.copy(), true).isEmpty()) return;
                var taken = source.extractItem(i, 1, false);
                if (taken.isEmpty()) return;
                var spirit = new SpiritItem(AbyssalMobs.SPIRIT.get(), world);
                spirit.configure(tile.getBlockPos(), plan);
                spirit.setItem(taken.copy());
                if (!world.addFreshEntity(spirit)) {
                    var left = source.insertItem(i, taken, false);
                    if (!left.isEmpty()) left = ItemHandlerHelper.insertItem(source, left, false);
                    if (!left.isEmpty()) Block.popResource(world, tile.getBlockPos(), left);
                }
                return;
            }
        }
    }
}
