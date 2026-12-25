package com.hp.compat.mod_abyssalcraft_modern_compat;

import java.util.function.Consumer;
import net.minecraft.ChatFormatting;
import net.minecraft.nbt.*;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.*;
import net.minecraft.world.item.component.TooltipDisplay;

final class StoneTablet extends Item {
    StoneTablet() { super(Materials.itemProps().stacksTo(1)); }

    static boolean cursed(ItemStack stack) {
        return StackData.has(stack, "Cursed");
    }

    static boolean filled(ItemStack stack) {
        var tag = StackData.read(stack);
        return tag.get( "ItemInventory") instanceof ListTag && tag.get("PotEnergy") instanceof NumericTag;
    }

    static boolean accepts(ItemStack stack) {
        return stack.getItem() instanceof StoneTablet && !cursed(stack);
    }

    static boolean cargo(ItemStack stack) {
        return !stack.isEmpty() && !(stack.getItem() instanceof StoneTablet || stack.getItem() instanceof CrystalBag)
                && stack.canFitInsideContainerItems();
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

    @SuppressWarnings("deprecation")
    @Override public void appendHoverText(ItemStack stack, TooltipContext context, TooltipDisplay display, Consumer<Component> lines, TooltipFlag flag) {
        if (cursed(stack)) lines.accept(Component.translatable("tooltip.stonetablet.cursed").withStyle(ChatFormatting.DARK_PURPLE));
        if (filled(stack)) {
            lines.accept(Component.literal((int) StackData.getFloat(stack, "PotEnergy") + " PE"));
            lines.accept(Component.translatable("tooltip.stonetablet.contents", StackData.getList(stack, "ItemInventory", Tag.TAG_COMPOUND).size()));
        }
    }
}
