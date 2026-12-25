package com.hp.compat.mod_abyssalcraft_modern_compat;

import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.block.BlockModelRenderState;
import net.minecraft.client.renderer.block.BlockModelResolver;
import net.minecraft.client.renderer.block.model.BlockDisplayContext;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.TntMinecartRenderer;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.util.Mth;

final class CoreRenderer extends EntityRenderer<OblivionCore.Primed, CoreRenderer.State> {
    private static final BlockDisplayContext DISPLAY = BlockDisplayContext.create();
    private final BlockModelResolver models;

    static final class State extends EntityRenderState {
        final BlockModelRenderState block = new BlockModelRenderState();
        float fuse;
    }

    CoreRenderer(EntityRendererProvider.Context context) {
        super(context);
        shadowRadius = 0.5F;
        models = context.getBlockModelResolver();
    }
    @Override public State createRenderState() { return new State(); }
    @Override public void extractRenderState(OblivionCore.Primed core, State state, float partial) {
        super.extractRenderState(core, state, partial);
        state.fuse = core.getFuse() - partial + 1F;
        models.update(state.block, Vegetation.block(core.complete() ? "odb" : "odbcore").defaultBlockState(), DISPLAY);
    }
    @Override public void submit(State state, PoseStack pose, SubmitNodeCollector collector, CameraRenderState camera) {
        float amount = Mth.clamp(1 - state.fuse / 10F, 0, 1);
        float scale = 1 + amount * amount * amount * amount * 0.3F;
        pose.pushPose();
        pose.translate(0, 0.5, 0);
        pose.scale(scale, scale, scale);
        pose.translate(-0.5, -0.5, -0.5);
        TntMinecartRenderer.submitWhiteSolidBlock(state.block, pose, collector, state.lightCoords,
                (int)state.fuse / 5 % 2 == 0, state.outlineColor);
        pose.popPose();
        super.submit(state, pose, collector, camera);
    }
}
