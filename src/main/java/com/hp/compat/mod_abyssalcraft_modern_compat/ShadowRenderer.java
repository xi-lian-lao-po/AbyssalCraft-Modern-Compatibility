package com.hp.compat.mod_abyssalcraft_modern_compat;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.model.*;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.*;
import net.minecraft.client.renderer.entity.layers.CustomHeadLayer;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.FastColor;
import net.minecraft.util.Mth;

final class ShadowRenderer extends MobRenderer<ShadowMob, ShadowRenderer.Model> {
    private final ResourceLocation skin;

    ShadowRenderer(EntityRendererProvider.Context context, ShadowMob.Form form) {
        super(context, new Model(form), 0);
        skin = ResourceLocation.fromNamespaceAndPath(Catalog.NS, form.texture);
        addLayer(new CustomHeadLayer<>(this, context.getModelSet(), context.getItemInHandRenderer()));
    }
    @Override public ResourceLocation getTextureLocation(ShadowMob mob) { return skin; }

    static final class Model extends HierarchicalModel<ShadowMob> implements HeadedModel {
        private final ShadowMob.Form form;
        private final ModelPart root, head, left, right;
        private float brightness;

        Model(ShadowMob.Form form) {
            super(RenderType::entityTranslucent);
            this.form = form;
            root = RemnantRenderer.bake(form.model);
            head = root.getChild(switch (form) {
                case CREATURE -> "Head1";
                case MONSTER -> "Head";
                case BEAST -> "head";
            });
            left = root.getChild(switch (form) {
                case CREATURE -> "LeftArm2";
                case MONSTER -> "Larm1";
                case BEAST -> "larm1";
            });
            right = root.getChild(switch (form) {
                case CREATURE -> "RightArm2";
                case MONSTER -> "Rarm1";
                case BEAST -> "rarm1";
            });
        }

        @Override public ModelPart getHead() { return head; }
        @Override public ModelPart root() { return root; }

        @Override public void renderToBuffer(PoseStack pose, VertexConsumer vertices, int light, int overlay, int color) {
            int alpha = Mth.clamp(Math.round(FastColor.ARGB32.alpha(color) * brightness), 0, 255);
            super.renderToBuffer(pose, vertices, light, overlay,
                    FastColor.ARGB32.color(alpha, FastColor.ARGB32.red(color), FastColor.ARGB32.green(color), FastColor.ARGB32.blue(color)));
        }

        @Override public void setupAnim(ShadowMob mob, float stride, float amount, float age, float yaw, float pitch) {
            brightness = mob.getLightLevelDependentMagicValue();
            head.yRot = yaw * Mth.DEG_TO_RAD;
            head.xRot = pitch * Mth.DEG_TO_RAD;
            if (form != ShadowMob.Form.BEAST) {
                swing(left, Mth.cos(stride*0.6662F)*amount);
                swing(right, Mth.cos(stride*0.6662F+Mth.PI)*amount);
                if (form == ShadowMob.Form.MONSTER) {
                    swing(root.getChild("Larm2"), left.xRot*0.1F);
                    swing(root.getChild("Rarm2"), right.xRot*0.1F);
                }
                return;
            }
            var leftLeg = root.getChild("leftleg");
            var rightLeg = root.getChild("rightleg");
            leftLeg.xRot = Mth.cos(stride*0.3331F + Mth.PI)*0.07F*amount;
            rightLeg.xRot = Mth.cos(stride*0.3331F)*0.07F*amount;
            leftLeg.yRot = rightLeg.yRot = 0;
            float hit = Mth.sin(attackTime*Mth.PI);
            float release = Mth.sin((1-(1-attackTime)*(1-attackTime))*Mth.PI);
            float lift = -0.43633235F - (hit*1.2F - release*0.4F);
            float idle = Mth.sin(age*0.067F)*0.05F;
            right.xRot = lift + idle;
            left.xRot = lift - idle;
            left.yRot = 0.1F - hit*0.6F;
            right.yRot = -left.yRot;
            right.zRot = Mth.cos(age*0.09F)*0.05F + 0.05F;
            left.zRot = -right.zRot;
        }

        private static void swing(ModelPart arm, float angle) {
            arm.xRot = angle;
            arm.zRot = 0;
        }
    }
}
