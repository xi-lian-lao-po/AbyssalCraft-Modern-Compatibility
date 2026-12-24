package com.hp.compat.mod_abyssalcraft_modern_compat;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.blockentity.*;
import net.minecraft.client.renderer.entity.ItemRenderer;
import net.minecraft.world.item.*;

final class RitualRenderer implements BlockEntityRenderer<RitualNode> {
    private final ItemRenderer renderer;
    RitualRenderer(BlockEntityRendererProvider.Context context) { renderer = context.getItemRenderer(); }

    @Override public void render(RitualNode node, float partialTick, PoseStack pose, MultiBufferSource buffer, int light, int overlay) {
        if (node.getLevel() == null) return;
        ItemStack stack = node.item;
        if (stack.isEmpty()) return;
        pose.pushPose();
        pose.translate(0.5, (stack.getItem() instanceof BlockItem ? 0.94 : 1.13) - (node.center ? 0.06 : 0), 0.5);
        pose.mulPose(Axis.YP.rotationDegrees(180 + node.getLevel().getGameTime() % 360 + partialTick));
        renderer.renderStatic(stack, ItemDisplayContext.GROUND, light, overlay, pose, buffer, node.getLevel(), node.getBlockPos().hashCode());
        pose.popPose();
    }
}
