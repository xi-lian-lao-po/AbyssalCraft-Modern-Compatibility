package com.hp.compat.mod_abyssalcraft_modern_compat;

import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.*;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;

final class GatewayKey extends Item {
    private final int tier;
    GatewayKey(int tier) {
        super(new Properties().stacksTo(1));
        this.tier = tier;
    }

    @Override public Component getName(ItemStack stack) {
        Component title = super.getName(stack);
        return tier == 0 ? title : title.copy().withStyle(tier == 1 ? ChatFormatting.DARK_RED : ChatFormatting.BLUE);
    }

    @Override public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> lines, TooltipFlag flag) {
        for (int i = 1; i <= (tier == 0 ? 2 : 3); i++) lines.add(Component.translatable("tooltip.portalplacer." + i));
        Level level = context.level();
        if (level != null && GatewayRoute.select(tier, level.dimension().location().toString(), false) < 0)
            lines.add(Component.translatable("tooltip.portalplacer.4").withStyle(ChatFormatting.DARK_RED, ChatFormatting.ITALIC));
    }

    @Override public InteractionResult useOn(UseOnContext context) {
        var player = context.getPlayer();
        if (player == null) return InteractionResult.PASS;
        Level level = context.getLevel();
        int type = GatewayRoute.select(tier, level.dimension().location().toString(), player.isShiftKeyDown());
        if (type < 0) {
            if (!level.isClientSide) player.displayClientMessage(Component.translatable("message.portalplacer.error." + -type), false);
            return InteractionResult.FAIL;
        }
        if (!(level instanceof ServerLevel world)) return InteractionResult.SUCCESS;
        var gate = (Gateway) Vegetation.block(GatewayRoute.PORTALS.get(type));
        Direction side = player.getDirection().getAxis() == Direction.Axis.X ? Direction.SOUTH : Direction.EAST;
        var bottom = context.getClickedPos();
        for (int i = -1; i <= 2; i++) {
            var pos = bottom.relative(side, i);
            if (!world.hasChunkAt(pos) || !world.getBlockState(pos).canBeReplaced()) {
                bottom = bottom.above();
                break;
            }
        }
        return gate.build(world, bottom, side, context) ? InteractionResult.CONSUME : InteractionResult.FAIL;
    }
}
