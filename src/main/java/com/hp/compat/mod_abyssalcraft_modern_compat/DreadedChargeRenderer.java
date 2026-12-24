package com.hp.compat.mod_abyssalcraft_modern_compat;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.renderer.*;
import net.minecraft.client.renderer.entity.*;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;

final class DreadedChargeRenderer extends EntityRenderer<DreadedCharge> {
    private static final ResourceLocation SKIN = ResourceLocation.fromNamespaceAndPath(Catalog.NS, "textures/model/dreaded_fireball.png");
    DreadedChargeRenderer(EntityRendererProvider.Context context) { super(context); }
    @Override public ResourceLocation getTextureLocation(DreadedCharge charge) { return SKIN; }
    @Override public void render(DreadedCharge charge, float yaw, float tick, PoseStack stack, MultiBufferSource buffers, int light) {
        stack.pushPose();
        stack.scale(2, 2, 2);
        stack.mulPose(entityRenderDispatcher.cameraOrientation());
        stack.mulPose(Axis.YP.rotationDegrees(180));
        var pose = stack.last();
        var vertices = buffers.getBuffer(RenderType.entityCutoutNoCull(SKIN));
        for (int i = 0; i < 4; i++) {
            float u = i == 1 || i == 2 ? 1 : 0, v = i < 2 ? 1 : 0;
            vertices.vertex(pose.pose(), u - .5F, .75F - v, 0).color(255, 255, 255, 255).uv(u, v)
                    .overlayCoords(OverlayTexture.NO_OVERLAY).uv2(light).normal(pose.normal(), 0, 1, 0).endVertex();
        }
        stack.popPose();
        super.render(charge, yaw, tick, stack, buffers, light);
    }
}
