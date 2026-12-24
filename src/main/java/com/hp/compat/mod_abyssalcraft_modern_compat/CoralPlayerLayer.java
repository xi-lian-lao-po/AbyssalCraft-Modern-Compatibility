package com.hp.compat.mod_abyssalcraft_modern_compat;

import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.*;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.entity.player.PlayerRenderer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;

final class CoralPlayerLayer extends RenderLayer<AbstractClientPlayer, PlayerModel<AbstractClientPlayer>> {
    private static final ResourceLocation SKIN = ResourceLocation.fromNamespaceAndPath(Catalog.NS,"textures/model/tentacles.png");
    private final ModelPart root = RemnantRenderer.bake("ModelStarSpawnPlayer");
    private final ModelPart[][] limbs = new ModelPart[4][4];

    CoralPlayerLayer(PlayerRenderer parent) {
        super(parent);
        for (int i=0; i<4; i++) {
            var base = root.getChild("tentacle" + (i+1));
            for (int k=0; k<4; k++) {
                base = base.getChild("limb" + (i+1) + (k == 0 ? "" : "_" + (k+1)));
                limbs[i][k] = base;
            }
        }
    }

    @Override public void render(PoseStack pose, MultiBufferSource buffers, int light, AbstractClientPlayer player,
                                 float swing, float speed, float partial, float age, float yaw, float pitch) {
        if (player.isInvisible() || !Afflictions.coralPlayer(player)) return;
        for (int i=0; i<4; i++) {
            float angle = Mth.sin(player.tickCount * (i == 0 || i == 3 ? .0299F : .0301F)) * 4.5F * Mth.PI / 180;
            for (var part : limbs[i]) part.xRot = angle;
        }
        pose.pushPose();
        getParentModel().getHead().translateAndRotate(pose);
        pose.translate(0,-.22,0);
        root.render(pose,buffers.getBuffer(RenderType.entityCutoutNoCull(SKIN)),light,OverlayTexture.NO_OVERLAY);
        pose.popPose();
    }
}
