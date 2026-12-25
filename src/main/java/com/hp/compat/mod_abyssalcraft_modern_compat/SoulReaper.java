package com.hp.compat.mod_abyssalcraft_modern_compat;

import java.util.List;
import net.minecraft.core.Holder;
import net.minecraft.network.chat.Component;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.effect.*;
import net.minecraft.world.entity.*;
import net.minecraft.world.item.*;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.level.Level;
import net.neoforged.neoforge.common.SimpleTier;
import static net.minecraft.world.effect.MobEffects.*;

final class SoulReaper extends SwordItem {
    private static final Tier TIER = new SimpleTier(BlockTags.INCORRECT_FOR_WOODEN_TOOL, 2000, 1, 26, 0,
            () -> Ingredient.of(Materials.items.get("shadowgem").get()));

    SoulReaper() {
        super(TIER, new Properties().attributes(SwordItem.createAttributes(TIER, 3, -2.4F)));
    }

    @Override public boolean isBookEnchantable(ItemStack stack, ItemStack book) { return false; }

    private static int souls(ItemStack stack) {
        return StackData.getInt(stack, "souls");
    }

    @Override public boolean hurtEnemy(ItemStack stack, LivingEntity target, LivingEntity wielder) {
        if (!wielder.level().isClientSide && target.getHealth() == 0 && souls(stack) < 1000)
            StackData.putInt(stack, "souls", souls(stack) + 1);
        return super.hurtEnemy(stack, target, wielder);
    }

    private static void grant(LivingEntity holder, Holder<MobEffect> effect, int power) {
        holder.addEffect(new MobEffectInstance(effect, 20, power, false, false));
    }

    @Override public void inventoryTick(ItemStack stack, Level world, Entity wearer, int slot, boolean selected) {
        if (!selected || world.isClientSide || !(wearer instanceof LivingEntity holder)) return;
        int n = souls(stack);
        if (n >= 60) grant(holder, DAMAGE_BOOST, n >= 500 ? 2 : n >= 125 ? 1 : 0);
        if (n >= 125) grant(holder, MOVEMENT_SPEED, n >= 1000 ? 2 : n >= 500 ? 1 : 0);
        if (n >= 250) grant(holder, DAMAGE_RESISTANCE, 0);
        if (n >= 500) grant(holder, FIRE_RESISTANCE, 0);
        if (n >= 1000) {
            grant(holder, SATURATION, 0);
            if (!holder.hasEffect(HEALTH_BOOST)) holder.addEffect(new MobEffectInstance(HEALTH_BOOST, 1200, 2, false, false));
        }
    }

    @Override public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> lines, TooltipFlag flag) {
        lines.add(Component.translatable("tooltip.soulreaper").append(": " + souls(stack) + "/1000"));
    }
}
