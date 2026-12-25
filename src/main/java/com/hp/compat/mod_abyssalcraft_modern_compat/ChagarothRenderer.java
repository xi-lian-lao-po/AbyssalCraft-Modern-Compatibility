package com.hp.compat.mod_abyssalcraft_modern_compat;

import net.minecraft.client.model.EntityModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Mth;

final class ChagarothRenderer extends MobRenderer<Chagaroth, ChagarothRenderer.State, ChagarothRenderer.Body> {
    private static final Identifier SKIN = Identifier.fromNamespaceAndPath(Catalog.NS, "textures/model/boss/chagaroth.png");

    static final class State extends LivingEntityRenderState {
        final float[] headYaw = new float[2], headPitch = new float[2];
        boolean mouthOpen;
    }

    ChagarothRenderer(EntityRendererProvider.Context context) { super(context, new Body(), .5F); }
    @Override public State createRenderState() { return new State(); }
    @Override public void extractRenderState(Chagaroth boss, State state, float partialTicks) {
        super.extractRenderState(boss, state, partialTicks);
        System.arraycopy(boss.headYaw, 0, state.headYaw, 0, 2);
        System.arraycopy(boss.headPitch, 0, state.headPitch, 0, 2);
        state.mouthOpen = boss.mouthOpen();
    }
    @Override public Identifier getTextureLocation(State state) { return SKIN; }

    static final class Body extends EntityModel<State> {
        private final ModelPart left = part("lefthead"), right = part("righthead"), center = part("middlehead");
        private final ModelPart jaw = part("middlejaw"), leftWall = part("leftwall"), rightWall = part("rightwall");
        private final ModelPart[] tendrils = new ModelPart[8];

        Body() {
            super(RemnantRenderer.bake("ModelChagaroth"));
            for (int i = 0; i < tendrils.length; i++) tendrils[i] = part("walltentacle" + (i + 1));
        }
        private ModelPart part(String name) { return RemnantRenderer.find(root, name); }
        @Override public void setupAnim(State boss) {
            super.setupAnim(boss);
            float weight = boss.walkAnimationSpeed, age = boss.ageInTicks, yaw = boss.yRot, pitch = boss.xRot;
            boolean alive = boss.deathTime == 0;
            leftWall.visible = rightWall.visible = alive;
            for (int i = 0; i < tendrils.length; i++) {
                var tip = tendrils[i];
                tip.visible = alive;
                float phase = i % 2 == 0 ? Mth.PI : 0;
                tip.xRot = Mth.cos(pitch * .6662F + phase) * weight;
                tip.yRot = Mth.cos(yaw * .6662F + phase) * weight;
                tip.zRot = Mth.cos(.0625F * .6662F + phase) * weight;
            }
            jaw.xRot = .3346075F;
            if (alive) {
                left.yRot = (boss.headYaw[0] - boss.bodyRot) * Mth.DEG_TO_RAD;
                left.xRot = boss.headPitch[0] * Mth.DEG_TO_RAD;
                right.yRot = (boss.headYaw[1] - boss.bodyRot) * Mth.DEG_TO_RAD;
                right.xRot = boss.headPitch[1] * Mth.DEG_TO_RAD;
                center.yRot = yaw * Mth.DEG_TO_RAD;
                center.xRot = pitch * Mth.DEG_TO_RAD;
                left.zRot = center.zRot = right.zRot = 0;
            } else {
                float turn = Math.min(200, boss.deathTime);
                left.yRot = center.xRot = center.zRot = (180 - turn) / Mth.PI;
                left.xRot = left.zRot = center.yRot = right.xRot = right.yRot = right.zRot = (180 + turn) / Mth.PI;
            }
            if (boss.mouthOpen) {
                center.xRot -= .75F + Mth.cos(age * 2) * .125F;
                jaw.xRot += .75F;
            }
        }
    }
}
