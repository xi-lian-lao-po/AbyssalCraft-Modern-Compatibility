package com.hp.compat.mod_abyssalcraft_modern_compat;

import java.util.function.Consumer;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.*;
import net.minecraft.world.item.component.TooltipDisplay;
import net.minecraft.world.level.Level;

final class Antidote extends Item {
    private final boolean dread;

    Antidote(boolean dread) {
        super(Materials.itemProps().stacksTo(1));
        this.dread = dread;
    }

    static int remaining(ItemStack stack) {
        return StackData.has(stack, "content") ? StackData.getInt(stack, "content") : 10;
    }

    static float appearance(ItemStack stack) {
        return switch (remaining(stack)) {
            case 7, 8 -> 0.2F;
            case 5, 6 -> 0.4F;
            case 3, 4 -> 0.6F;
            case 1, 2 -> 0.8F;
            default -> 0;
        };
    }

    @Override public ItemUseAnimation getUseAnimation(ItemStack stack) { return ItemUseAnimation.DRINK; }
    @Override public int getUseDuration(ItemStack stack, LivingEntity entity) { return 40; }
    @Override public InteractionResult use(Level level, Player player, InteractionHand hand) {
        return ItemUtils.startUsingInstantly(level, player, hand);
    }

    @Override public ItemStack finishUsingItem(ItemStack stack, Level level, LivingEntity owner) {
        // 26.1.2 移除了 EffectCure，解药通过 Afflictions.cure 受控移除对应瘟疫效果。
        if (!level.isClientSide()) Afflictions.cure(owner, dread);
        if (owner instanceof Player player && player.getAbilities().instabuild) return stack;
        int left = remaining(stack) - 1;
        if (left <= 0) return new ItemStack(Items.GLASS_BOTTLE);
        StackData.putInt(stack, "content", left);
        return stack;
    }

    @SuppressWarnings("deprecation")
    @Override public void appendHoverText(ItemStack stack, TooltipContext context, TooltipDisplay display, Consumer<Component> lines, TooltipFlag flag) {
        lines.accept(Component.translatable("tooltip.abyssalcraft.antidote", remaining(stack)));
    }
}
