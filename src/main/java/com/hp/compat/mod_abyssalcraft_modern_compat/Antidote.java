package com.hp.compat.mod_abyssalcraft_modern_compat;

import java.util.List;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.*;
import net.minecraft.world.level.Level;

final class Antidote extends Item {
    private final boolean dread;

    Antidote(boolean dread) {
        super(new Properties().stacksTo(1));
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

    @Override public UseAnim getUseAnimation(ItemStack stack) { return UseAnim.DRINK; }
    @Override public int getUseDuration(ItemStack stack, LivingEntity entity) { return 40; }
    @Override public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        return ItemUtils.startUsingInstantly(level, player, hand);
    }

    @Override public ItemStack finishUsingItem(ItemStack stack, Level level, LivingEntity owner) {
        if (!level.isClientSide) owner.removeEffectsCuredBy(dread ? Afflictions.DREAD_CURE : Afflictions.CORAL_CURE);
        if (owner instanceof Player player && player.getAbilities().instabuild) return stack;
        int left = remaining(stack) - 1;
        if (left <= 0) return new ItemStack(Items.GLASS_BOTTLE);
        StackData.putInt(stack, "content", left);
        return stack;
    }

    @Override public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> lines, TooltipFlag flag) {
        lines.add(Component.translatable("tooltip.abyssalcraft.antidote", remaining(stack)));
    }
}
