package com.hp.compat.mod_abyssalcraft_modern_compat;

import java.util.*;
import net.minecraft.core.*;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.entity.*;
import net.minecraft.world.item.*;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.neoforged.neoforge.common.Tags;
import net.neoforged.neoforge.entity.PartEntity;
import static com.hp.compat.mod_abyssalcraft_modern_compat.RendingStaff.Channel;

final class RendingPedestal {
    static final Channel[] ORDER = {Channel.SHADOW, Channel.ABYSSAL, Channel.DREAD, Channel.OMOTHOL};
    static final int[] OUTPUTS = {2, 3, 4, 5};
    private final int[] gathered = new int[4];
    private int ticks;
    int value(int i) { return gathered[i]; }

    void read(CompoundTag tag) {
        for (int i = 0; i < ORDER.length; i++) gathered[i] = Math.max(0, tag.getIntOr(ORDER[i].key, 0));
    }
    void write(CompoundTag tag) {
        for (int i = 0; i < ORDER.length; i++)
            if (gathered[i] != 0) tag.putInt(ORDER[i].key, gathered[i]);
    }

    void tick(Level level, BlockPos pos, EnergyNode node) {
        ItemStack stack = node.getItem(1);
        if (++ticks >= 40) {
            ticks = 0;
            if (stack.getItem() instanceof RendingStaff staff) {
                for (int i = 0; i < ORDER.length; i++) {
                    int amount = ORDER[i].energy(stack);
                    if (amount <= 0 || !available(node, i)) continue;
                    gathered[i] += amount;
                    StackData.remove(stack, ORDER[i].key);
                    node.setChanged();
                }
                if (node.stored() > 0) drainNearby(level, pos, node, staff.amount(stack));
            }
        }
        for (int i = 0; i < ORDER.length; i++) {
            if (gathered[i] < ORDER[i].capacity() || !available(node, i)) continue;
            ItemStack result = node.getItem(i + 2);
            if (result.isEmpty()) node.setItem(i + 2, ORDER[i].reward());
            else result.grow(1);
            gathered[i] = 0;
            node.setChanged();
        }
    }

    private boolean available(EnergyNode node, int index) {
        ItemStack result = node.getItem(index + 2);
        return result.isEmpty() || result.getCount() < result.getMaxStackSize()
                && ItemStack.isSameItemSameComponents(result, ORDER[index].reward());
    }

    private void drainNearby(Level level, BlockPos pos, EnergyNode node, int amount) {
        if (!(level instanceof net.minecraft.server.level.ServerLevel server)) return;
        Set<Integer> seen = new HashSet<>();
        for (Entity hit : level.getEntities(null, new AABB(pos).inflate(15, 3, 15))) {
            Entity parent = hit instanceof PartEntity<?> part ? part.getParent() : hit;
            if (!(parent instanceof LivingEntity entity) || !entity.isAlive() || entity.getType().builtInRegistryHolder().is(Tags.EntityTypes.BOSSES)
                    || !seen.add(entity.getId())) continue;
            float cost = entity.getMaxHealth() * 0.5F;
            if (node.stored() < cost) continue;
            for (int i = 0; i < ORDER.length; i++) {
                if (!ORDER[i].matches(entity)) continue;
                if (available(node, i) && hit.hurtServer(server, server.damageSources().generic(), amount)) {
                    node.extract(cost);
                    gathered[i] += amount;
                }
                break;
            }
        }
    }
}
