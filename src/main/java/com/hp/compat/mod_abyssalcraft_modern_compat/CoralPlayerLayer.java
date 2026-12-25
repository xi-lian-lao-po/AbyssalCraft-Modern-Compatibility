package com.hp.compat.mod_abyssalcraft_modern_compat;

import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.player.PlayerModel;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.entity.player.AvatarRenderer;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Mth;
import net.minecraft.util.context.ContextKey;

final class CoralPlayerLayer extends RenderLayer<AvatarRenderState, PlayerModel> {
    static final ContextKey<Boolean> CORAL_KEY = new ContextKey<>(Identifier.fromNamespaceAndPath(Catalog.NS, "coral_player"));
    private static final Identifier SKIN = Identifier.fromNamespaceAndPath(Catalog.NS, "textures/model/tentacles.png");
    private final ModelPart root = RemnantRenderer.bake("ModelStarSpawnPlayer");
    private final ModelPart[][] limbs = new ModelPart[4][4];

    CoralPlayerLayer(AvatarRenderer<AbstractClientPlayer> parent) {
        super(parent);
        for (int i = 0; i < 4; i++) {
            var base = root.getChild("tentacle" + (i + 1));
            for (int k = 0; k < 4; k++) {
                base = base.getChild("limb" + (i + 1) + (k == 0 ? "" : "_" + (k + 1)));
                limbs[i][k] = base;
            }
        }
    }

    @Override public void submit(PoseStack pose, SubmitNodeCollector collector, int light,
                                 AvatarRenderState state, float yaw, float pitch) {
        if (state.isInvisible || !Boolean.TRUE.equals(state.getRenderData(CORAL_KEY))) return;
        for (int i = 0; i < 4; i++) {
            float angle = Mth.sin(state.ageInTicks * (i == 0 || i == 3 ? .0299F : .0301F)) * 4.5F * Mth.PI / 180;
            for (var part : limbs[i]) part.xRot = angle;
        }
        pose.pushPose();
        getParentModel().getHead().translateAndRotate(pose);
        pose.translate(0, -.22, 0);
        collector.submitModelPart(root, pose, RenderTypes.entityCutout(SKIN), light, OverlayTexture.NO_OVERLAY, null);
        pose.popPose();
    }
}
