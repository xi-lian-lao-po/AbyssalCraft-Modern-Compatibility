package com.hp.compat.mod_abyssalcraft_modern_compat;

import net.minecraft.client.model.EntityModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Mth;

final class DreadServantRenderer<T extends DreadServant> extends MobRenderer<T, LivingEntityRenderState, DreadServantRenderer.Body> {
    private final Identifier skin;
    DreadServantRenderer(EntityRendererProvider.Context context, boolean spawn) {
        super(context, new Body(spawn), .5F);
        skin = Identifier.fromNamespaceAndPath(Catalog.NS, "textures/model/" +
                (spawn ? "spawn_of_chagaroth.png" : "chagarothfist.png"));
    }
    @Override public LivingEntityRenderState createRenderState() { return new LivingEntityRenderState(); }
    @Override public Identifier getTextureLocation(LivingEntityRenderState state) { return skin; }

    static final class Body extends EntityModel<LivingEntityRenderState> {
        private final ModelPart eye;
        private final ModelPart[][] legs = new ModelPart[4][3];
        Body(boolean spawn) {
            super(RemnantRenderer.bake(spawn ? "ModelChagarothSpawn" : "ModelChagarothFist"));
            eye = spawn ? null : root.getChild("eye");
            if (spawn) {
                String[] names = {"frontleg", "leftleg", "backleg", "rightleg"};
                for (int row = 0; row < 4; row++) for (int i = 0; i < 3; i++)
                    legs[row][i] = root.getChild(names[row] + (i + 1));
            }
        }
        @Override public void setupAnim(LivingEntityRenderState state) {
            super.setupAnim(state);
            float step = state.walkAnimationPos, weight = state.walkAnimationSpeed, yaw = state.yRot;
            if (eye != null) {
                eye.yRot = eye.xRot = yaw * Mth.DEG_TO_RAD;
                return;
            }
            float a = Mth.cos(step * .6662F) * weight;
            float b = Mth.cos(step * .6662F + Mth.PI) * weight;
            for (int i = 0; i < 3; i++) {
                legs[0][i].yRot = b;
                legs[1][i].yRot = a;
                legs[2][i].yRot = a * 1.4F;
                legs[3][i].yRot = b * 1.4F;
            }
        }
    }
}
