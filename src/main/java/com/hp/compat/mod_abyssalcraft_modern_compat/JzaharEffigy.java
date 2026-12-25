package com.hp.compat.mod_abyssalcraft_modern_compat;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.blockentity.state.BlockEntityRenderState;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.Identifier;

final class JzaharEffigy implements BlockEntityRenderer<EncounterBlock.Trigger, JzaharEffigy.State> {
    static final class State extends BlockEntityRenderState {
        boolean spawner;
    }

    private static final Identifier SKIN = Identifier.fromNamespaceAndPath(Catalog.NS, "textures/model/boss/jzahar.png");
    private final ModelPart root = RemnantRenderer.bake("ModelJzaharSpawner");
    JzaharEffigy(BlockEntityRendererProvider.Context context) {}

    @Override public State createRenderState() { return new State(); }

    @Override public void extractRenderState(EncounterBlock.Trigger tile, State state, float tick, net.minecraft.world.phys.Vec3 camera,
            net.minecraft.client.renderer.feature.ModelFeatureRenderer.CrumblingOverlay overlay) {
        BlockEntityRenderer.super.extractRenderState(tile, state, tick, camera, overlay);
        state.spawner = tile.getBlockState().is(Vegetation.block("jzaharspawner"));
    }

    @Override public void submit(State state, PoseStack pose, SubmitNodeCollector collector, CameraRenderState camera) {
        if (!state.spawner) return;
        pose.pushPose();
        pose.translate(.675, .9, .5);
        pose.mulPose(Axis.ZP.rotationDegrees(180));
        pose.scale(1.5F, 1.5F, 1.5F);
        collector.submitModelPart(root, pose, RenderTypes.entityCutout(SKIN), state.lightCoords, OverlayTexture.NO_OVERLAY, null);
        pose.popPose();
    }
}
