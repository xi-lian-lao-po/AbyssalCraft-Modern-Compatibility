package com.hp.compat.mod_abyssalcraft_modern_compat;

import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.nbt.*;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.*;
import net.minecraft.world.level.Level;

final class StoneTablet extends Item {
    StoneTablet() { super(new Properties().stacksTo(1)); }

    static boolean cursed(ItemStack stack) {
        return stack.hasTag() && stack.getTag().contains("Cursed");
    }
    static boolean filled(ItemStack stack) {
        return stack.hasTag() && stack.getTag().contains("ItemInventory", Tag.TAG_LIST)
                && stack.getTag().contains("PotEnergy", Tag.TAG_ANY_NUMERIC);
    }
    static boolean accepts(ItemStack stack) {
        return stack.getItem() instanceof StoneTablet && !cursed(stack);
    }
    static boolean cargo(ItemStack stack) {
        return !stack.isEmpty() && !(stack.getItem() instanceof StoneTablet || stack.getItem() instanceof CrystalBag)
                && stack.getItem().canFitInsideContainerItems();
    }
    ItemStack example(boolean curse) {
        var stack = getDefaultInstance();
        if (curse) stack.getOrCreateTag().putBoolean("Cursed", true);
        else {
            stack.getOrCreateTag().put("ItemInventory", new ListTag());
            stack.getOrCreateTag().putFloat("PotEnergy", 0);
        }
        return stack;
    }
    @Override public boolean isFoil(ItemStack stack) { return filled(stack); }
    @Override public void appendHoverText(ItemStack stack, Level level, List<Component> lines, TooltipFlag flag) {
        if (cursed(stack)) lines.add(Component.translatable("tooltip.stonetablet.cursed").withStyle(ChatFormatting.DARK_PURPLE));
        if (filled(stack)) {
            lines.add(Component.literal((int)stack.getTag().getFloat("PotEnergy") + " PE"));
            lines.add(Component.translatable("tooltip.stonetablet.contents", stack.getTag().getList("ItemInventory", Tag.TAG_COMPOUND).size()));
        }
    }
}
