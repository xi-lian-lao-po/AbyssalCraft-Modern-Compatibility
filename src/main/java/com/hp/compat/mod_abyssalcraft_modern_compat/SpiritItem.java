package com.hp.compat.mod_abyssalcraft_modern_compat;

import com.mojang.serialization.Codec;
import java.util.Arrays;
import java.util.List;
import net.minecraft.core.*;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.transfer.item.ItemResource;
import net.neoforged.neoforge.transfer.transaction.Transaction;

final class SpiritItem extends ItemEntity {
    private long[] route = new long[0];
    private Direction facing = Direction.DOWN;
    private int index;

    SpiritItem(EntityType<? extends SpiritItem> type, Level world) {
        super(type, world);
        setUnlimitedLifetime();
        setNeverPickUp();
        setNoGravity(true);
        setDeltaMovement(Vec3.ZERO);
        noPhysics = true;
    }
    void configure(BlockPos start, SpiritRoute plan) {
        setPos(start.getX() + .5, start.getY(), start.getZ() + .5);
        route = plan.route();
        facing = plan.entry();
    }

    @Override public void move(MoverType type, Vec3 delta) { setPos(position().add(delta)); }
    @Override protected void moveTowardsClosestSpace(double x, double y, double z) {}
    @Override protected void applyEffectsFromBlocks() {}

    private void drop() {
        if (getItem().isEmpty()) { discard(); return; }
        if (level() instanceof ServerLevel server && spawnAtLocation(server, getItem().copy(), 1) != null) discard();
    }
    private static double step(double from, double to, double speed) {
        return Math.copySign(Math.min(Math.abs(to - from), speed), to - from);
    }
    @Override public void tick() {
        super.tick();
        if (level().isClientSide() || isRemoved()) return;
        if (route.length == 0) { drop(); return; }
        var end = SpiritRoute.at(level(), BlockPos.of(route[route.length - 1]), facing);
        if (end == null) { drop(); return; }
        var pos = BlockPos.of(route[index]);
        var feet = blockPosition();
        if (index == route.length - 1 && feet.equals(pos)) {
            var stack = getItem().copy();
            int inserted;
            try (var tx = Transaction.openRoot()) {
                inserted = end.insert(ItemResource.of(stack), stack.getCount(), tx);
                tx.commit();
            }
            if (inserted >= stack.getCount()) discard();
            else {
                stack.shrink(inserted);
                setItem(stack);
                drop();
            }
            return;
        }
        double dx = getX() - pos.getX(), dy = getY() - pos.getY(), dz = getZ() - pos.getZ();
        if (index < route.length - 1 && dx * dx + dy * dy + dz * dz < 2) {
            index++;
            setDeltaMovement(Vec3.ZERO);
            return;
        }
        double x = pos.getX() + .5, y = pos.getY() + .2, z = pos.getZ() + .5;
        setPos(feet.getX() == pos.getX() ? x : getX(), feet.getY() == pos.getY() ? y : getY(),
                feet.getZ() == pos.getZ() ? z : getZ());
        setDeltaMovement(step(getX(), x, .1), step(getY(), y, .05), step(getZ(), z, .1));
    }
    @Override protected void addAdditionalSaveData(ValueOutput output) {
        super.addAdditionalSaveData(output);
        output.store("route", Codec.LONG.listOf(), Arrays.stream(route).boxed().toList());
        output.putInt("pathIndex", index);
        output.putInt("Facing", facing.get3DDataValue());
    }
    @Override protected void readAdditionalSaveData(ValueInput input) {
        super.readAdditionalSaveData(input);
        List<Long> saved = input.read("route", Codec.LONG.listOf()).orElse(List.of());
        route = saved.stream().mapToLong(Long::longValue).toArray();
        index = route.length == 0 ? 0 : Math.max(0, Math.min(route.length - 1, input.getIntOr("pathIndex", 0)));
        facing = Direction.from3DDataValue(input.getIntOr("Facing", Direction.DOWN.get3DDataValue()));
    }
}
