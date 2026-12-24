package com.hp.compat.mod_abyssalcraft_modern_compat;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.blockentity.*;
import net.minecraft.client.renderer.entity.ItemRenderer;
import net.minecraft.world.item.*;

final class EnergyPedestalRenderer implements BlockEntityRenderer<EnergyNode> {
    private final ItemRenderer renderer;
    EnergyPedestalRenderer(BlockEntityRendererProvider.Context context) { renderer = context.getItemRenderer(); }

    @Override public void render(EnergyNode node, float partialTick, PoseStack pose, MultiBufferSource buffer, int light, int overlay) {
        if (!node.displayItem() || node.getLevel() == null) return;
        ItemStack stack = node.getItem(0);
        if (stack.isEmpty()) return;
        pose.pushPose();
        pose.translate(0.5, (stack.getItem() instanceof BlockItem ? 0.94 : 1.13) - (node.sacrifice == null ? 0 : 0.1), 0.5);
        pose.mulPose(Axis.YP.rotationDegrees(180 + node.getLevel().getGameTime() % 360 + partialTick));
        renderer.renderStatic(stack, ItemDisplayContext.GROUND, light, overlay, pose, buffer, node.getLevel(), node.getBlockPos().hashCode());
        pose.popPose();
    }
}
