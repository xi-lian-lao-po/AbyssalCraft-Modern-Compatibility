package com.hp.compat.mod_abyssalcraft_modern_compat;

import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.nbt.*;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.*;

final class StoneTablet extends Item {
    StoneTablet() { super(new Properties().stacksTo(1)); }

    static boolean cursed(ItemStack stack) {
        return StackData.has(stack, "Cursed");
    }

    static boolean filled(ItemStack stack) {
        var tag = StackData.read(stack);
        return tag.contains("ItemInventory", Tag.TAG_LIST) && tag.contains("PotEnergy", Tag.TAG_ANY_NUMERIC);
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
        if (curse) StackData.putBoolean(stack, "Cursed", true);
        else StackData.update(stack, tag -> {
            tag.put("ItemInventory", new ListTag());
            tag.putFloat("PotEnergy", 0);
        });
        return stack;
    }

    @Override public boolean isFoil(ItemStack stack) { return filled(stack); }

    @Override public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> lines, TooltipFlag flag) {
        if (cursed(stack)) lines.add(Component.translatable("tooltip.stonetablet.cursed").withStyle(ChatFormatting.DARK_PURPLE));
        if (filled(stack)) {
            lines.add(Component.literal((int) StackData.getFloat(stack, "PotEnergy") + " PE"));
            lines.add(Component.translatable("tooltip.stonetablet.contents", StackData.getList(stack, "ItemInventory", Tag.TAG_COMPOUND).size()));
        }
    }
}
