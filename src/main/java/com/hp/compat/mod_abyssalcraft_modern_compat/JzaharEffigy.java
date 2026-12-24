package com.hp.compat.mod_abyssalcraft_modern_compat;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.*;
import net.minecraft.client.renderer.blockentity.*;
import net.minecraft.resources.ResourceLocation;

final class JzaharEffigy implements BlockEntityRenderer<EncounterBlock.Trigger> {
    private static final ResourceLocation SKIN = ResourceLocation.fromNamespaceAndPath(Catalog.NS,"textures/model/boss/jzahar.png");
    private final ModelPart root = RemnantRenderer.bake("ModelJzaharSpawner");
    JzaharEffigy(BlockEntityRendererProvider.Context context) {}

    @Override public void render(EncounterBlock.Trigger tile, float partial, PoseStack pose, MultiBufferSource buffers,
                                 int light, int overlay) {
        if (!tile.getBlockState().is(Vegetation.block("jzaharspawner"))) return;
        pose.pushPose();
        pose.translate(.675,.9,.5);
        pose.mulPose(Axis.ZP.rotationDegrees(180));
        pose.scale(1.5F,1.5F,1.5F);
        root.render(pose,buffers.getBuffer(RenderType.entityCutoutNoCull(SKIN)),light,overlay);
        pose.popPose();
    }
}
