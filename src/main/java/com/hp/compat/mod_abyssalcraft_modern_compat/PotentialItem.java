package com.hp.compat.mod_abyssalcraft_modern_compat;

import net.minecraft.world.item.ItemStack;

interface PotentialItem {
    interface Transporter extends PotentialItem {}
    int capacity(ItemStack stack);

    default float energy(ItemStack stack) {
        float stored = stack.hasTag() ? stack.getTag().getFloat("PotEnergy") : 0;
        return Float.isFinite(stored) ? Math.max(0, Math.min(stored, capacity(stack))) : 0;
    }
    default boolean canCharge(ItemStack stack) { return energy(stack) < capacity(stack); }
    default boolean canDischarge(ItemStack stack) { return energy(stack) > 0; }
    default void store(ItemStack stack, float value) {
        if (value <= 0) stack.removeTagKey("PotEnergy");
        else stack.getOrCreateTag().putFloat("PotEnergy", Math.min(capacity(stack), value));
    }
}
