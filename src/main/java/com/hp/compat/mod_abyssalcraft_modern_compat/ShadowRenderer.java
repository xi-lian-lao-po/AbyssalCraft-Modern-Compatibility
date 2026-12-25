package com.hp.compat.mod_abyssalcraft_modern_compat;

import net.minecraft.client.model.EntityModel;
import net.minecraft.client.model.HeadedModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.client.renderer.entity.layers.CustomHeadLayer;
import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.resources.Identifier;
import net.minecraft.util.ARGB;
import net.minecraft.util.Mth;

final class ShadowRenderer extends MobRenderer<ShadowMob, ShadowRenderer.State, ShadowRenderer.Model> {
    private final Identifier skin;

    static final class State extends LivingEntityRenderState {
        float brightness;
        float attackTime;
    }

    ShadowRenderer(EntityRendererProvider.Context context, ShadowMob.Form form) {
        super(context, new Model(form), 0);
        skin = Identifier.fromNamespaceAndPath(Catalog.NS, form.texture);
        addLayer(new CustomHeadLayer<>(this, context.getModelSet(), context.getPlayerSkinRenderCache()));
    }
    @Override public State createRenderState() { return new State(); }
    @Override public void extractRenderState(ShadowMob mob, State state, float partialTicks) {
        super.extractRenderState(mob, state, partialTicks);
        state.brightness = mob.getLightLevelDependentMagicValue();
        state.attackTime = mob.getAttackAnim(partialTicks);
    }
    @Override public Identifier getTextureLocation(State state) { return skin; }
    @Override protected int getModelTint(State state) {
        return ARGB.color(Mth.clamp(Math.round(state.brightness * 255), 0, 255), 255, 255, 255);
    }

    static final class Model extends EntityModel<State> implements HeadedModel {
        private final ShadowMob.Form form;
        private final ModelPart head, left, right;

        Model(ShadowMob.Form form) {
            super(RemnantRenderer.bake(form.model), RenderTypes::entityTranslucent);
            this.form = form;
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

        @Override public void setupAnim(State mob) {
            super.setupAnim(mob);
            float stride = mob.walkAnimationPos, amount = mob.walkAnimationSpeed;
            float age = mob.ageInTicks, yaw = mob.yRot, pitch = mob.xRot, attackTime = mob.attackTime;
            head.yRot = yaw * Mth.DEG_TO_RAD;
            head.xRot = pitch * Mth.DEG_TO_RAD;
            if (form != ShadowMob.Form.BEAST) {
                swing(left, Mth.cos(stride * 0.6662F) * amount);
                swing(right, Mth.cos(stride * 0.6662F + Mth.PI) * amount);
                if (form == ShadowMob.Form.MONSTER) {
                    swing(root.getChild("Larm2"), left.xRot * 0.1F);
                    swing(root.getChild("Rarm2"), right.xRot * 0.1F);
                }
                return;
            }
            var leftLeg = root.getChild("leftleg");
            var rightLeg = root.getChild("rightleg");
            leftLeg.xRot = Mth.cos(stride * 0.3331F + Mth.PI) * 0.07F * amount;
            rightLeg.xRot = Mth.cos(stride * 0.3331F) * 0.07F * amount;
            leftLeg.yRot = rightLeg.yRot = 0;
            float hit = Mth.sin(attackTime * Mth.PI);
            float release = Mth.sin((1 - (1 - attackTime) * (1 - attackTime)) * Mth.PI);
            float lift = -0.43633235F - (hit * 1.2F - release * 0.4F);
            float idle = Mth.sin(age * 0.067F) * 0.05F;
            right.xRot = lift + idle;
            left.xRot = lift - idle;
            left.yRot = 0.1F - hit * 0.6F;
            right.yRot = -left.yRot;
            right.zRot = Mth.cos(age * 0.09F) * 0.05F + 0.05F;
            left.zRot = -right.zRot;
        }

        private static void swing(ModelPart arm, float angle) {
            arm.xRot = angle;
            arm.zRot = 0;
        }
    }
}
