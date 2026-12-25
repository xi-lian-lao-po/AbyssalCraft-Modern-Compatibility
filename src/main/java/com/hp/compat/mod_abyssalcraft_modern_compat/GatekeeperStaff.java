package com.hp.compat.mod_abyssalcraft_modern_compat;

import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.*;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.*;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;

final class GatekeeperStaff extends RendingStaff {
    GatekeeperStaff() { super(5); }

    ItemStack rendingStack() {
        var stack = new ItemStack(this);
        StackData.putInt(stack, "Mode", 1);
        return stack;
    }

    static boolean rending(ItemStack stack) {
        return StackData.getInt(stack, "Mode") == 1;
    }

    private static Item key() { return Materials.items.get("gatewaykeyjzh").get(); }

    private static Component mode(ItemStack stack) {
        String id = rending(stack) ? "drainstaff" : "gatewaykey";
        return Component.translatable("tooltip.staff.mode.1").append(": ")
                .append(Component.translatable(Materials.items.get(id).get().getDescriptionId()).withStyle(ChatFormatting.GOLD));
    }

    static void toggle(Player player, ItemStack stack) {
        StackData.putInt(stack, "Mode", rending(stack) ? 0 : 1);
        player.displayClientMessage(mode(stack), false);
    }

    @Override public Component getName(ItemStack stack) {
        return super.getName(stack).copy().withStyle(ChatFormatting.BLUE);
    }

    @Override public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> lines, TooltipFlag flag) {
        lines.add(Component.translatable("tooltip.staff"));
        lines.add(mode(stack));
        lines.add(Component.translatable("tooltip.staff.mode.2", Component.keybind("key.staff_mode.desc").withStyle(ChatFormatting.GOLD)));
        if (rending(stack)) super.appendHoverText(stack, context, lines, flag);
        else key().appendHoverText(stack, context, lines, flag);
    }

    @Override public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        var stack = player.getItemInHand(hand);
        return rending(stack) ? super.use(level, player, hand) : InteractionResultHolder.pass(stack);
    }

    @Override public InteractionResult useOn(UseOnContext context) {
        return rending(context.getItemInHand()) ? InteractionResult.PASS : key().useOn(context);
    }
}
