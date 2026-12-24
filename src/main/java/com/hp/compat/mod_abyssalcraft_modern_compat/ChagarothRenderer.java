package com.hp.compat.mod_abyssalcraft_modern_compat;

import net.minecraft.client.model.HierarchicalModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.entity.*;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;

final class ChagarothRenderer extends MobRenderer<Chagaroth, ChagarothRenderer.Body> {
    private static final ResourceLocation SKIN = ResourceLocation.fromNamespaceAndPath(Catalog.NS, "textures/model/boss/chagaroth.png");
    ChagarothRenderer(EntityRendererProvider.Context context) { super(context, new Body(), .5F); }
    @Override public ResourceLocation getTextureLocation(Chagaroth boss) { return SKIN; }

    static final class Body extends HierarchicalModel<Chagaroth> {
        private final ModelPart root = RemnantRenderer.bake("ModelChagaroth");
        private final ModelPart left = part("lefthead"), right = part("righthead"), center = part("middlehead");
        private final ModelPart jaw = part("middlejaw"), leftWall = part("leftwall"), rightWall = part("rightwall");
        private final ModelPart[] tendrils = new ModelPart[8];

        Body() {
            for (int i = 0; i < tendrils.length; i++) tendrils[i] = part("walltentacle" + (i + 1));
        }
        @Override public ModelPart root() { return root; }
        private ModelPart part(String name) { return getAnyDescendantWithName(name).orElseThrow(); }
        @Override public void setupAnim(Chagaroth boss, float step, float weight, float age, float yaw, float pitch) {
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
                left.yRot = (boss.headYaw[0] - boss.yBodyRot) * Mth.DEG_TO_RAD;
                left.xRot = boss.headPitch[0] * Mth.DEG_TO_RAD;
                right.yRot = (boss.headYaw[1] - boss.yBodyRot) * Mth.DEG_TO_RAD;
                right.xRot = boss.headPitch[1] * Mth.DEG_TO_RAD;
                center.yRot = yaw * Mth.DEG_TO_RAD;
                center.xRot = pitch * Mth.DEG_TO_RAD;
                left.zRot = center.zRot = right.zRot = 0;
            } else {
                float turn = Math.min(200, boss.deathTime + age - boss.tickCount);
                left.yRot = center.xRot = center.zRot = (180 - turn) / Mth.PI;
                left.xRot = left.zRot = center.yRot = right.xRot = right.yRot = right.zRot = (180 + turn) / Mth.PI;
            }
            if (boss.mouthOpen()) {
                center.xRot -= .75F + Mth.cos(age * 2) * .125F;
                jaw.xRot += .75F;
            }
        }
    }
}
