package com.hp.compat.mod_abyssalcraft_modern_compat;

import com.mojang.blaze3d.vertex.*;
import com.mojang.math.Axis;
import net.minecraft.client.model.HierarchicalModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.*;
import net.minecraft.client.renderer.entity.*;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.FastColor;
import net.minecraft.util.Mth;
import net.minecraft.world.item.*;

final class SacthothRenderer extends MobRenderer<Sacthoth, SacthothRenderer.Body> {
    private static final ResourceLocation SKIN = ResourceLocation.fromNamespaceAndPath(Catalog.NS, "textures/model/boss/sacthoth.png");
    SacthothRenderer(EntityRendererProvider.Context ctx) {
        super(ctx, new Body(), 0);
        var blade = new ItemStack(Materials.items.get("soulreaper").get());
        addLayer(new RenderLayer<Sacthoth, Body>(this) {
            @Override public void render(PoseStack pose, MultiBufferSource buffer, int light, Sacthoth entity, float stride,
                    float weight, float partial, float age, float yaw, float pitch) {
                if (!entity.isAlive() || entity.isInvisible()) return;
                pose.pushPose();
                getParentModel().left.translateAndRotate(pose);
                pose.mulPose(Axis.XP.rotationDegrees(-90));
                pose.scale(1.2F, 1.2F, 1.2F);
                pose.translate(-.125, .325, .825);
                ctx.getItemInHandRenderer().renderItem(entity, blade, ItemDisplayContext.THIRD_PERSON_RIGHT_HAND, false, pose, buffer, light);
                pose.popPose();
            }
        });
    }
    @Override public ResourceLocation getTextureLocation(Sacthoth entity) { return SKIN; }

    static final class Body extends HierarchicalModel<Sacthoth> {
        private final ModelPart root = RemnantRenderer.bake("ModelSacthoth");
        private final ModelPart head = root.getChild("head"), body = root.getChild("body");
        private final ModelPart left = root.getChild("leftarm1"), right = root.getChild("rightarm1");
        private final ModelPart leftLeg = root.getChild("leftleg"), rightLeg = root.getChild("rightleg");
        private final ModelPart[] tentacles = new ModelPart[5];
        private float opacity;
        Body() {
            super(texture -> RenderType.entityTranslucent(texture, true));
            for (int i = 0; i < tentacles.length; i++) tentacles[i] = getAnyDescendantWithName("tentacle" + (i + 1)).orElseThrow();
        }
        @Override public ModelPart root() { return root; }
        @Override public void renderToBuffer(PoseStack pose, VertexConsumer consumer, int light, int overlay, int color) {
            int alpha = Mth.clamp(Math.round(FastColor.ARGB32.alpha(color) * opacity), 0, 255);
            super.renderToBuffer(pose, consumer, light, overlay,
                    FastColor.ARGB32.color(alpha, FastColor.ARGB32.red(color), FastColor.ARGB32.green(color), FastColor.ARGB32.blue(color)));
        }
        @Override public void setupAnim(Sacthoth mob, float stride, float weight, float age, float yaw, float pitch) {
            opacity = mob.getLightLevelDependentMagicValue();
            head.yRot = yaw * Mth.DEG_TO_RAD;
            head.xRot = pitch * Mth.DEG_TO_RAD;
            for (int i = 0; i < tentacles.length; i++) {
                float phase = mob.tickCount * (.01F * Math.min(i + 1, 4) * (mob.getId() % 10));
                tentacles[i].xRot = Mth.sin(phase) * 4.5F * Mth.DEG_TO_RAD;
                tentacles[i].yRot = 0;
                tentacles[i].zRot = Mth.cos(phase) * 2.5F * Mth.DEG_TO_RAD;
            }
            float a = Mth.cos(stride * .6662F) * weight;
            float b = Mth.cos(stride * .6662F + Mth.PI) * weight;
            leftLeg.xRot = riding ? -1.2566371F : b * 1.4F;
            rightLeg.xRot = riding ? -1.2566371F : a * 1.4F;
            leftLeg.yRot = riding ? .31415927F : 0;
            rightLeg.yRot = -leftLeg.yRot;
            float turn = attackTime > 0 ? Mth.sin(Mth.sqrt(weight) * 2 * Mth.PI) * .2F : 0;
            body.yRot = right.yRot = turn;
            left.yRot = turn * 3;
            right.xRot = b - (riding ? .62831855F : 0);
            right.zRot = 0;
            left.xRot = a * .5F - .31415927F - (riding ? .62831855F : 0) + turn;
            left.zRot = 0;
            if (attackTime > 0) {
                float t = 1 - attackTime;
                float swing = Mth.sin(attackTime * Mth.PI);
                left.xRot -= Mth.sin((1 - t * t * t * t) * Mth.PI) * 1.2F + swing * (.7F - head.xRot) * .75F;
                left.zRot = -.4F * swing;
            }
        }
    }
}
