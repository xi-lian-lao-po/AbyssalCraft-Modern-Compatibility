package com.hp.compat.mod_abyssalcraft_modern_compat;

import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.block.BlockRenderDispatcher;
import net.minecraft.client.renderer.entity.*;
import net.minecraft.client.renderer.texture.TextureAtlas;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;

final class CoreRenderer extends EntityRenderer<OblivionCore.Primed> {
    private final BlockRenderDispatcher models;

    CoreRenderer(EntityRendererProvider.Context context) {
        super(context);
        shadowRadius = 0.5F;
        models = context.getBlockRenderDispatcher();
    }
    @Override public ResourceLocation getTextureLocation(OblivionCore.Primed core) { return TextureAtlas.LOCATION_BLOCKS; }
    @Override public void render(OblivionCore.Primed core, float yaw, float partial, PoseStack pose, MultiBufferSource buffer, int light) {
        float amount = Mth.clamp(1 - (core.getFuse() - partial + 1) / 10F, 0, 1);
        float scale = 1 + amount * amount * amount * amount * 0.3F;
        pose.pushPose();
        pose.translate(0, 0.5, 0);
        pose.scale(scale, scale, scale);
        pose.translate(-0.5, -0.5, -0.5);
        TntMinecartRenderer.renderWhiteSolidBlock(models, Vegetation.block(core.complete() ? "odb" : "odbcore").defaultBlockState(),
                pose, buffer, light, core.getFuse() / 5 % 2 == 0);
        pose.popPose();
        super.render(core, yaw, partial, pose, buffer, light);
    }
}
