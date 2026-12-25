package com.hp.compat.mod_abyssalcraft_modern_compat;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.Identifier;

final class DreadedChargeRenderer extends EntityRenderer<DreadedCharge, EntityRenderState> {
    private static final Identifier SKIN = Identifier.fromNamespaceAndPath(Catalog.NS, "textures/model/dreaded_fireball.png");
    DreadedChargeRenderer(EntityRendererProvider.Context context) { super(context); }
    @Override public EntityRenderState createRenderState() { return new EntityRenderState(); }
    @Override public void submit(EntityRenderState state, PoseStack stack, SubmitNodeCollector collector, CameraRenderState camera) {
        stack.pushPose();
        stack.scale(2, 2, 2);
        stack.mulPose(camera.orientation);
        stack.mulPose(Axis.YP.rotationDegrees(180));
        collector.submitCustomGeometry(stack, RenderTypes.entityCutout(SKIN), (pose, vertices) -> {
            for (int i = 0; i < 4; i++) {
                float u = i == 1 || i == 2 ? 1 : 0, v = i < 2 ? 1 : 0;
                vertices.addVertex(pose.pose(), u - .5F, .75F - v, 0).setColor(255, 255, 255, 255).setUv(u, v)
                        .setOverlay(OverlayTexture.NO_OVERLAY).setLight(state.lightCoords).setNormal(pose, 0, 1, 0);
            }
        });
        stack.popPose();
        super.submit(state, stack, collector, camera);
    }
}
