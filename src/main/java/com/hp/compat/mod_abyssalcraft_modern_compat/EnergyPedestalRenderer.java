package com.hp.compat.mod_abyssalcraft_modern_compat;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.blockentity.state.BlockEntityRenderState;
import net.minecraft.client.renderer.feature.ModelFeatureRenderer;
import net.minecraft.client.renderer.item.ItemModelResolver;
import net.minecraft.client.renderer.item.ItemStackRenderState;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

final class EnergyPedestalRenderer implements BlockEntityRenderer<EnergyNode, EnergyPedestalRenderer.State> {
    private final ItemModelResolver items;

    static final class State extends BlockEntityRenderState {
        final ItemStackRenderState item = new ItemStackRenderState();
        double y;
        float angle;
    }

    EnergyPedestalRenderer(BlockEntityRendererProvider.Context context) { items = context.itemModelResolver(); }

    @Override public State createRenderState() { return new State(); }

    @Override public void extractRenderState(EnergyNode node, State state, float partialTick, Vec3 cameraPosition,
            ModelFeatureRenderer.@Nullable CrumblingOverlay breakProgress) {
        BlockEntityRenderer.super.extractRenderState(node, state, partialTick, cameraPosition, breakProgress);
        state.item.clear();
        if (!node.displayItem() || node.getLevel() == null) return;
        ItemStack stack = node.getItem(0);
        if (stack.isEmpty()) return;
        state.y = (stack.getItem() instanceof BlockItem ? 0.94 : 1.13) - (node.sacrifice == null ? 0 : 0.1);
        state.angle = 180 + node.getLevel().getGameTime() % 360 + partialTick;
        items.updateForTopItem(state.item, stack, ItemDisplayContext.GROUND, node.getLevel(), null, node.getBlockPos().hashCode());
    }

    @Override public void submit(State state, PoseStack pose, SubmitNodeCollector collector, CameraRenderState camera) {
        if (state.item.isEmpty()) return;
        pose.pushPose();
        pose.translate(0.5, state.y, 0.5);
        pose.mulPose(Axis.YP.rotationDegrees(state.angle));
        state.item.submit(pose, collector, state.lightCoords, OverlayTexture.NO_OVERLAY, 0);
        pose.popPose();
    }
}
