package com.hp.compat.mod_abyssalcraft_modern_compat;

import java.util.function.Consumer;
import net.minecraft.core.Holder;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.effect.*;
import net.minecraft.world.entity.*;
import net.minecraft.world.item.*;
import net.minecraft.world.item.component.TooltipDisplay;
import org.jspecify.annotations.Nullable;
import static net.minecraft.world.effect.MobEffects.*;

final class SoulReaper extends Item {
    private static final ToolMaterial TIER = new ToolMaterial(
            BlockTags.INCORRECT_FOR_WOODEN_TOOL,
            2000,
            1,
            26,
            1,
            TagKey.create(Registries.ITEM, Identifier.fromNamespaceAndPath(Catalog.NS, "repair/shadowgem")));

    SoulReaper() {
        // 26.1.2 的 Enchantable 要求正值，构造后清空 ENCHANTABLE 组件以保留原版 0 附魔值语义。
        super(Materials.itemProps().sword(TIER, 3, -2.4F).component(DataComponents.ENCHANTABLE, null));
    }

    @Override public boolean isFoil(ItemStack stack) { return super.isFoil(stack); }

    private static int souls(ItemStack stack) {
        return StackData.getInt(stack, "souls");
    }

    @Override public void hurtEnemy(ItemStack stack, LivingEntity target, LivingEntity wielder) {
        if (!wielder.level().isClientSide() && target.getHealth() == 0 && souls(stack) < 1000)
            StackData.putInt(stack, "souls", souls(stack) + 1);
    }

    private static void grant(LivingEntity holder, Holder<MobEffect> effect, int power) {
        holder.addEffect(new MobEffectInstance(effect, 20, power, false, false));
    }

    @Override public void inventoryTick(ItemStack stack, ServerLevel world, Entity wearer, @Nullable EquipmentSlot slot) {
        if (slot != EquipmentSlot.MAINHAND || !(wearer instanceof LivingEntity holder)) return;
        int n = souls(stack);
        if (n >= 60) grant(holder, STRENGTH, n >= 500 ? 2 : n >= 125 ? 1 : 0);
        if (n >= 125) grant(holder, SPEED, n >= 1000 ? 2 : n >= 500 ? 1 : 0);
        if (n >= 250) grant(holder, RESISTANCE, 0);
        if (n >= 500) grant(holder, FIRE_RESISTANCE, 0);
        if (n >= 1000) {
            grant(holder, SATURATION, 0);
            if (!holder.hasEffect(HEALTH_BOOST)) holder.addEffect(new MobEffectInstance(HEALTH_BOOST, 1200, 2, false, false));
        }
    }

    @SuppressWarnings("deprecation")
    @Override public void appendHoverText(ItemStack stack, TooltipContext context, TooltipDisplay display, Consumer<Component> lines, TooltipFlag flag) {
        lines.accept(Component.translatable("tooltip.soulreaper").append(": " + souls(stack) + "/1000"));
    }
}
